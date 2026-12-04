package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "detection_history")
data class DetectionRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val categoryId: String,
    val soundName: String,
    val yamnetLabel: String,
    val confidence: Float,
    val timestampMillis: Long = System.currentTimeMillis()
)
