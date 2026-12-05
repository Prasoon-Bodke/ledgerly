package com.prasoon.ledgerly.data.repository

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.prasoon.ledgerly.data.repository.CsvImportExportRepository.CsvColumnMapping
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository for persisting CSV column mappings per bank/provider.
 * Uses DataStore for persistence.
 */
@Singleton
class CsvColumnMappingRepository @Inject constructor(
    private val dataStore: androidx.datastore.DataStore<Preferences>
) {

    private val COLUMN_MAPPINGS_KEY = stringPreferencesKey("csv_column_mappings")

    /**
     * Store multiple bank mappings as a JSON list
     */
    @Serializable
    data class BankMapping(
        @SerialName("bank") val bankName: String,
        @SerialName("date_idx") val dateIndex: Int = 0,
        @SerialName("desc_idx") val descriptionIndex: Int = 1,
        @SerialName("debit_idx") val debitIndex: Int = 2,
        @SerialName("credit_idx") val creditIndex: Int = 3,
        @SerialName("type_idx") val typeIndex: Int = -1,
        @SerialName("bal_idx") val balanceIndex: Int = -1
    )

    @Serializable
    data class BankMappings(
        val mappings: List<BankMapping> = emptyList()
    )

    suspend fun saveMapping(bankName: String, mapping: CsvColumnMapping) {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

        // Read current mappings
        val current = dataStore.data.first()[COLUMN_MAPPINGS_KEY]
        val existing = if (current != null) {
            json.decodeFromString(BankMappings.serializer(), current).mappings.toMutableList()
        } else {
            mutableListOf()
        }

        // Update or add mapping for this bank
        val newMapping = BankMapping(
            bankName = bankName,
            dateIndex = mapping.dateIndex,
            descriptionIndex = mapping.descriptionIndex,
            debitIndex = mapping.debitIndex,
            creditIndex = mapping.creditIndex,
            typeIndex = mapping.typeIndex,
            balanceIndex = mapping.balanceIndex
        )

        existing.removeAll { it.bankName == bankName }
        existing.add(newMapping)

        val allMappings = BankMappings(existing)
        val encoded = json.encodeToString(allMappings)

        dataStore.edit { prefs ->
            prefs[COLUMN_MAPPINGS_KEY] = encoded
        }
    }

    suspend fun getMapping(bankName: String): CsvColumnMapping? {
        val encoded = dataStore.data.first()[COLUMN_MAPPINGS_KEY] ?: return null
        try {
            val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            val allMappings = json.decodeFromString(BankMappings.serializer(), encoded)
            val found = allMappings.mappings.find { it.bankName == bankName }
            return found?.let {
                CsvColumnMapping(
                    dateIndex = it.dateIndex,
                    descriptionIndex = it.descriptionIndex,
                    debitIndex = it.debitIndex,
                    creditIndex = it.creditIndex,
                    typeIndex = it.typeIndex,
                    balanceIndex = it.balanceIndex
                )
            }
        } catch (e: Exception) {
            return null
        }
    }

    val allMappings: Flow<Map<String, CsvColumnMapping>> = dataStore.data.map { prefs ->
        val encoded = prefs[COLUMN_MAPPINGS_KEY] ?: return@map emptyMap()
        try {
            val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            val allMappings = json.decodeFromString(BankMappings.serializer(), encoded)
            allMappings.mappings.associate { it.bankName to CsvColumnMapping(
                dateIndex = it.dateIndex,
                descriptionIndex = it.descriptionIndex,
                debitIndex = it.debitIndex,
                creditIndex = it.creditIndex,
                typeIndex = it.typeIndex,
                balanceIndex = it.balanceIndex
            )}
        } catch (e: Exception) {
            emptyMap()
        }
    }

    companion object {
        private operator fun Preferences.set(key: stringPreferencesKey<String>, value: String) {
            this[key] = value
        }

        private operator fun Preferences.get(key: stringPreferencesKey<String>): String? {
            return this[key]
        }
    }
}