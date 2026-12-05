package com.prasoon.ledgerly.data.repository

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import com.prasoon.ledgerly.data.repository.CsvImportExportRepository.CsvColumnMapping
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue


@OptIn(ExperimentalCoroutinesApi)
class CsvColumnMappingRepositoryTest {

    private lateinit var repository: CsvColumnMappingRepository
    private lateinit var testDataStore: androidx.datastore.DataStore<Preferences>
    private val testScope = TestScope(kotlinx.coroutines.Dispatchers.Main.immediate)

    @Before
    fun setup() {
        // Create a test data store in a temp directory
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val tempDir = File(context.cacheDir, "csv_mapping_test")
        tempDir.mkdirs()
        testDataStore = androidx.datastore.preferences.preferencesDataStoreFactory(
            scope = testScope,
            produceFile = { File(tempDir, "test_preferences.preferences_pb") }
        )
        repository = CsvColumnMappingRepository(testDataStore)
    }

    @After
    fun teardown() {
        // Clean up temp files
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val tempDir = File(context.cacheDir, "csv_mapping_test")
        tempDir.deleteRecursively()
    }

    @Test
    fun testSaveAndRetrieveMapping() = runTest {
        val bankName = "HDFCBANK"
        val mapping = CsvColumnMapping(
            dateIndex = 0,
            descriptionIndex = 1,
            debitIndex = 2,
            creditIndex = 3,
            balanceIndex = 4
        )

        repository.saveMapping(bankName, mapping)
        val result = repository.getMapping(bankName)

        assertNotNull(result)
        assertEquals(0, result.dateIndex)
        assertEquals(1, result.descriptionIndex)
        assertEquals(2, result.debitIndex)
        assertEquals(3, result.creditIndex)
        assertEquals(4, result.balanceIndex)
    }

    @Test
    fun testUpdateExistingMapping() = runTest {
        val bankName = "ICICIBANK"
        val initialMapping = CsvColumnMapping(
            dateIndex = 0,
            descriptionIndex = 1,
            debitIndex = 2,
            creditIndex = 3
        )

        repository.saveMapping(bankName, initialMapping)

        // Update with new indices
        val updatedMapping = CsvColumnMapping(
            dateIndex = 1,
            descriptionIndex = 3,
            debitIndex = 2,
            creditIndex = 4
        )

        repository.saveMapping(bankName, updatedMapping)
        val result = repository.getMapping(bankName)

        assertNotNull(result)
        assertEquals(1, result.dateIndex, "Date index should be updated")
        assertEquals(3, result.descriptionIndex, "Description index should be updated")
    }

    @Test
    fun testGetMappingForUnknownBank() = runTest {
        val result = repository.getMapping("UNKNOWN_BANK")
        assertTrue(result == null, "Should return null for unknown bank")
    }

    @Test
    fun testGetAllMappings() = runTest {
        val mapping1 = CsvColumnMapping(
            dateIndex = 0,
            descriptionIndex = 1,
            debitIndex = 2,
            creditIndex = 3
        )
        val mapping2 = CsvColumnMapping(
            dateIndex = 1,
            descriptionIndex = 2,
            debitIndex = 3,
            creditIndex = 4
        )

        repository.saveMapping("HDFCBANK", mapping1)
        repository.saveMapping("ICICIBANK", mapping2)

        val allMappings = repository.allMappings.first()

        assertEquals(2, allMappings.size, "Should have 2 mappings")
        assertTrue(allMappings.containsKey("HDFCBANK"))
        assertTrue(allMappings.containsKey("ICICIBANK"))
    }
}