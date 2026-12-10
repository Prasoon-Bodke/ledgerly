package com.user.ledgerly.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.user.ledgerly.data.repository.CsvImportExportRepository.CsvColumnMapping
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Remembers the CSV column mapping for each bank, in DataStore.
 * The value is stored as plain text, one bank per record.
 */
@Singleton
class CsvColumnMappingRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {

    private val mappingsKey = stringPreferencesKey("csv_column_mappings")

    suspend fun saveMapping(bankName: String, mapping: CsvColumnMapping) {
        val current = readMappings()
        val updated = current + (bankName to mapping)
        dataStore.edit { prefs ->
            prefs[mappingsKey] = encode(updated)
        }
    }

    suspend fun getMapping(bankName: String): CsvColumnMapping? = readMappings()[bankName]

    val allMappings: Flow<Map<String, CsvColumnMapping>> = dataStore.data.map { prefs ->
        decode(prefs[mappingsKey])
    }

    private suspend fun readMappings(): Map<String, CsvColumnMapping> =
        decode(dataStore.data.first()[mappingsKey])

    private fun encode(mappings: Map<String, CsvColumnMapping>): String =
        mappings.entries.joinToString(RECORD_SEPARATOR) { (bank, mapping) ->
            listOf(
                bank,
                mapping.dateIndex,
                mapping.descriptionIndex,
                mapping.debitIndex,
                mapping.creditIndex,
                mapping.typeIndex,
                mapping.balanceIndex
            ).joinToString(FIELD_SEPARATOR)
        }

    private fun decode(raw: String?): Map<String, CsvColumnMapping> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split(RECORD_SEPARATOR)
            .mapNotNull { record ->
                val parts = record.split(FIELD_SEPARATOR)
                if (parts.size < 7) return@mapNotNull null
                parts[0] to CsvColumnMapping(
                    dateIndex = parts[1].toIntOrNull() ?: 0,
                    descriptionIndex = parts[2].toIntOrNull() ?: 1,
                    debitIndex = parts[3].toIntOrNull() ?: 2,
                    creditIndex = parts[4].toIntOrNull() ?: 3,
                    typeIndex = parts[5].toIntOrNull() ?: -1,
                    balanceIndex = parts[6].toIntOrNull() ?: -1
                )
            }
            .toMap()
    }

    private companion object {
        const val RECORD_SEPARATOR = ";"
        const val FIELD_SEPARATOR = "|"
    }
}
