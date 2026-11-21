package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SlotEntity::class,
        HabitEntity::class,
        DayEntryEntity::class,
        DayNoteEntity::class,
        GoalEntity::class,
        ReminderEntity::class,
        VoiceNoteEntity::class,
        StreakFreezeEntity::class
    ],
    version = 4,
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
    abstract fun streakFreezeDao(): StreakFreezeDao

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

        fun getInstance(context: Context): AdatyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AdatyDatabase::class.java,
                    "adaty_local.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
