package top.lighilit.event_dater.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.io.InputStream
import java.io.OutputStream

class DataRepository(private val db: AppDatabase) {
    private val eventDao = db.eventDao()
    private val pointDao = db.eventPointDao()
    private val durationDao = db.eventDurationDao()

    fun getAllEvents(): Flow<List<EventEntity>> = eventDao.getAllEvents()

    suspend fun getEventById(id: Long): EventEntity? = eventDao.getEventById(id)

    suspend fun insertEvent(name: String, isDur: Boolean, desc: String): Long =
        eventDao.insertEvent(EventEntity(name = name, isDur = isDur, desc = desc))

    suspend fun updateEvent(event: EventEntity) = eventDao.updateEvent(event)

    suspend fun deleteEvent(event: EventEntity) = eventDao.deleteEvent(event)

    fun getPointRecords(eventId: Long): Flow<List<EventPointEntity>> =
        pointDao.getRecordsForEvent(eventId)

    fun getDurationRecords(eventId: Long): Flow<List<EventDurationEntity>> =
        durationDao.getRecordsForEvent(eventId)

    suspend fun insertPointRecord(eventId: Long, date: String, time: String): Long =
        pointDao.insertRecord(EventPointEntity(eventId = eventId, date = date, time = time))

    suspend fun insertDurationRecord(eventId: Long, date: String, time: String, dateEnd: String, timeEnd: String): Long =
        durationDao.insertRecord(EventDurationEntity(eventId = eventId, date = date, time = time, dateEnd = dateEnd, timeEnd = timeEnd))

    suspend fun deletePointRecord(record: EventPointEntity) = pointDao.deleteRecord(record)

    suspend fun updatePointRecord(record: EventPointEntity) = pointDao.updateRecord(record)

    suspend fun deleteDurationRecord(record: EventDurationEntity) = durationDao.deleteRecord(record)

    suspend fun updateDurationRecord(record: EventDurationEntity) = durationDao.updateRecord(record)

    suspend fun deletePointWithIds(ids: List<Long>) = pointDao.deleteWithIds(ids)

    suspend fun deleteDurationWithIds(ids: List<Long>) = durationDao.deleteWithIds(ids)

    suspend fun exportData(): ExportData {
        val events = eventDao.getAllEventsList()
        val points = pointDao.getAllRecords()
        val durations = durationDao.getAllRecords()
        return ExportData(events = events, points = points, durations = durations)
    }

    suspend fun importData(data: ExportData) {
        eventDao.deleteAllEvents()
        pointDao.deleteAllRecords()
        durationDao.deleteAllRecords()
        appendData(data)
    }

    suspend fun appendData(data: ExportData) {
        for (event in data.events) {
            eventDao.insertEvent(event)
        }
        if (data.points.isNotEmpty()) pointDao.insertRecords(data.points)
        if (data.durations.isNotEmpty()) durationDao.insertRecords(data.durations)
    }

    suspend fun exportSqlite(context: Context, outputStream: OutputStream) {
        val data = exportData()
        val dbName = "export_${System.nanoTime()}"
        val tempDb = AppDatabase.buildDatabase(context, dbName)
        val dbPath = tempDb.databaseFilePath()

        for (event in data.events) tempDb.eventDao().insertEvent(event)
        if (data.points.isNotEmpty()) tempDb.eventPointDao().insertRecords(data.points)
        if (data.durations.isNotEmpty()) tempDb.eventDurationDao().insertRecords(data.durations)

        tempDb.close()
        File(dbPath).inputStream().use { it.copyTo(outputStream) }
        File(dbPath).delete()
    }

    suspend fun importSqlite(context: Context, inputStream: InputStream, append: Boolean = false) {
        val dbName = "import_${System.nanoTime()}"
        val tempDb = AppDatabase.buildDatabase(context, dbName)
        val dbPath = tempDb.databaseFilePath()

        inputStream.use { it.copyTo(File(dbPath).outputStream()) }
        tempDb.close()

        val reopenDb = AppDatabase.buildDatabase(context, dbName)
        val events = reopenDb.eventDao().getAllEventsList()
        val points = reopenDb.eventPointDao().getAllRecords()
        val durations = reopenDb.eventDurationDao().getAllRecords()

        if (append) appendData(ExportData(events, points, durations))
        else importData(ExportData(events, points, durations))

        reopenDb.close()
        File(dbPath).delete()
    }
}

data class ExportData(
    val events: List<EventEntity>,
    val points: List<EventPointEntity>,
    val durations: List<EventDurationEntity>
)