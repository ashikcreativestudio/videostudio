package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Query("SELECT * FROM video_history ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<HistoryVideoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: HistoryVideoEntity): Long

    @Query("DELETE FROM video_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM video_history")
    suspend fun clearAll()
}
