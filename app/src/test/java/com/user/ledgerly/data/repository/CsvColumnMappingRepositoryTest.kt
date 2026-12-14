package com.user.ledgerly.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import com.user.ledgerly.data.repository.CsvImportExportRepository.CsvColumnMapping
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CsvColumnMappingRepositoryTest {

    private lateinit var repository: CsvColumnMappingRepository
    private lateinit var testDataStore: DataStore<Preferences>
    private lateinit var tempDir: File
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        tempDir = File(context.cacheDir, "csv_mapping_test").apply { mkdirs() }
        testDataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempDir, "test_preferences.preferences_pb") }
        )
        repository = CsvColumnMappingRepository(testDataStore)
    }

    @After
    fun teardown() {
        scope.cancel()
        tempDir.deleteRecursively()
    }

    @Test
    fun testSaveAndRetrieveMapping() = runBlocking {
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
    fun testUpdateExistingMapping() = runBlocking {
        val bankName = "ICICIBANK"
        repository.saveMapping(
            bankName,
            CsvColumnMapping(dateIndex = 0, descriptionIndex = 1, debitIndex = 2, creditIndex = 3)
        )
        repository.saveMapping(
            bankName,
            CsvColumnMapping(dateIndex = 1, descriptionIndex = 3, debitIndex = 2, creditIndex = 4)
        )

        val result = repository.getMapping(bankName)
        assertNotNull(result)
        assertEquals(1, result.dateIndex)
        assertEquals(3, result.descriptionIndex)
    }

    @Test
    fun testGetMappingForUnknownBank() = runBlocking {
        assertNull(repository.getMapping("UNKNOWN_BANK"))
    }

    @Test
    fun testGetAllMappings() = runBlocking {
        repository.saveMapping(
            "HDFCBANK",
            CsvColumnMapping(dateIndex = 0, descriptionIndex = 1, debitIndex = 2, creditIndex = 3)
        )
        repository.saveMapping(
            "ICICIBANK",
            CsvColumnMapping(dateIndex = 1, descriptionIndex = 2, debitIndex = 3, creditIndex = 4)
        )

        val allMappings = repository.allMappings.first()

        assertEquals(2, allMappings.size)
        assertTrue(allMappings.containsKey("HDFCBANK"))
        assertTrue(allMappings.containsKey("ICICIBANK"))
    }
}
