package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

import com.example.wellbeing.AppProductivityEntity
import com.example.wellbeing.MovementAnalyticsDao
import com.example.wellbeing.MovementDailySummaryEntity
import com.example.wellbeing.MovementSensorStateEntity
import com.example.wellbeing.MovementSessionEntity
import com.example.wellbeing.ProductivityDao
import com.example.wellbeing.UsageAnalyticsDao
import com.example.wellbeing.UsageDailyAppEntity
import com.example.wellbeing.UsageDailySummaryEntity
import com.example.wellbeing.UsageSessionEntity

@Database(
    entities = [
        SlotEntity::class,
        HabitEntity::class,
        DayEntryEntity::class,
        DayNoteEntity::class,
        GoalEntity::class,
        ReminderEntity::class,
        VoiceNoteEntity::class,
        DayPhotoEntity::class,
        StreakFreezeEntity::class,
        ClockAlarmEntity::class,
        TimerEntity::class,
        TimerPresetEntity::class,
        WorldCityEntity::class,
        SyncMetadataEntity::class,
        DocumentEntity::class,
        UsageDailySummaryEntity::class,
        UsageDailyAppEntity::class,
        UsageSessionEntity::class,
        MovementDailySummaryEntity::class,
        MovementSessionEntity::class,
        MovementSensorStateEntity::class,
        AppProductivityEntity::class,
        PdfDocumentEntity::class
    ],
    version = 18,
    exportSchema = false
)
abstract class AdatyDatabase : RoomDatabase() {
    abstract fun slotDao(): SlotDao
    abstract fun habitDao(): HabitDao
    abstract fun dayEntryDao(): DayEntryDao
    abstract fun dayNoteDao(): DayNoteDao
    abstract fun goalDao(): GoalDao
    abstract fun reminderDao(): ReminderDao
    abstract fun voiceNoteDao(): VoiceNoteDao
    abstract fun dayPhotoDao(): DayPhotoDao
    abstract fun streakFreezeDao(): StreakFreezeDao
    abstract fun clockAlarmDao(): ClockAlarmDao
    abstract fun timerDao(): TimerDao
    abstract fun timerPresetDao(): TimerPresetDao
    abstract fun worldCityDao(): WorldCityDao
    abstract fun syncMetadataDao(): SyncMetadataDao
    abstract fun documentDao(): DocumentDao
    abstract fun usageAnalyticsDao(): UsageAnalyticsDao
    abstract fun movementAnalyticsDao(): MovementAnalyticsDao
    abstract fun productivityDao(): ProductivityDao
    abstract fun pdfDocumentDao(): PdfDocumentDao

