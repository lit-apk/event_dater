package top.lighilit.event_dater.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {
    @Query("SELECT * FROM event ORDER BY name ASC")
    fun getAllEvents(): Flow<List<EventEntity>>

    @Query("SELECT * FROM event WHERE id = :id")
    suspend fun getEventById(id: Long): EventEntity?

    @Query("SELECT * FROM event")
    suspend fun getAllEventsList(): List<EventEntity>

    @Insert
    suspend fun insertEvent(event: EventEntity): Long

    @Update
    suspend fun updateEvent(event: EventEntity)

    @Delete
    suspend fun deleteEvent(event: EventEntity)

    @Query("DELETE FROM event")
    suspend fun deleteAllEvents()
}

@Dao
interface EventPointDao {
    @Query("SELECT * FROM event_point WHERE eventId = :eventId ORDER BY date DESC, time DESC")
    fun getRecordsForEvent(eventId: Long): Flow<List<EventPointEntity>>

    @Query("SELECT * FROM event_point")
    suspend fun getAllRecords(): List<EventPointEntity>

    @Insert
    suspend fun insertRecord(record: EventPointEntity): Long

    @Insert
    suspend fun insertRecords(records: List<EventPointEntity>)

    @Update
    suspend fun updateRecord(record: EventPointEntity)

    @Delete
    suspend fun deleteRecord(record: EventPointEntity)

    @Query("DELETE FROM event_point WHERE id IN (:ids)")
    suspend fun deleteWithIds(ids: List<Long>)

    @Query("DELETE FROM event_point")
    suspend fun deleteAllRecords()
}

@Dao
interface EventDurationDao {
    @Query("SELECT * FROM event_duration WHERE eventId = :eventId ORDER BY date DESC, time DESC")
    fun getRecordsForEvent(eventId: Long): Flow<List<EventDurationEntity>>

    @Query("SELECT * FROM event_duration")
    suspend fun getAllRecords(): List<EventDurationEntity>

    @Insert
    suspend fun insertRecord(record: EventDurationEntity): Long

    @Insert
    suspend fun insertRecords(records: List<EventDurationEntity>)

    @Update
    suspend fun updateRecord(record: EventDurationEntity)

    @Delete
    suspend fun deleteRecord(record: EventDurationEntity)

    @Query("DELETE FROM event_duration WHERE id IN (:ids)")
    suspend fun deleteWithIds(ids: List<Long>)

    @Query("DELETE FROM event_duration")
    suspend fun deleteAllRecords()
}