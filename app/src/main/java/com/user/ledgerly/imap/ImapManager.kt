package com.user.ledgerly.imap

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.user.ledgerly.data.dao.TransactionDao
import com.user.ledgerly.data.repository.DataStoreSettingsRepository
import com.user.ledgerly.data.repository.RoomReviewQueueRepository
import com.user.ledgerly.domain.enums.TransactionRepository
import com.user.ledgerly.domain.usecase.EmailValidation
import com.user.ledgerly.domain.usecase.EvaluateBudgetAlertsUseCase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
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
import javax.mail.internet.MimeMultipart
import javax.mail.search.ComparisonTerm
import javax.mail.search.ReceivedDateTerm

enum class ImapErrorReason {
    WRONG_PASSWORD,
    IMAP_DISABLED,
    NO_NETWORK,
    NO_INTERNET_PERMISSION,
    TIMEOUT,
    WORKSPACE_APP_PASSWORD_BLOCKED,
    UNKNOWN
}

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
            (message.contains("permission denied") && message.contains("internet"))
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
            is IOException -> if (message.contains("timed out") || message.contains("timeout")) {
                ImapError.Timeout()
            } else {
                ImapError.NoNetwork()
            }
            is NoSuchProviderException -> ImapError.Unknown("IMAP SSL provider is unavailable.")
            is MessagingException -> when {
                message.contains("timed out") || message.contains("timeout") -> ImapError.Timeout()
                message.contains("unable to connect") ||
                    message.contains("unknownhost") ||
                    message.contains("network is unreachable") ||
                    message.contains("failed to connect") -> ImapError.NoNetwork()
                else -> ImapError.Unknown("Email server error. Please check your settings.")
            }
            else -> ImapError.Unknown("Unexpected email error (${throwable::class.java.simpleName}).")
        }
    }
}

