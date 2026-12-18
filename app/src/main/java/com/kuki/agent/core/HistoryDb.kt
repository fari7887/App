package com.kuki.agent.core

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "history")
data class HistoryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val commandId: String,
    val command: String,
    val source: String, // voice|type|tile|widget|chip
    val startedAt: Long,
    val durationMs: Long = 0,
    val result: String, // Done|Failed|Stopped|Cancelled|Expired|Chat
    val reply: String = "",
    val risk: String = "safe",
    val actionsJson: String = "[]",
    val journalJson: String = "[]",
    val provider: String = ""
)

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY startedAt DESC LIMIT 500")
    fun observeAll(): Flow<List<HistoryEntry>>

    @Insert
    suspend fun insert(entry: HistoryEntry): Long

    @Update
    suspend fun update(entry: HistoryEntry)

    @Query("DELETE FROM history")
    suspend fun clearAll()

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM history")
    suspend fun count(): Int

    @Query("DELETE FROM history WHERE id NOT IN (SELECT id FROM history ORDER BY startedAt DESC LIMIT 500)")
    suspend fun trim()
}

@Database(entities = [HistoryEntry::class], version = 1, exportSchema = false)
abstract class AikoDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    companion object {
        @Volatile private var instance: AikoDatabase? = null
        fun get(context: Context): AikoDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AikoDatabase::class.java, "aiko.db")
                .fallbackToDestructiveMigration()
                .build().also { instance = it }
        }
    }
}
