package com.example.data.repository

import com.example.data.local.CustomSoundDao
import com.example.data.local.CustomSoundEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class CustomSoundRepository(
    private val dao: CustomSoundDao
) {
    val allCustomSounds: Flow<List<CustomSoundEntity>> = dao.getAllCustomSounds()

    val enabledReadyCustomSounds: Flow<List<CustomSoundEntity>> = dao.getEnabledReadyCustomSounds()

    suspend fun getById(id: Long): CustomSoundEntity? = dao.getById(id)

    suspend fun insert(sound: CustomSoundEntity): Long = dao.insert(sound)

    suspend fun update(sound: CustomSoundEntity) = dao.update(
        sound.copy(updatedAtMillis = System.currentTimeMillis())
    )

    suspend fun setEnabled(id: Long, enabled: Boolean) = dao.setEnabled(id, enabled)

    /**
     * Deletes both the Room database record and the associated private audio recording file.
     */
    suspend fun delete(sound: CustomSoundEntity) {
        dao.delete(sound)
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(sound.filePath)
                if (file.exists()) {
                    file.delete()
                }
            }
        }
    }
}
