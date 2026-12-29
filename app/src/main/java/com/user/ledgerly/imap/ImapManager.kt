package com.user.ledgerly.imap

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.user.ledgerly.domain.enums.TransactionRepository
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import com.user.ledgerly.domain.usecase.EmailValidation
import com.user.ledgerly.parser.ParserManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.Date
import java.util.Properties
import javax.inject.Inject
import javax.inject.Singleton
import javax.mail.AuthenticationFailedException
import javax.mail.Folder
import javax.mail.Message
import javax.mail.MessagingException
import javax.mail.NoSuchProviderException
import javax.mail.Session
import javax.mail.Store
import javax.mail.search.ComparisonTerm
import javax.mail.search.ReceivedDateTerm
import javax.mail.search.SearchTerm

/**
 * Precise IMAP error reason codes.
 */
enum class ImapErrorReason {
    WRONG_PASSWORD,
    IMAP_DISABLED,
    NO_NETWORK,
    NO_INTERNET_PERMISSION,
    TIMEOUT,
    WORKSPACE_APP_PASSWORD_BLOCKED,
    UNKNOWN
}

/**
 * Typed IMAP error categories so the UI can show actionable messages.
 */
sealed class ImapError(val reason: ImapErrorReason, val userMessage: String) {
    data class WrongPassword(
        val detail: String = "Wrong email or app password. Use a 16-character Gmail app password."
    ) : ImapError(ImapErrorReason.WRONG_PASSWORD, detail)

    data class ImapDisabled(
        val detail: String = "IMAP access is disabled in your email settings. Enable IMAP and try again."
    ) : ImapError(ImapErrorReason.IMAP_DISABLED, detail)

    data class NoNetwork(
        val detail: String = "No internet connection. Check your network and try again."
    ) : ImapError(ImapErrorReason.NO_NETWORK, detail)

    data class NoInternetPermission(
        val detail: String = "Internet permission is not available in this build."
    ) : ImapError(ImapErrorReason.NO_INTERNET_PERMISSION, detail)

    data class Timeout(
        val detail: String = "Connection to email server timed out. Please try again."
    ) : ImapError(ImapErrorReason.TIMEOUT, detail)

    data class WorkspaceAppPasswordBlocked(
        val detail: String = "Your account or Workspace policy blocks app passwords or less secure apps."
    ) : ImapError(ImapErrorReason.WORKSPACE_APP_PASSWORD_BLOCKED, detail)

    data class Unknown(
        val detail: String = "Unable to connect to email server."
    ) : ImapError(ImapErrorReason.UNKNOWN, detail)
}

sealed class ImapConnectionResult {
    data object Success : ImapConnectionResult()
    data class Failure(val error: ImapError) : ImapConnectionResult()
}

/**
 * Maps JavaMail / network exceptions to typed [ImapError] values.
 * Pure helper so it can be unit tested cleanly.
 */
object ImapErrorClassifier {
    fun classify(throwable: Throwable): ImapError {
        val message = buildString {
            var current: Throwable? = throwable
            while (current != null) {
                current.message?.let { append(' ').append(it) }
                current = current.cause
            }
        }.lowercase()

        if (throwable is SecurityException ||
            message.contains("permission denied") && message.contains("internet")
        ) {
            return ImapError.NoInternetPermission()
        }

        if (message.contains("application-specific password required") ||
            message.contains("less secure apps") ||
            message.contains("lesssecureapps")
        ) {
            return ImapError.WorkspaceAppPasswordBlocked()
        }

        if (message.contains("imap") &&
            (message.contains("disabled") || message.contains("not enabled"))
        ) {
            return ImapError.ImapDisabled()
        }

        if (throwable is AuthenticationFailedException ||
            message.contains("authenticationfailed") ||
            message.contains("authentication failed") ||
            message.contains("invalid credentials") ||
            message.contains("username and password not accepted")
        ) {
            return ImapError.WrongPassword()
        }

        val rootCause = generateSequence(throwable) { it.cause }.lastOrNull() ?: throwable
        return when (rootCause) {
            is SecurityException -> ImapError.NoInternetPermission()
            is SocketTimeoutException -> ImapError.Timeout()
            is UnknownHostException,
            is ConnectException,
            is NoRouteToHostException -> ImapError.NoNetwork()
            is IOException -> {
                if (message.contains("timed out") || message.contains("timeout")) {
                    ImapError.Timeout()
                } else {
                    ImapError.NoNetwork()
                }
            }
            is NoSuchProviderException -> ImapError.Unknown("IMAP SSL provider is unavailable.")
            is MessagingException -> {
                when {
                    message.contains("timed out") || message.contains("timeout") -> ImapError.Timeout()
                    message.contains("unable to connect") ||
                        message.contains("unknownhost") ||
                        message.contains("network is unreachable") ||
                        message.contains("failed to connect") -> ImapError.NoNetwork()
                    else -> ImapError.Unknown("Email server error. Please check your settings.")
                }
            }
            else -> ImapError.Unknown("Unexpected email error (${throwable::class.java.simpleName}).")
        }
    }
}

