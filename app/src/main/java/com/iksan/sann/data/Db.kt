package com.iksan.sann.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity data class Message(@PrimaryKey(autoGenerate = true) val id: Long = 0, val fromUser: Boolean, val text: String, val isError: Boolean = false)
@Entity data class Memory(@PrimaryKey(autoGenerate = true) val id: Long = 0, val fact: String)
@Entity data class LogEntry(@PrimaryKey(autoGenerate = true) val id: Long = 0, val time: Long, val action: String)

@Dao
interface SannDao {
    @Query("SELECT * FROM Message ORDER BY id") fun messages(): Flow<List<Message>>
    @Query("SELECT * FROM Message WHERE isError = 0 ORDER BY id DESC LIMIT :n") suspend fun recent(n: Int): List<Message>
    @Insert suspend fun add(m: Message)
    @Query("DELETE FROM Message") suspend fun clearMessages()

    @Query("SELECT * FROM Memory ORDER BY id") fun memories(): Flow<List<Memory>>
    @Query("SELECT * FROM Memory ORDER BY id") suspend fun allMemories(): List<Memory>
    @Insert suspend fun add(m: Memory)
    @Delete suspend fun delete(m: Memory)

    @Query("SELECT * FROM LogEntry ORDER BY id DESC LIMIT 100") fun logs(): Flow<List<LogEntry>>
    @Insert suspend fun add(l: LogEntry)
}

@Database(entities = [Message::class, Memory::class, LogEntry::class], version = 1, exportSchema = false)
abstract class SannDb : RoomDatabase() {
    abstract fun dao(): SannDao
    companion object {
        @Volatile private var instance: SannDb? = null
        fun get(context: Context): SannDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, SannDb::class.java, "sann.db").build().also { instance = it }
        }
    }
}
