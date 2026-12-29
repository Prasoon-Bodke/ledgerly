package com.user.ledgerly.capture

/**
 * Release configuration: bank sender ID filtering is always enforced.
 * No bypass switch or test phone allowlist exists in release builds.
 */
object SmsSenderFilterConfig {
    val bypassSenderFilter: Boolean = false
    val debugAllowedNumbers: Set<String> = emptySet()

    fun isSenderAllowed(matchesBankSender: Boolean): Boolean = matchesBankSender
}