    companion object {
        @Volatile
        private var INSTANCE: AdatyDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `voice_notes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `date` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `filePath` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_voice_notes_date` ON `voice_notes` (`date`)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `streak_freezes` (
                        `date` TEXT NOT NULL,
                        `habitId` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`date`, `habitId`),
                        FOREIGN KEY(`habitId`) REFERENCES `habits`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_streak_freezes_habitId` ON `streak_freezes` (`habitId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_streak_freezes_date` ON `streak_freezes` (`date`)")
            }
        }

        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `goals` ADD COLUMN `category` TEXT")
                db.execSQL("ALTER TABLE `goals` ADD COLUMN `targetDate` TEXT")
            }
        }

        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `clock_alarms` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timeMinutes` INTEGER NOT NULL,
                        `daysOfWeekMask` INTEGER NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `label` TEXT NOT NULL,
                        `emoji` TEXT NOT NULL,
                        `soundType` TEXT NOT NULL,
                        `soundUri` TEXT,
                        `backgroundImageUri` TEXT,
                        `vibrate` INTEGER NOT NULL,
                        `gradualVolume` INTEGER NOT NULL,
                        `snoozeMinutes` INTEGER NOT NULL,
                        `snoozeMaxCount` INTEGER NOT NULL,
                        `skipNext` INTEGER NOT NULL,
                        `linkedHabitId` INTEGER,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `timers` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `label` TEXT NOT NULL,
                        `totalDurationMs` INTEGER NOT NULL,
                        `remainingMs` INTEGER NOT NULL,
                        `endAtEpochMs` INTEGER,
                        `isRunning` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `timer_presets` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `label` TEXT NOT NULL,
                        `durationSeconds` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `world_cities` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `cityKey` TEXT NOT NULL,
                        `nameAr` TEXT NOT NULL,
                        `nameDe` TEXT NOT NULL,
                        `countryAr` TEXT NOT NULL,
                        `countryDe` TEXT NOT NULL,
                        `timeZoneId` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_world_cities_cityKey` ON `world_cities` (`cityKey`)")
            }
        }

        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `timers` ADD COLUMN `soundType` TEXT NOT NULL DEFAULT 'SYSTEM'")
                db.execSQL("ALTER TABLE `timers` ADD COLUMN `soundUri` TEXT")
            }
        }

        internal val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `day_photos` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `date` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `filePath` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_day_photos_date` ON `day_photos` (`date`)")
            }
        }

        internal val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `habits` ADD COLUMN `allDay` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `habits` ADD COLUMN `startMinutes` INTEGER")
                db.execSQL("ALTER TABLE `habits` ADD COLUMN `endMinutes` INTEGER")
                db.execSQL("ALTER TABLE `habits` ADD COLUMN `repeatType` TEXT")
                db.execSQL("ALTER TABLE `habits` ADD COLUMN `repeatInterval` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `habits` ADD COLUMN `repeatDaysMask` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `habits` ADD COLUMN `repeatMonthlyMode` TEXT NOT NULL DEFAULT 'DAY_OF_MONTH'")
                db.execSQL("ALTER TABLE `habits` ADD COLUMN `repeatEndType` TEXT NOT NULL DEFAULT 'NEVER'")
                db.execSQL("ALTER TABLE `habits` ADD COLUMN `repeatEndCount` INTEGER")
            }
        }

        internal val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `habits` ADD COLUMN `excludedDatesCsv` TEXT NOT NULL DEFAULT ''")
            }
        }

        internal val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `day_entries` ADD COLUMN `missed` INTEGER NOT NULL DEFAULT 0")
            }
        }

        internal val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_metadata` (
                        `entityType` TEXT NOT NULL,
                        `localKey` TEXT NOT NULL,
                        `syncId` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        `cloudStatus` TEXT NOT NULL,
                        `progressCurrent` INTEGER NOT NULL,
                        `progressTotal` INTEGER NOT NULL,
                        `remoteSha256` TEXT,
                        `remoteTotalBytes` INTEGER NOT NULL,
                        `remoteFileName` TEXT,
                        `remoteMimeType` TEXT,
                        `lastError` TEXT,
                        PRIMARY KEY(`entityType`, `localKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sync_metadata_syncId` ON `sync_metadata` (`syncId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_metadata_entityType_deleted` ON `sync_metadata` (`entityType`, `deleted`)")
            }
        }

        internal val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `reminders` ADD COLUMN `vibrate` INTEGER NOT NULL DEFAULT 1")
            }
        }

        internal val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `documents` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `pinned` INTEGER NOT NULL,
                        `repeatType` TEXT NOT NULL,
                        `repeatInterval` INTEGER NOT NULL,
                        `repeatDaysMask` INTEGER NOT NULL,
                        `startDate` TEXT,
                        `endDate` TEXT,
                        `excludedDatesCsv` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_documents_pinned` ON `documents` (`pinned`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_documents_updatedAt` ON `documents` (`updatedAt`)")
            }
        }

        internal val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `goals` ADD COLUMN `linkedGroupId` TEXT")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_goals_linkedGroupId` ON `goals` (`linkedGroupId`)")
            }
        }

        internal val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `usage_daily_summaries` (
                        `dateIso` TEXT NOT NULL,
                        `totalForegroundMs` INTEGER NOT NULL,
                        `unlockCount` INTEGER NOT NULL,
                        `sessionCount` INTEGER NOT NULL,
                        `longestSessionMs` INTEGER NOT NULL,
                        `uniqueAppsCount` INTEGER NOT NULL,
                        `hourlyForegroundMsCsv` TEXT NOT NULL,
                        `hourlyUnlocksCsv` TEXT NOT NULL,
                        `lastUpdatedMs` INTEGER NOT NULL,
                        PRIMARY KEY(`dateIso`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `usage_daily_apps` (
                        `dateIso` TEXT NOT NULL,
                        `packageName` TEXT NOT NULL,
                        `appLabel` TEXT NOT NULL,
                        `foregroundMs` INTEGER NOT NULL,
                        `launchCount` INTEGER NOT NULL,
                        `lastUsedAtMs` INTEGER NOT NULL,
                        `hourlyForegroundMsCsv` TEXT NOT NULL,
                        PRIMARY KEY(`dateIso`, `packageName`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_usage_daily_apps_dateIso` ON `usage_daily_apps` (`dateIso`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_usage_daily_apps_packageName` ON `usage_daily_apps` (`packageName`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `usage_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `startTimeMs` INTEGER NOT NULL,
                        `endTimeMs` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `primaryPackageName` TEXT NOT NULL,
                        `primaryAppLabel` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_usage_sessions_dateIso` ON `usage_sessions` (`dateIso`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_usage_sessions_primaryPackageName` ON `usage_sessions` (`primaryPackageName`)")
            }
        }

        internal val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `movement_daily_summaries` (
                        `dateIso` TEXT NOT NULL,
                        `steps` INTEGER NOT NULL,
                        `estimatedDistanceMeters` REAL NOT NULL,
                        `walkingDurationMs` INTEGER NOT NULL,
                        `phoneWhileWalkingSteps` INTEGER NOT NULL,
                        `phoneWhileWalkingMs` INTEGER NOT NULL,
                        `phoneWhileWalkingSessions` INTEGER NOT NULL,
                        `hourlyStepsCsv` TEXT NOT NULL,
                        `hourlyPhoneWalkMsCsv` TEXT NOT NULL,
                        `lastUpdatedMs` INTEGER NOT NULL,
                        PRIMARY KEY(`dateIso`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `movement_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `startTimeMs` INTEGER NOT NULL,
                        `endTimeMs` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `steps` INTEGER NOT NULL,
                        `distanceMeters` REAL NOT NULL,
                        `isPhoneWhileWalking` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_movement_sessions_dateIso` ON `movement_sessions` (`dateIso`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_movement_sessions_isPhoneWhileWalking` ON `movement_sessions` (`isPhoneWhileWalking`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `movement_sensor_state` (
                        `id` INTEGER NOT NULL,
                        `lastRawBootCounter` INTEGER NOT NULL,
                        `lastSampleTimeMs` INTEGER NOT NULL,
                        `lastSampleDateIso` TEXT NOT NULL,
                        `strideLengthMeters` REAL NOT NULL,
                        `dailyStepGoal` INTEGER NOT NULL,
                        `screenOnActive` INTEGER NOT NULL,
                        `screenOnStartTimeMs` INTEGER NOT NULL,
                        `screenOnStartBootCounter` INTEGER NOT NULL,
                        `trackingStartedDateIso` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        internal val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `app_productivity_categories` (
                        `packageName` TEXT NOT NULL,
                        `appLabel` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`packageName`)
                    )
                    """.trimIndent()
                )
            }
        }

        internal val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pdf_documents` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `localPath` TEXT NOT NULL,
                        `pageCount` INTEGER NOT NULL,
                        `currentPage` INTEGER NOT NULL,
                        `bookmarkPage` INTEGER NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        `lastOpenedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pdf_documents_lastOpenedAt` ON `pdf_documents` (`lastOpenedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pdf_documents_addedAt` ON `pdf_documents` (`addedAt`)")
                db.execSQL("ALTER TABLE `clock_alarms` ADD COLUMN `followUpType` TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE `clock_alarms` ADD COLUMN `followUpUri` TEXT")
                db.execSQL("ALTER TABLE `clock_alarms` ADD COLUMN `followUpLabel` TEXT")
                db.execSQL("ALTER TABLE `reminders` ADD COLUMN `followUpType` TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE `reminders` ADD COLUMN `followUpUri` TEXT")
                db.execSQL("ALTER TABLE `reminders` ADD COLUMN `followUpLabel` TEXT")
            }
        }

        fun getInstance(context: Context): AdatyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AdatyDatabase::class.java,
                    "adaty_local.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                        MIGRATION_13_14,
                        MIGRATION_14_15,
                        MIGRATION_15_16,
                        MIGRATION_16_17,
                        MIGRATION_17_18
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