/**
 * Read-only IMAP email capture for Ledgerly.
 * Fetches emails from allowlisted senders since last sync,
 * parses UPI transactions, inserts deduplicated into DB.
 *
 * Key design goals:
 * - Never logs raw email content or passwords
 * - Uses app password via Android Keystore
 * - Only INBOX folder, headers + text body
 * - No attachments processed
 * - Deduplication via UPI ref unique index
 */
@Singleton
class ImapManager @Inject constructor(
    private val parserManager: ParserManager,
    private val transactionRepository: TransactionRepository,
    private val credentialStore: EmailCredentialStore,
    @ApplicationContext private val appContext: Context
) {

    // Allowlist of sender domains/VPA patterns that are trusted
    private val senderAllowlist = setOf(
        "gmail.com",
        "outlook.com",
        "hotmail.com",
        "rediffmail.com",
        "yahoo.co.in",
        "ymail.com",
        "hdfcbank.net",
        "hdfcbank.com",
        "icicibank.com",
        "sbi.co.in",
        "axisbank.com",
        "kotak.com"
    )

    // IMAP configuration per provider
    private val imapConfigs = mapOf(
        "gmail" to ImapConfig(
            host = "imap.gmail.com",
            port = 993,
            ssl = true,
            auth = "PLAIN"
        ),
        "outlook" to ImapConfig(
            host = "outlook.office365.com",
            port = 993,
            ssl = true,
            auth = "PLAIN"
        )
    )

    // State flows
    private val _isConnected = MutableStateFlow(false)
    private val _isSyncing = MutableStateFlow(false)
    private val _lastSyncTime = MutableStateFlow(0L)
    private val _syncStatus =
        MutableStateFlow<EmailAccountRepository.SyncStatus>(EmailAccountRepository.SyncStatus.Idle)

    val isConnected: Flow<Boolean> = _isConnected.asStateFlow()
    val isSyncing: Flow<Boolean> = _isSyncing.asStateFlow()
    val lastSyncTime: Flow<Long> = _lastSyncTime.asStateFlow()
    val syncStatus: Flow<EmailAccountRepository.SyncStatus> = _syncStatus.asStateFlow()

    data class ImapConfig(
        val host: String,
        val port: Int,
        val ssl: Boolean,
        val auth: String
    )

    data class EmailMessage(
        val messageId: String,
        val sender: String,
        val subject: String,
        val bodyText: String,
        val receivedDate: Long,
        val headers: Map<String, String>
    )

    internal fun buildSessionProperties(config: ImapConfig): Properties {
        val protocol = if (config.ssl) "imaps" else "imap"
        return Properties().apply {
            put("mail.store.protocol", protocol)
            put("mail.$protocol.host", config.host)
            put("mail.$protocol.port", config.port.toString())
            put("mail.$protocol.ssl.enable", config.ssl.toString())
            put("mail.$protocol.ssl.protocols", "TLSv1.2 TLSv1.3")
            put("mail.$protocol.connectiontimeout", CONNECT_TIMEOUT_MS.toString())
            put("mail.$protocol.timeout", READ_TIMEOUT_MS.toString())
            put("mail.$protocol.writetimeout", WRITE_TIMEOUT_MS.toString())
        }
    }

    internal fun resolveConfig(provider: String): ImapConfig {
        return imapConfigs[provider.trim().lowercase()] ?: imapConfigs.getValue("gmail")
    }

    /**
     * Tests an IMAP connection without mutating stored credentials.
     * Runs on [Dispatchers.IO] and closes resources in `finally`.
     */
    suspend fun testConnection(
        credentials: EmailAccountRepository.EmailCredentials
    ): ImapConnectionResult = withContext(Dispatchers.IO) {
        val hasInternetPermission = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.INTERNET
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasInternetPermission) {
            return@withContext ImapConnectionResult.Failure(ImapError.NoInternetPermission())
        }

        val email = credentials.emailAddress.trim()
        val password = EmailValidation.normalizeAppPassword(credentials.appPassword)
        if (email.isEmpty() || password.isEmpty()) {
            return@withContext ImapConnectionResult.Failure(
                ImapError.WrongPassword("Enter both your email address and app password.")
            )
        }

        val config = resolveConfig(credentials.provider)
        val protocol = if (config.ssl) "imaps" else "imap"
        var store: Store? = null
        var folder: Folder? = null
        try {
            val session = Session.getInstance(buildSessionProperties(config))
            store = session.getStore(protocol)
            store.connect(config.host, config.port, email, password)
            folder = store.getFolder("INBOX")
            folder.open(Folder.READ_ONLY)
            ImapConnectionResult.Success
        } catch (e: Exception) {
            val error = ImapErrorClassifier.classify(e)
            Log.e(TAG, "IMAP connection test failed: ${error::class.java.simpleName}")
            ImapConnectionResult.Failure(error)
        } finally {
            safeClose(folder, store)
        }
    }

    /**
     * Connect to IMAP server using provided credentials (app password whitespace is trimmed).
     * Returns true if connection successful.
     */
    suspend fun connect(credentials: EmailAccountRepository.EmailCredentials): Boolean {
        return when (val result = testConnection(credentials)) {
            is ImapConnectionResult.Success -> {
                _isConnected.value = true
                _syncStatus.value = EmailAccountRepository.SyncStatus.Idle
                true
            }
            is ImapConnectionResult.Failure -> {
                _isConnected.value = false
                _syncStatus.value = EmailAccountRepository.SyncStatus.Failure(result.error.userMessage)
                false
            }
        }
    }

    /**
     * Disconnect from IMAP server.
     */
    suspend fun disconnect() {
        withContext(Dispatchers.IO) {
            _isConnected.value = false
            _isSyncing.value = false
            _syncStatus.value = EmailAccountRepository.SyncStatus.Idle
        }
    }

    /**
     * Fetch emails since last sync timestamp using stored Android Keystore credentials.
     * Only processes emails from allowlisted senders.
     * Returns EmailSyncResult with counts.
     */
    suspend fun syncEmails(
        daysBack: Int = 7,
        allowlist: Set<String>? = null
    ): EmailAccountRepository.EmailSyncResult {
        return withContext(Dispatchers.IO) {
            val credentials = credentialStore.read()
            if (credentials == null) {
                val msg = "No email account connected."
                _isConnected.value = false
                _syncStatus.value = EmailAccountRepository.SyncStatus.Failure(msg)
                return@withContext EmailAccountRepository.EmailSyncResult.Failure(msg)
            }

            if (_isSyncing.value) {
                return@withContext EmailAccountRepository.EmailSyncResult.Failure(
                    "Sync already in progress"
                )
            }

            _isSyncing.value = true
            _syncStatus.value = EmailAccountRepository.SyncStatus.Syncing

            val config = resolveConfig(credentials.provider)
            val protocol = if (config.ssl) "imaps" else "imap"
            val email = credentials.emailAddress.trim()
            val password = EmailValidation.normalizeAppPassword(credentials.appPassword)

            var store: Store? = null
            var folder: Folder? = null

            try {
                val cutoffTime = System.currentTimeMillis() -
                    (daysBack.toLong() * 24 * 60 * 60 * 1000)
                val allowlistDomains = allowlist ?: senderAllowlist

                val session = Session.getInstance(buildSessionProperties(config))
                store = session.getStore(protocol)
                store.connect(config.host, config.port, email, password)
                _isConnected.value = true

                folder = store.getFolder("INBOX")
                folder.open(Folder.READ_ONLY)

                val lastSync = _lastSyncTime.value
                val sinceDate = if (lastSync > 0) lastSync else cutoffTime
                val searchTerm: SearchTerm = ReceivedDateTerm(ComparisonTerm.GE, Date(sinceDate))
                val messages: Array<Message> = folder.search(searchTerm)

                var messagesFetched = 0
                var transactionsInserted = 0
                var duplicatesSkipped = 0

                for (message in messages) {
                    try {
                        val emailMsg = extractEmailMessage(message) ?: continue
                        messagesFetched++

                        val sender = emailMsg.sender.lowercase()
                        val senderDomain = extractDomain(sender)
                        if (senderDomain !in allowlistDomains) {
                            continue
                        }

                        val parsed = parserManager.parse(sender, emailMsg.bodyText) ?: continue

                        val existing = if (parsed.upiRef.isNotBlank()) {
                            transactionRepository.getByUpiRef(parsed.upiRef)
                        } else {
                            null
                        }
                        if (existing != null) {
                            duplicatesSkipped++
                            continue
                        }

                        val transaction = Transaction(
                            upiRef = parsed.upiRef,
                            upiRefNo = parsed.upiRef.takeIf { it.isNotBlank() },
                            amountPaise = parsed.amountPaise,
                            timestamp = parsed.timestamp,
                            senderName = parsed.senderName,
                            senderVpa = parsed.senderVpa,
                            receiverName = parsed.receiverName,
                            receiverVpa = parsed.receiverVpa,
                            bankName = parsed.bankName,
                            isExpense = parsed.isExpense,
                            type = if (parsed.isExpense) TransactionType.DEBIT else TransactionType.CREDIT,
                            source = "EMAIL",
                            rawTextHash = parsed.rawTextHash
                        )
                        val id = transactionRepository.insert(transaction)
                        if (id > 0) {
                            transactionsInserted++
                        } else {
                            duplicatesSkipped++
                        }
                    } catch (e: Exception) {
                        // Never log raw email body, sender, or subject
                        Log.e(TAG, "Email message parse error: ${e::class.java.simpleName}")
                    }
                }

                _lastSyncTime.value = System.currentTimeMillis()
                _syncStatus.value = EmailAccountRepository.SyncStatus.Success(
                    messagesFetched = messagesFetched,
                    transactionsInserted = transactionsInserted,
                    duplicatesSkipped = duplicatesSkipped
                )

                EmailAccountRepository.EmailSyncResult.Success(
                    messagesFetched = messagesFetched,
                    transactionsInserted = transactionsInserted,
                    duplicatesSkipped = duplicatesSkipped
                )
            } catch (e: Exception) {
                val error = ImapErrorClassifier.classify(e)
                Log.e(TAG, "IMAP sync failed: ${error::class.java.simpleName}")
                _syncStatus.value = EmailAccountRepository.SyncStatus.Failure(error.userMessage)
                EmailAccountRepository.EmailSyncResult.Failure(error.userMessage)
            } finally {
                safeClose(folder, store)
                _isSyncing.value = false
            }
        }
    }

    private fun safeClose(folder: Folder?, store: Store?) {
        try {
            if (folder != null && folder.isOpen) {
                folder.close(false)
            }
        } catch (_: Exception) {
            // Best effort
        }
        try {
            if (store != null && store.isConnected) {
                store.close()
            }
        } catch (_: Exception) {
            // Best effort
        }
    }

    private fun extractEmailMessage(message: Message): EmailMessage? {
        return try {
            val messageId = message.getHeader("Message-ID")?.firstOrNull() ?: ""
            val sender = extractSender(message)
            val subject = extractSubject(message)
            val bodyText = extractTextBody(message)
            val receivedDate = message.receivedDate?.time ?: System.currentTimeMillis()

            val headers = mutableMapOf<String, String>()
            try {
                headers["subject"] = subject
                headers["from"] = sender
                headers["date"] = message.getHeader("Date")?.joinToString(", ") ?: ""
                headers["message-id"] = messageId
            } catch (_: Exception) {
                // Headers optional
            }

            EmailMessage(
                messageId = messageId,
                sender = sender,
                subject = subject,
                bodyText = bodyText,
                receivedDate = receivedDate,
                headers = headers.toMap()
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun extractSender(message: Message): String {
        return try {
            val from = message.from
            if (from != null && from.isNotEmpty()) {
                from[0].toString()
            } else {
                message.getHeader("From")?.firstOrNull() ?: ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractSubject(message: Message): String {
        return try {
            message.subject ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractTextBody(message: Message): String {
        return try {
            if (message.isMimeType("multipart/*")) {
                val multipart = message.content as javax.mail.internet.MimeMultipart
                for (i in 0 until multipart.count) {
                    val part = multipart.getBodyPart(i)
                    if (part.isMimeType("text/plain")) {
                        return part.content as? String ?: part.content?.toString() ?: ""
                    }
                }
            } else if (message.isMimeType("text/plain")) {
                return message.content as? String ?: message.content?.toString() ?: ""
            }
            ""
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractDomain(sender: String): String {
        val cleaned = sender.substringAfter("<", sender).substringBefore(">").trim()
        return if (cleaned.contains("@")) {
            cleaned.substringAfterLast("@").lowercase()
        } else {
            cleaned.lowercase()
        }
    }

    private fun computeEmailHash(text: String): String {
        return try {
            MessageDigest.getInstance("SHA-256")
                .digest(text.toByteArray())
                .joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            text.hashCode().toString()
        }
    }

    suspend fun startCapture(credentials: EmailAccountRepository.EmailCredentials): Boolean {
        return try {
            if (connect(credentials)) {
                credentialStore.save(credentials)
                true
            } else {
                false
            }
        } catch (e: Exception) {
            val error = ImapErrorClassifier.classify(e)
            _syncStatus.value = EmailAccountRepository.SyncStatus.Failure(error.userMessage)
            false
        }
    }

    suspend fun stopCapture() {
        disconnect()
    }

    companion object {
        private const val TAG = "ImapManager"
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 15_000
        const val WRITE_TIMEOUT_MS = 15_000
    }
}
