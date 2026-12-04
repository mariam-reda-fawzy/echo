package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_sounds")
data class CustomSoundEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val filePath: String,
    val durationMs: Long,
    val sourceType: String, // "RECORDED" or "IMPORTED"
    val isEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val notificationEnabled: Boolean = true,
    val confidenceThreshold: Float = DEFAULT_THRESHOLD,
    val cooldownSeconds: Int = DEFAULT_COOLDOWN_SECONDS,
    val featureSignatureCsv: String,
    val isReady: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val SOURCE_RECORDED = "RECORDED"
        const val SOURCE_IMPORTED = "IMPORTED"
        const val MIN_THRESHOLD = 0.55f
        const val MAX_THRESHOLD = 0.95f
        const val DEFAULT_THRESHOLD = 0.78f
        const val MIN_COOLDOWN_SECONDS = 5
        const val MAX_COOLDOWN_SECONDS = 60
        const val DEFAULT_COOLDOWN_SECONDS = 10
        const val CUSTOM_CATEGORY_PREFIX = "custom_"

        fun categoryIdFor(customSoundId: Long): String = "$CUSTOM_CATEGORY_PREFIX$customSoundId"
    }
}
