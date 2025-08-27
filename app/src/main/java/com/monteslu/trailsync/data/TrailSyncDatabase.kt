package com.monteslu.trailsync.data

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY lastLoaded DESC")
    fun getAllSessions(): Flow<List<Session>>
    
    @Query("SELECT * FROM sessions ORDER BY lastLoaded DESC")
    suspend fun getAllSessionsSync(): List<Session>
    
    @Query("SELECT * FROM sessions WHERE sessionId = :sessionId")
    suspend fun getSession(sessionId: String): Session?
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: Session)
    
    @Update
    suspend fun updateSession(session: Session)
    
    @Delete
    suspend fun deleteSession(session: Session)
    
    @Query("SELECT * FROM sessions WHERE sessionId = :sessionId")
    suspend fun getSessionById(sessionId: String): Session?
}

@Dao
interface MetadataDao {
    @Query("SELECT * FROM metadata_entries WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    suspend fun getMetadataForSession(sessionId: String): List<MetadataEntry>
    
    @Insert
    suspend fun insertMetadata(entry: MetadataEntry)
    
    @Insert
    suspend fun insertMetadataBatch(entries: List<MetadataEntry>)
    
    @Query("DELETE FROM metadata_entries WHERE sessionId = :sessionId")
    suspend fun deleteMetadataForSession(sessionId: String)
    
    @Query("SELECT COUNT(*) FROM metadata_entries WHERE sessionId = :sessionId")
    suspend fun getMetadataCount(sessionId: String): Int
}

@Database(
    entities = [Session::class, MetadataEntry::class],
    version = 7,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class TrailSyncDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun metadataDao(): MetadataDao
}

class Converters {
    @TypeConverter
    fun fromStringList(value: List<String>): String {
        return value.joinToString(",")
    }
    
    @TypeConverter
    fun toStringList(value: String): List<String> {
        return if (value.isEmpty()) emptyList() else value.split(",")
    }
}