package top.lighilit.event_dater

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import top.lighilit.event_dater.data.AppDatabase
import top.lighilit.event_dater.data.DataRepository
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SqliteExportImportTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: DataRepository
    private lateinit var context: android.content.Context
    private lateinit var dbFile: File

    @Before
    fun setup() {
        context = androidx.test.core.app.ApplicationProvider.getApplicationContext()
        val dbName = "test_db_${System.nanoTime()}"
        db = AppDatabase.buildDatabase(context, dbName)
        repository = DataRepository(db)
        dbFile = context.getDatabasePath(dbName)
    }

    @After
    fun teardown() {
        db.close()
        dbFile.delete()
        File("${dbFile.path}-wal").delete()
        File("${dbFile.path}-shm").delete()
    }

    @Test
    fun exportSqlite_containsAllTables() {
        runBlocking {
            repository.insertEvent("Workout", true, "Daily workout tracking")
            repository.insertEvent("Mood", false, "Daily mood check")
            repository.insertPointRecord(2L, "2025-01-15", "09:30:00")
            repository.insertDurationRecord(1L, "2025-01-15", "08:00:00", "2025-01-15", "09:00:00")

            assertEquals(2, db.eventDao().getAllEventsList().size)

            val outputStream = ByteArrayOutputStream()
            repository.exportSqlite(context, outputStream)
            val exportedBytes = outputStream.toByteArray()

            assertTrue("Exported file should not be empty", exportedBytes.isNotEmpty())

            val verifyDbName = "test_verify_${System.nanoTime()}"
            val verifyDb = AppDatabase.buildDatabase(context, verifyDbName)
            ByteArrayInputStream(exportedBytes).use { it.copyTo(File(verifyDb.databaseFilePath()).outputStream()) }
            verifyDb.close()

            val reopenDb = AppDatabase.buildDatabase(context, verifyDbName)
            assertEquals(2, reopenDb.eventDao().getAllEventsList().size)
            assertEquals(1, reopenDb.eventPointDao().getAllRecords().size)
            assertEquals(1, reopenDb.eventDurationDao().getAllRecords().size)

            reopenDb.close()
            File(reopenDb.databaseFilePath()).delete()
        }
    }

    @Test
    fun importSqlite_replacesExistingData() {
        runBlocking {
            repository.insertEvent("Old Event", false, "")
            repository.insertPointRecord(1L, "2025-01-01", "10:00:00")

            assertEquals(1, db.eventDao().getAllEventsList().size)

            val exportStream = ByteArrayOutputStream()
            repository.exportSqlite(context, exportStream)

            repository.insertEvent("New Event", true, "")
            assertEquals(2, db.eventDao().getAllEventsList().size)

            val importStream = ByteArrayInputStream(exportStream.toByteArray())
            repository.importSqlite(context, importStream)

            val reimportedEvents = db.eventDao().getAllEventsList()
            assertEquals(1, reimportedEvents.size)
            assertEquals("Old Event", reimportedEvents[0].name)
        }
    }
}