@Singleton
class ImapManager @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val transactionDao: TransactionDao,
    private val reviewQueueRepository: RoomReviewQueueRepository,
    private val allowlistRepository: EmailAllowlistRepository,
    private val credentialStore: EmailCredentialStore,
    private val settingsRepository: DataStoreSettingsRepository,
    private val evaluateBudgetAlerts: EvaluateBudgetAlertsUseCase,
    @ApplicationContext private val appContext: Context
) {

    private val imapConfigs = mapOf(
        "gmail" to ImapConfig(host = "imap.gmail.com", port = 993, ssl = true),
        "outlook" to ImapConfig(host = "outlook.office365.com", port = 993, ssl = true)
    )

    private val _isConnected = MutableStateFlow(false)
    private val _isSyncing = MutableStateFlow(false)
    private val _lastSyncTime = MutableStateFlow(0L)
    private val _syncStatus =
        MutableStateFlow<EmailAccountRepository.SyncStatus>(EmailAccountRepository.SyncStatus.Idle)
    private val _lastSyncReport = MutableStateFlow<SyncReport?>(null)

    val isConnected: Flow<Boolean> = _isConnected.asStateFlow()
    val isSyncing: Flow<Boolean> = _isSyncing.asStateFlow()
    val lastSyncTime: Flow<Long> = _lastSyncTime.asStateFlow()
    val syncStatus: Flow<EmailAccountRepository.SyncStatus> = _syncStatus.asStateFlow()
    val lastSyncReport: Flow<SyncReport?> = _lastSyncReport.asStateFlow()

    data class ImapConfig(val host: String, val port: Int, val ssl: Boolean)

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

    internal fun resolveConfig(provider: String): ImapConfig =
        imapConfigs[provider.trim().lowercase()] ?: imapConfigs.getValue("gmail")

    suspend fun testConnection(
        credentials: EmailAccountRepository.EmailCredentials
    ): ImapConnectionResult = withContext(Dispatchers.IO) {
        val hasInternet = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.INTERNET
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasInternet) {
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
            Log.e(TAG, "IMAP connection test failed: ${error.reason}")
            ImapConnectionResult.Failure(error)
        } finally {
            safeClose(folder, store)
        }
    }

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

    suspend fun disconnect() {
        withContext(Dispatchers.IO) {
            _isConnected.value = false
            _isSyncing.value = false
            _syncStatus.value = EmailAccountRepository.SyncStatus.Idle
        }
    }

    suspend fun syncEmails(
        daysBack: Int? = null,
        allowlist: Set<String>? = null
    ): EmailAccountRepository.EmailSyncResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val credentials = credentialStore.read()
        if (credentials == null) {
            val report = SyncReport(lastSyncAt = now, errorType = ImapErrorReason.WRONG_PASSWORD)
            _lastSyncReport.value = report
            _isConnected.value = false
            val msg = "No email account connected."
            _syncStatus.value = EmailAccountRepository.SyncStatus.Failure(msg)
            return@withContext EmailAccountRepository.EmailSyncResult.Failure(msg)
        }

        if (_isSyncing.value) {
            return@withContext EmailAccountRepository.EmailSyncResult.Failure("Sync already in progress")
        }

        _isSyncing.value = true
        _syncStatus.value = EmailAccountRepository.SyncStatus.Syncing

        val effectiveDaysBack = daysBack ?: settingsRepository.emailLookbackDays.first()
        val cutoffMs = now - effectiveDaysBack.toLong() * 24L * 60L * 60L * 1000L
        val effectiveAllowlist = allowlist ?: allowlistRepository.observe().first()
        val config = resolveConfig(credentials.provider)
        val protocol = if (config.ssl) "imaps" else "imap"

        var foldersChecked = 0
        var messagesFetched = 0
        var passedAllowlist = 0
        var parsedCount = 0
        var savedAsTransaction = 0
        var sentToReviewQueue = 0
        var duplicates = 0
        val rejectedCounts = mutableMapOf<SyncRejectReason, Int>()
        val seenIdsInRun = mutableSetOf<String>()

        var store: Store? = null
        try {
            val session = Session.getInstance(buildSessionProperties(config))
            store = session.getStore(protocol)
            store.connect(
                config.host,
                config.port,
                credentials.emailAddress.trim(),
                EmailValidation.normalizeAppPassword(credentials.appPassword)
            )
            _isConnected.value = true

            val folderCandidates = if (credentials.provider.equals("gmail", ignoreCase = true)) {
                listOf("INBOX", "[Gmail]/All Mail")
            } else {
                listOf("INBOX")
            }

            val sinceTerm = ReceivedDateTerm(ComparisonTerm.GE, Date(cutoffMs))

            for (folderName in folderCandidates) {
                var folder: Folder? = null
                try {
                    val candidate = store.getFolder(folderName)
                    if (!candidate.exists()) continue
                    folder = candidate
                    folder.open(Folder.READ_ONLY)
                    foldersChecked++

                    val messages: Array<Message> = folder.search(sinceTerm)
                    for (message in messages) {
                        messagesFetched++
                        try {
                            val sender = extractSender(message)
                            val subject = extractSubject(message)
                            val body = extractTextBody(message)
                            val msgId = message.getHeader("Message-ID")?.firstOrNull()?.trim()
                            val emailDateMs = (message.sentDate ?: message.receivedDate)?.time ?: 0L

                            if (msgId != null && msgId in seenIdsInRun) {
                                duplicates++
                                rejectedCounts[SyncRejectReason.ALREADY_SEEN] =
                                    (rejectedCounts[SyncRejectReason.ALREADY_SEEN] ?: 0) + 1
                                continue
                            }

                            val alreadySeen = msgId != null && (
                                transactionDao.getBySourceAndSourceId("EMAIL", msgId) != null ||
                                    reviewQueueRepository.existsByMessageId(msgId)
                                )

                            if (EmailAllowlistRepository.matchesAllowlist(sender, effectiveAllowlist)) {
                                passedAllowlist++
                            }

                            when (
                                val decision = EmailSyncProcessor.evaluate(
                                    messageId = msgId,
                                    sender = sender,
                                    subject = subject,
                                    body = body,
                                    emailDateMs = emailDateMs,
                                    allowlist = effectiveAllowlist,
                                    alreadySeen = alreadySeen,
                                    treatAllAllowlistedAsCandidates =
                                        EmailSyncDebugConfig.treatAllAllowlistedAsCandidates
                                )
                            ) {
                                is EmailProcessDecision.Reject -> {
                                    if (decision.reason == SyncRejectReason.ALREADY_SEEN) {
                                        duplicates++
                                    }
                                    rejectedCounts[decision.reason] =
                                        (rejectedCounts[decision.reason] ?: 0) + 1
                                }
                                is EmailProcessDecision.SaveTransaction -> {
                                    parsedCount++
                                    val tx = decision.transaction
                                    val refExists = tx.upiRef.isNotBlank() &&
                                        transactionRepository.getByUpiRef(tx.upiRef) != null
                                    if (refExists) {
                                        duplicates++
                                    } else {
                                        val inserted = transactionRepository.insert(tx)
                                        if (inserted > 0L) {
                                            savedAsTransaction++
                                            tx.sourceId?.let { seenIdsInRun.add(it) }
                                        } else {
                                            duplicates++
                                        }
                                    }
                                }
                                is EmailProcessDecision.SendToReview -> {
                                    parsedCount++
                                    val inserted = reviewQueueRepository.enqueueWithMessageId(
                                        decision.item,
                                        decision.messageId
                                    )
                                    if (inserted > 0L) {
                                        sentToReviewQueue++
                                        seenIdsInRun.add(decision.messageId)
                                    } else {
                                        duplicates++
                                    }
                                }
                            }
                        } catch (_: Exception) {
                            rejectedCounts[SyncRejectReason.PARSE_ERROR] =
                                (rejectedCounts[SyncRejectReason.PARSE_ERROR] ?: 0) + 1
                        }
                    }
                } catch (_: Exception) {
                    // Folder may not exist or be inaccessible; continue to next folder
                } finally {
                    safeClose(folder, null)
                }
            }

            if (savedAsTransaction > 0) {
                evaluateBudgetAlerts()
            }

            val finishTime = System.currentTimeMillis()
            val report = SyncReport(
                foldersChecked = foldersChecked,
                messagesFetched = messagesFetched,
                passedAllowlist = passedAllowlist,
                parsed = parsedCount,
                savedAsTransaction = savedAsTransaction,
                sentToReviewQueue = sentToReviewQueue,
                duplicates = duplicates,
                rejectedByReason = rejectedCounts.toMap(),
                lastSyncAt = finishTime,
                errorType = null
            )
            _lastSyncReport.value = report
            _lastSyncTime.value = finishTime
            _syncStatus.value = EmailAccountRepository.SyncStatus.Success(
                messagesFetched = messagesFetched,
                transactionsInserted = savedAsTransaction,
                duplicatesSkipped = duplicates
            )
            EmailAccountRepository.EmailSyncResult.Success(
                messagesFetched = messagesFetched,
                transactionsInserted = savedAsTransaction,
                duplicatesSkipped = duplicates
            )
        } catch (e: Exception) {
            val error = ImapErrorClassifier.classify(e)
            Log.e(TAG, "IMAP sync failed: ${error.reason}")
            _lastSyncReport.value = SyncReport(
                foldersChecked = foldersChecked,
                messagesFetched = messagesFetched,
                passedAllowlist = passedAllowlist,
                parsed = parsedCount,
                savedAsTransaction = savedAsTransaction,
                sentToReviewQueue = sentToReviewQueue,
                duplicates = duplicates,
                rejectedByReason = rejectedCounts.toMap(),
                lastSyncAt = System.currentTimeMillis(),
                errorType = error.reason
            )
            _syncStatus.value = EmailAccountRepository.SyncStatus.Failure(error.userMessage)
            EmailAccountRepository.EmailSyncResult.Failure(error.userMessage)
        } finally {
            safeClose(null, store)
            _isSyncing.value = false
        }
    }

    private fun safeClose(folder: Folder?, store: Store?) {
        try { if (folder != null && folder.isOpen) folder.close(false) } catch (_: Exception) {}
        try { if (store != null && store.isConnected) store.close() } catch (_: Exception) {}
    }

    private fun extractSender(message: Message): String = try {
        val from = message.from
        if (from != null && from.isNotEmpty()) from[0].toString()
        else message.getHeader("From")?.firstOrNull() ?: ""
    } catch (_: Exception) { "" }

    private fun extractSubject(message: Message): String = try {
        message.subject ?: ""
    } catch (_: Exception) { "" }

    private fun extractTextBody(message: Message): String = try {
        when {
            message.isMimeType("multipart/*") -> {
                val mp = message.content as MimeMultipart
                (0 until mp.count)
                    .map { mp.getBodyPart(it) }
                    .firstOrNull { it.isMimeType("text/plain") }
                    ?.content?.toString().orEmpty()
            }
            message.isMimeType("text/plain") -> message.content?.toString().orEmpty()
            else -> ""
        }
    } catch (_: Exception) { "" }

    suspend fun startCapture(credentials: EmailAccountRepository.EmailCredentials): Boolean {
        return try {
            if (connect(credentials)) {
                credentialStore.save(credentials)
                true
            } else false
        } catch (e: Exception) {
            val error = ImapErrorClassifier.classify(e)
            _syncStatus.value = EmailAccountRepository.SyncStatus.Failure(error.userMessage)
            false
        }
    }

    suspend fun stopCapture() { disconnect() }

    companion object {
        private const val TAG = "ImapManager"
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 15_000
        const val WRITE_TIMEOUT_MS = 15_000
    }
}
