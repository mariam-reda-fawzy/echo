package com.example.data.repository

import com.example.data.local.DetectionHistoryDao
import com.example.data.local.DetectionRecord
import kotlinx.coroutines.flow.Flow

class DetectionHistoryRepository(
    private val dao: DetectionHistoryDao
) {
    val allDetections: Flow<List<DetectionRecord>> = dao.getAllDetections()
    val latestDetection: Flow<DetectionRecord?> = dao.getLatestDetection()
    val detectionCount: Flow<Int> = dao.getDetectionCount()

    fun detectionsByCategory(categoryId: String): Flow<List<DetectionRecord>> =
        dao.getDetectionsByCategory(categoryId)

    val customSoundDetections: Flow<List<DetectionRecord>> = dao.getCustomSoundDetections()

    suspend fun recordDetection(record: DetectionRecord): Long =
        dao.insertDetection(record)

    suspend fun deleteById(id: Long) =
        dao.deleteDetectionById(id)

    suspend fun clearHistory() =
        dao.clearAllDetections()
}
