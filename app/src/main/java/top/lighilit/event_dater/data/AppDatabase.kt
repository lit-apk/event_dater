package top.lighilit.event_dater.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        EventEntity::class,
        EventPointEntity::class,
        EventDurationEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun eventDao(): EventDao
    abstract fun eventPointDao(): EventPointDao
    abstract fun eventDurationDao(): EventDurationDao

    fun databaseFilePath(): String {
        val supportDb = openHelper.writableDatabase
        for (field in supportDb.javaClass.declaredFields) {
            field.isAccessible = true
            val value = field.get(supportDb)
            if (value is android.database.sqlite.SQLiteDatabase) {
                return value.path!!
            }
        }
        throw IllegalStateException("Cannot resolve database path")
    }

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context, "event_dater.db").also { INSTANCE = it }
            }
        }

        fun buildDatabase(context: Context, name: String): AppDatabase {
            return Room.databaseBuilder(context, AppDatabase::class.java, name)
                .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
                .build()
        }
    }
}