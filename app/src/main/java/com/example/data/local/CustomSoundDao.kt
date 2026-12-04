package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomSoundDao {

    @Query("SELECT * FROM custom_sounds ORDER BY createdAtMillis DESC")
    fun getAllCustomSounds(): Flow<List<CustomSoundEntity>>

    @Query("SELECT * FROM custom_sounds WHERE isEnabled = 1 AND isReady = 1 ORDER BY createdAtMillis DESC")
    fun getEnabledReadyCustomSounds(): Flow<List<CustomSoundEntity>>

    @Query("SELECT * FROM custom_sounds WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CustomSoundEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(sound: CustomSoundEntity): Long

    @Update
    suspend fun update(sound: CustomSoundEntity)

    @Delete
    suspend fun delete(sound: CustomSoundEntity)

    @Query("UPDATE custom_sounds SET isEnabled = :enabled, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM custom_sounds WHERE id = :id")
    suspend fun deleteById(id: Long)
}
