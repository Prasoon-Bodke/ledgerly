package com.user.ledgerly.imap

/**
 * Debug-only email sync option: when true, all allowlisted emails are routed to
 * the review queue as candidates if parsing fails or confidence is low, so nothing
 * is silently dropped during testing.
 */
object EmailSyncDebugConfig {
    @Volatile
    var treatAllAllowlistedAsCandidates: Boolean = false
}
