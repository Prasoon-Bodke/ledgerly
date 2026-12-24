package com.user.ledgerly.domain.usecase

/**
 * Pure validation helpers for the Connect Email flow.
 */
object EmailValidation {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun validateEmail(email: String): String? {
        val trimmed = email.trim()
        return when {
            trimmed.isEmpty() -> "Enter your email address"
            !EMAIL_REGEX.matches(trimmed) -> "Enter a valid email address"
            else -> null
        }
    }

    fun normalizeAppPassword(raw: String): String =
        raw.filterNot { it.isWhitespace() }

    fun validateAppPassword(raw: String, provider: String): String? {
        val normalized = normalizeAppPassword(raw)
        return when {
            normalized.isEmpty() -> "Enter your app password"
            (provider.equals("gmail", ignoreCase = true) ||
                provider.equals("outlook", ignoreCase = true)) &&
                normalized.length < 8 -> "App password looks too short"
            normalized.length < 4 -> "App password looks too short"
            else -> null
        }
    }
}
