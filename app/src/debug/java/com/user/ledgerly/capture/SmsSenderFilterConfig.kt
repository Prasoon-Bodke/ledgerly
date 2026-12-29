package com.user.ledgerly.capture

/**
 * Debug-only switch to bypass bank sender ID filtering or allow a specific test
 * phone number when testing SMS capture.
 *
 * This toggle does not exist in release builds.
 */
object SmsSenderFilterConfig {
    @Volatile
    var bypassSenderFilter: Boolean = false

    @Volatile
    var debugAllowedNumbers: Set<String> = emptySet()

    fun isSenderAllowed(matchesBankSender: Boolean): Boolean {
        return matchesBankSender || bypassSenderFilter
    }
}
