package com.armanmaurya.archiv.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.armanmaurya.archiv.data.local.entities.DocumentHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentHistoryDao {

    /** Insert or update an access record (REPLACE upserts on the PK `uri`). */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: DocumentHistoryEntity)

    /** Stream all history entries, newest first. */
    @Query("SELECT * FROM document_history ORDER BY accessedAtMillis DESC")
    fun observeAll(): Flow<List<DocumentHistoryEntity>>

    /** Remove a single stale entry (e.g. document was deleted externally). */
    @Query("DELETE FROM document_history WHERE uri = :uri")
    suspend fun delete(uri: String)

    /** Remove all history entries. */
    @Query("DELETE FROM document_history")
    suspend fun clearAll()
}
