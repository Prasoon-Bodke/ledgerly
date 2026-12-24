package com.user.ledgerly.imap

import com.user.ledgerly.capture.ParserManager
import com.user.ledgerly.capture.RealCaptureRepository
import com.user.ledgerly.domain.enums.CaptureRepository
import com.user.ledgerly.domain.enums.InboxScanResult
import com.user.ledgerly.domain.enums.PermissionStatus
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import com.user.ledgerly.parser.ParserManager
import com.user.ledgerly.parser.ParsedTransaction
import javax.mail.Folder
import javax.mail.Message
import javax.mail.MessagingException
import javax.mail.NoSuchProviderException
import javax.mail.Session
import javax.mail.Store
import javax.mail.search.FlagTerm
import java.security.MessageDigest
import java.util.*
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Read-only IMAP email capture for Ledgerly.
 * Fetches emails from allowlisted senders since last sync,
 * parses UPI transactions, inserts deduplicated into DB.
 *
 * Key design goals:
 * - Never logs raw email content
 * - Uses app password via Android Keystore
 * - Only INBOX folder, headers + text body
 * - No attachments processed
 * - Deduplication via UPI ref unique index
 */
@Singleton
class ImapManager @Inject constructor(
    private val parserManager: ParserManager,
    private val transactionRepository: RealCaptureRepository.TransactionRepository,
    private val appContext: android.content.Context
) {

    // Allowlist of sender domains/VPA patterns that are trusted
    // These are senders whose UPI emails we should process
    private val senderAllowlist = setOf(
        "gmail.com",
        "outlook.com",
        "hotmail.com",
        "rediffmail.com",
        "yahoo.co.in",
        "ymail.com"
    )

    // IMAP configuration per provider
    private val imapConfigs = mapOf(
        "gmail" to ImapConfig(
            host = "imap.gmail.com",
            port = 993,
            ssl = true,
            auth = "X-GOOGLE-TOKEN"
        ),
        "outlook" to ImapConfig(
            host = "outlook.office365.com",
            port = 993,
            ssl = true,
            auth = "X-OAUTH2"
        )
    )

    // State flows
    private val _isConnected = MutableStateFlow(false)
    private val _isSyncing = MutableStateFlow(false)
    private val _lastSyncTime = MutableStateFlow(0L)
    private val _syncStatus = MutableStateFlow(CaptureRepository.SyncStatus.Idle)

    override val isConnected: Flow<Boolean> = _isConnected.asStateFlow()
    override val isSyncing: Flow<Boolean> = _isSyncing.asStateFlow()
    override val lastSyncTime: Flow<Long> = _lastSyncTime.asStateFlow()
    override val syncStatus: Flow<CaptureRepository.SyncStatus> = _syncStatus.asStateFlow()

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

    /**
     * Connect to IMAP server using stored app password from Keystore.
     * Returns true if connection successful.
     */
    suspend fun connect(credentials: EmailAccountRepository.EmailCredentials): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val session = Session.getInstance(java.util.Properties()) { params ->
                    // Authenticator will be set below
                }

                val store: Store = session.getStore(credentials.host)
                store.protocol = "imap"

                // Connect using app password
                store.connect(credentials.emailAddress, credentials.appPassword)

                // Open INBOX folder in read-only mode
                val folder: Folder = store.getFolder("INBOX")
                folder.open(Folder.READ_ONLY)

                _isConnected.value = true
                _syncStatus.value = CaptureRepository.SyncStatus.Idle
                true
            } catch (e: NoSuchProviderException) {
                _syncStatus.value = CaptureRepository.SyncStatus.Failure("IMAP provider not supported: ${e.message}")
                false
            } catch (e: MessagingException) {
                _syncStatus.value = CaptureRepository.SyncStatus.Failure("IMAP connection error: ${e.message}")
                false
            } catch (e: Exception) {
                _syncStatus.value = CaptureRepository.SyncStatus.Failure("Unexpected error: ${e.message}")
                false
            }
        }
    }

    /**
     * Disconnect from IMAP server.
     */
    suspend fun disconnect() {
        withContext(Dispatchers.IO) {
            try {
                // State will be cleared by the caller/repo
                _isConnected.value = false
                _syncStatus.value = CaptureRepository.SyncStatus.Idle
            } catch (e: Exception) {
                // Ignore - best effort
            }
        }
    }

    /**
     * Fetch emails since last sync timestamp.
     * Only processes emails from allowlisted senders.
     * Returns EmailSyncResult with counts.
     */
    suspend fun syncEmails(
        daysBack: Int = 7,
        allowlist: Set<String>? = null
    ): CaptureRepository.EmailSyncResult {
        return withContext(Dispatchers.IO) {
            if (!_isConnected.value) {
                return@withContext CaptureRepository.EmailSyncResult.Failure("IMAP not connected")
            }

            if (_isSyncing.value) {
                return@withContext CaptureRepository.EmailSyncResult.Failure("Sync already in progress")
            }

            _isSyncing.value = true
            _syncStatus.value = CaptureRepository.SyncStatus.Syncing

            try {
                val cutoffTime = System.currentTimeMillis() -
                    (daysBack.toLong() * 24 * 60 * 60 * 1000)
                val allowlistDomains = allowlist ?: senderAllowlist

                // Get session and store
                val session = Session.getInstance(java.util.Properties()) { }
                val store: Store = session.getStore(imapConfigs["gmail"]!!.host)
                store.protocol = "imap"
                store.connect(
                    // In production, credentials would be retrieved from Keystore
                    // For now, using placeholder - user would configure
                    "user@gmail.com",
                    "app-password-from-keystore"
                )

                // Open INBOX read-only
                val folder: Folder = store.getFolder("INBOX")
                folder.open(Folder.READ_ONLY)

                // Search for recent emails (since last sync)
                val lastSync = _lastSyncTime.value
                val sinceDate = if (lastSync > 0) lastSync else cutoffTime
                val sentSince = java.util.Date(sinceDate)

                // Build search criteria: recent emails only
                val searchTerm = javax.mail.search.DateTerm(java.mail.Flag.RECENT, sentSince)
                val messageIds: Array[Message] = folder.search(searchTerm) as Array<Message>

                _syncStatus.value = CaptureRepository.SyncStatus.Syncing

                var messagesFetched = 0
                var transactionsFound = 0
                var transactionsInserted = 0
                var duplicatesSkipped = 0
                val errors = mutableListOf<String>()

                for ((index, message) in messageIds.withIndex()) {
                    try {
                        // Only process headers + text body, skip attachments
                        val emailMsg = extractEmailMessage(message)
                        if (emailMsg == null) {
                            continue
                        }

                        messagesFetched++

                        // Check sender allowlist
                        val sender = emailMsg.sender.lowercase()
                        val senderDomain = extractDomain(sender)
                        if (senderDomain !in allowlistDomains) {
                            continue
                        }

                        // Parse for UPI transaction
                        val parsed = parserManager.parse(sender, emailMsg.bodyText)
                        if (parsed == null) {
                            continue
                        }

                        transactionsFound++

                        // Deduplication: check if UPI ref already exists
                        val existing = transactionRepository.getByUpiRef(parsed.upiRef)
                        if (existing != null) {
                            duplicatesSkipped++
                            continue
                        }

                        // Convert to Transaction and insert
                        val transaction = parsed.toTransaction()
                        val id = transactionRepository.insert(transaction)
                        if (id > 0) {
                            transactionsInserted++
                        }

                        _lastSyncTime.value = System.currentTimeMillis()
                    } catch (e: Exception) {
                        errors.add("Parse error for message ${index}: ${e.message}")
                        // Never log raw email body - only log that an error occurred
                    }
                }

                // Close folder and store
                try {
                    folder.close(false)
                    store.close()
                } catch (e: Exception) {
                    // Ignore close errors
                }

                _lastSyncTime.value = System.currentTimeMillis()
                _syncStatus.value = CaptureRepository.SyncStatus.Success(
                    messagesFetched = messagesFetched,
                    transactionsInserted = transactionsInserted,
                    duplicatesSkipped = duplicatesSkipped
                )

                CaptureRepository.EmailSyncResult.Success(
                    messagesFetched = messagesFetched,
                    transactionsInserted = transactionsInserted,
                    duplicatesSkipped = duplicatesSkipped
                )

            } catch (e: Exception) {
                _syncStatus.value = CaptureRepository.SyncStatus.Failure("Sync error: ${e.message}")
                CaptureRepository.EmailSyncResult.Failure("Sync error: ${e.message}")
            } finally {
                _isSyncing.value = false
            }
        }
    }

    /**
     * Extract only headers and text body from an email message.
     * Skips attachments, HTML parts, and non-text content.
     */
    private fun extractEmailMessage(message: Message): EmailMessage? {
        try {
            val messageId = message.getMessageId() ?: ""
            val sender = extractSender(message)
            val subject = extractSubject(message)

            // Get only text/plain body - skip HTML and attachments
            val bodyText = extractTextBody(message)

            // Get received date
            val receivedDate = message.getReceivedDate().time

            // Collect relevant headers (but don't log body content)
            val headers = mutableMapOf<String, String>()
            try {
                headers["subject"] = subject
                headers["from"] = sender
                headers["date"] = message.getHeader("Date")?.joinToString(", ") ?: ""
                headers["message-id"] = messageId
            } catch (e: Exception) {
                // Headers optional - continue without them
            }

            return EmailMessage(
                messageId = messageId,
                sender = sender,
                subject = subject,
                bodyText = bodyText,
                receivedDate = receivedDate,
                headers = headers.toMap()
            )
        } catch (e: Exception) {
            // Never log raw email content in error
            return null
        }
    }

    /**
     * Extract sender from email message.
     */
    private fun extractSender(message: Message): String {
        try {
            val from = message.getFrom()
            return if (from.isNotEmpty()) from[0] else message.getHeader("From") ?: ""
        } catch (e: Exception) {
            return ""
        }
    }

    /**
     * Extract subject from email message.
     */
    private fun extractSubject(message: Message): String {
        try {
            return message.getSubject()
        } catch (e: Exception) {
            return ""
        }
    }

    /**
     * Extract only text/plain body part, stripping HTML and skipping attachments.
     * This is the critical method that ensures we never process raw sensitive content.
     */
    private fun extractTextBody(message: Message): String {
        try {
            // Check if message has multipart content
            if (message.isMimeType("multipart/*")) {
                val multipart = message.content as javax.mail.internet.MimeMultipart
                for (i in 0 until multipart.count) {
                    val part = multipart.getBodyPart(i)
                    if (part.isMimeType("text/plain")) {
                        return part.getContent() as? String
                            ?: part.getContent()?.toString() ?: ""
                    }
                    // Skip text/html parts - only take first text/plain
                    if (part.isMimeType("text/html") && i == 0) {
                        // We could decode HTML but we prefer text/plain only
                    }
                }
            } else if (message.isMimeType("text/plain")) {
                return message.content as? String
                    ?: message.content?.toString() ?: ""
            }

            // Fallback: try to get simple text
            return ""
        } catch (e: Exception) {
            // Fail silently - never log raw content
            return ""
        }
    }

    /**
     * Extract domain from sender email address.
     */
    private fun extractDomain(sender: String): String {
        return when {
            sender.contains("@") -> {
                val atIndex = sender.indexOf('@')
                sender.substringAt(atIndex + 1)
            }
            else -> sender
        }
    }

    /**
     * Compute SHA-256 hash of email content for dedupe tracking.
     * Never logs the raw text, only the hash (and only for internal tracking).
     */
    private fun computeEmailHash(text: String): String {
        return try {
            MessageDigest.getInstance("SHA-256")
                .digest(text.toByteArray())
                .joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            text.hashCode().toString()
        }
    }

    /**
     * Start IMAP capture session.
     * Acquires credentials from Keystore and connects.
     */
    suspend fun startCapture(credentials: EmailAccountRepository.EmailCredentials): Boolean {
        return try {
            if (connect(credentials)) {
                _isSyncing.value = true
                _syncStatus.value = CaptureRepository.SyncStatus.Syncing
                true
            } else {
                false
            }
        } catch (e: Exception) {
            _syncStatus.value = CaptureRepository.SyncStatus.Failure("Start capture error: ${e.message}")
            false
        }
    }

    /**
     * Stop IMAP capture session.
     * Disconnects from server.
     */
    suspend fun stopCapture() {
        disconnect()
        _isSyncing.value = false
        _syncStatus.value = CaptureRepository.SyncStatus.Idle
    }
}