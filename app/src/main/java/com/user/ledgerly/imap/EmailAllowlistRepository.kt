package com.user.ledgerly.imap

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

private val Context.emailAllowlistPrefs by preferencesDataStore(name = "email_allowlist_prefs")

/**
 * Single source of truth for allowed email sender domains and addresses.
 * Users can add or remove entries; matching is case-insensitive on the From domain or address.
 */
interface EmailAllowlistRepository {
    fun observe(): Flow<Set<String>>
    suspend fun add(entry: String)
    suspend fun remove(entry: String)
    suspend fun isAllowed(sender: String): Boolean

    companion object {
        val DEFAULT_ALLOWLIST: Set<String> = setOf(
            // Indian banks
            "hdfcbank.net",
            "hdfcbank.com",
            "hdfcbank.in",
            "icicibank.com",
            "icicibank.in",
            "sbi.co.in",
            "onlinesbi.com",
            "axisbank.com",
            "kotak.com",
            "kotakbank.com",
            "yesbank.in",
            "idfcfirstbank.com",
            "indusind.com",
            "federalbank.co.in",
            "pnb.co.in",
            "bankofbaroda.co.in",
            "canarabank.com",
            "unionbankofindia.co.in",
            "rblbank.com",
            "aubank.in",
            // UPI / payment apps & gateways
            "paytm.com",
            "paytmbank.com",
            "phonepe.com",
            "google.com",
            "razorpay.com",
            "billdesk.com",
            "amazon.in",
            "amazonpay.in",
            "cred.club"
        )

        fun normalizeEntry(raw: String): String =
            raw.trim()
                .substringAfter("<", raw.trim())
                .substringBefore(">")
                .trim()
                .lowercase(Locale.US)

        fun extractDomain(sender: String): String {
            val cleaned = normalizeEntry(sender)
            return if (cleaned.contains("@")) cleaned.substringAfterLast("@") else cleaned
        }

        fun matchesAllowlist(sender: String, allowlist: Set<String>): Boolean {
            val address = normalizeEntry(sender)
            val domain = extractDomain(address)
            if (address.isEmpty() && domain.isEmpty()) return false
            return allowlist.any { raw ->
                val entry = normalizeEntry(raw)
                entry.isNotEmpty() && (
                    address == entry ||
                        domain == entry ||
                        domain.endsWith(".$entry")
                    )
            }
        }
    }
}

@Singleton
class DataStoreEmailAllowlistRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : EmailAllowlistRepository {

    private val KEY_ENTRIES = stringSetPreferencesKey("allowlist_entries")

    override fun observe(): Flow<Set<String>> =
        context.emailAllowlistPrefs.data.map { prefs ->
            val stored = prefs[KEY_ENTRIES]
            if (stored == null) EmailAllowlistRepository.DEFAULT_ALLOWLIST else stored
        }

    override suspend fun add(entry: String) {
        val normalized = EmailAllowlistRepository.normalizeEntry(entry)
        if (normalized.isEmpty()) return
        context.emailAllowlistPrefs.edit { prefs ->
            val current = prefs[KEY_ENTRIES] ?: EmailAllowlistRepository.DEFAULT_ALLOWLIST
            prefs[KEY_ENTRIES] = current + normalized
        }
    }

    override suspend fun remove(entry: String) {
        val normalized = EmailAllowlistRepository.normalizeEntry(entry)
        context.emailAllowlistPrefs.edit { prefs ->
            val current = prefs[KEY_ENTRIES] ?: EmailAllowlistRepository.DEFAULT_ALLOWLIST
            prefs[KEY_ENTRIES] = current - normalized
        }
    }

    override suspend fun isAllowed(sender: String): Boolean {
        return EmailAllowlistRepository.matchesAllowlist(sender, observe().first())
    }
}
