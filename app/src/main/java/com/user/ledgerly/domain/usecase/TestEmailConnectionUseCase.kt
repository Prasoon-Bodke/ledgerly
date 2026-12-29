package com.user.ledgerly.domain.usecase

import com.user.ledgerly.imap.EmailAccountRepository
import com.user.ledgerly.imap.ImapConnectionResult
import com.user.ledgerly.imap.ImapError
import com.user.ledgerly.imap.ImapManager
import javax.inject.Inject

/**
 * Tests IMAP connectivity using the given credentials without persisting them.
 * Returns a typed error and precise message so the UI can display why connection failed.
 */
class TestEmailConnectionUseCase @Inject constructor(
    private val imapManager: ImapManager
) {
    sealed class Result {
        data object Success : Result()
        data class Failure(
            val error: ImapError,
            val message: String
        ) : Result()
    }

    suspend operator fun invoke(
        credentials: EmailAccountRepository.EmailCredentials
    ): Result {
        val normalized = credentials.copy(
            emailAddress = credentials.emailAddress.trim(),
            appPassword = EmailValidation.normalizeAppPassword(credentials.appPassword),
            provider = credentials.provider.trim().lowercase().ifBlank { "gmail" }
        )
        return when (val result = imapManager.testConnection(normalized)) {
            is ImapConnectionResult.Success -> Result.Success
            is ImapConnectionResult.Failure -> Result.Failure(
                error = result.error,
                message = result.error.userMessage
            )
        }
    }
}
