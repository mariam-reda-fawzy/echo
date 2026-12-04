package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DetectionHistoryDao {

    @Query("SELECT * FROM detection_history ORDER BY timestampMillis DESC")
    fun getAllDetections(): Flow<List<DetectionRecord>>

    @Query("SELECT * FROM detection_history WHERE categoryId = :categoryId ORDER BY timestampMillis DESC")
    fun getDetectionsByCategory(categoryId: String): Flow<List<DetectionRecord>>

    @Query("SELECT * FROM detection_history WHERE categoryId LIKE 'custom_%' ORDER BY timestampMillis DESC")
    fun getCustomSoundDetections(): Flow<List<DetectionRecord>>

    @Query("SELECT * FROM detection_history ORDER BY timestampMillis DESC LIMIT 1")
    fun getLatestDetection(): Flow<DetectionRecord?>

    @Query("SELECT COUNT(*) FROM detection_history")
    fun getDetectionCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDetection(record: DetectionRecord): Long

    @Query("DELETE FROM detection_history WHERE id = :id")
    suspend fun deleteDetectionById(id: Long)

    @Query("DELETE FROM detection_history")
    suspend fun clearAllDetections()
}
