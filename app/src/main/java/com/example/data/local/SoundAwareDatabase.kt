package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DetectionRecord::class, CustomSoundEntity::class],
    version = 3,
    exportSchema = false
)
abstract class SoundAwareDatabase : RoomDatabase() {
    abstract fun detectionHistoryDao(): DetectionHistoryDao
    abstract fun customSoundDao(): CustomSoundDao

    companion object {
        @Volatile
        private var INSTANCE: SoundAwareDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_sounds` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `filePath` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `vibrationEnabled` INTEGER NOT NULL,
                        `notificationEnabled` INTEGER NOT NULL,
                        `confidenceThreshold` REAL NOT NULL,
                        `cooldownSeconds` INTEGER NOT NULL,
                        `featureSignatureCsv` TEXT NOT NULL,
                        `isReady` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `custom_sounds` ADD COLUMN `alertStyle` TEXT NOT NULL DEFAULT 'STANDARD_NOTIFICATION'")
                db.execSQL("ALTER TABLE `custom_sounds` ADD COLUMN `flashlightEnabled` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `custom_sounds` ADD COLUMN `fullScreenEnabled` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `custom_sounds` ADD COLUMN `alertDurationSeconds` INTEGER NOT NULL DEFAULT 15")
                db.execSQL("ALTER TABLE `custom_sounds` ADD COLUMN `snoozeEnabled` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `custom_sounds` ADD COLUMN `alertPriority` TEXT NOT NULL DEFAULT 'HIGH'")
            }
        }

        fun getInstance(context: Context): SoundAwareDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SoundAwareDatabase::class.java,
                    "soundaware_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
