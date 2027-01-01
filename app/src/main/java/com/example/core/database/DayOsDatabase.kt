package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AiAndBackupDao
import com.example.data.local.dao.AssetDao
import com.example.data.local.dao.BodyAndSleepDao
import com.example.data.local.dao.ExtensionModulesDao
import com.example.data.local.dao.PlanDao
import com.example.data.local.dao.ProfileAndModuleDao
import com.example.data.local.dao.TaskAndHabitDao
import com.example.data.local.entity.AiChatMessageEntity
import com.example.data.local.entity.AiChatSessionEntity
import com.example.data.local.entity.AiMemoryEntity
import com.example.data.local.entity.AiModelConfigEntity
import com.example.data.local.entity.AiModulePermissionEntity
import com.example.data.local.entity.AiVectorChunkEntity
import com.example.data.local.entity.AppModuleEntity
import com.example.data.local.entity.AssetAccountEntity
import com.example.data.local.entity.AssetLiabilityEntity
import com.example.data.local.entity.AssetTransactionEntity
import com.example.data.local.entity.BodyMeasurementEntity
import com.example.data.local.entity.BodyMetricEntity
import com.example.data.local.entity.ChannelIntegrationEntity
import com.example.data.local.entity.DailyStatusEntity
import com.example.data.local.entity.DiaryEntryEntity
import com.example.data.local.entity.DietLogEntity
import com.example.data.local.entity.ExerciseLogEntity
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HydrationLogEntity
import com.example.data.local.entity.KnowledgeNoteEntity
import com.example.data.local.entity.LocalBackupSnapshotEntity
import com.example.data.local.entity.NotificationEntity
import com.example.data.local.entity.PlanCalendarMarkEntity
import com.example.data.local.entity.PlanDayEntity
import com.example.data.local.entity.PlanEntity
import com.example.data.local.entity.PlanMaintenanceRecordEntity
import com.example.data.local.entity.PlanMilestoneEntity
import com.example.data.local.entity.ProjectItemEntity
import com.example.data.local.entity.SavedRecipeEntity
import com.example.data.local.entity.SleepAudioEventEntity
import com.example.data.local.entity.SleepRecordEntity
import com.example.data.local.entity.StorageItemEntity
import com.example.data.local.entity.StudyItemEntity
import com.example.data.local.entity.TaskEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.data.local.entity.WorkoutSessionEntity

@Database(
    entities = [
        UserProfileEntity::class,
        AppModuleEntity::class,
        BodyMetricEntity::class,
        BodyMeasurementEntity::class,
        SleepRecordEntity::class,
        SleepAudioEventEntity::class,
        DietLogEntity::class,
        ExerciseLogEntity::class,
        HydrationLogEntity::class,
        WorkoutSessionEntity::class,
        PlanEntity::class,
        PlanDayEntity::class,
        PlanCalendarMarkEntity::class,
        PlanMilestoneEntity::class,
        PlanMaintenanceRecordEntity::class,
        TaskEntity::class,
        HabitEntity::class,
        AssetAccountEntity::class,
        AssetTransactionEntity::class,
        AssetLiabilityEntity::class,
        AiModelConfigEntity::class,
        AiMemoryEntity::class,
        AiVectorChunkEntity::class,
        AiModulePermissionEntity::class,
        AiChatMessageEntity::class,
        AiChatSessionEntity::class,
        LocalBackupSnapshotEntity::class,
        NotificationEntity::class,
        StudyItemEntity::class,
        DiaryEntryEntity::class,
        KnowledgeNoteEntity::class,
        ProjectItemEntity::class,
        StorageItemEntity::class,
        ChannelIntegrationEntity::class,
        DailyStatusEntity::class,
        SavedRecipeEntity::class
    ],
    version = DayOsDatabase.SCHEMA_VERSION,
    exportSchema = false
)
abstract class DayOsDatabase : RoomDatabase() {
    abstract fun profileAndModuleDao(): ProfileAndModuleDao
    abstract fun bodyAndSleepDao(): BodyAndSleepDao
    abstract fun planDao(): PlanDao
    abstract fun taskAndHabitDao(): TaskAndHabitDao
    abstract fun assetDao(): AssetDao
    abstract fun aiAndBackupDao(): AiAndBackupDao
    abstract fun extensionModulesDao(): ExtensionModulesDao

    companion object {
        const val DATABASE_NAME = "dayos_local.db"
        const val SCHEMA_VERSION = 5

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `workout_sessions` (
                        `id` TEXT NOT NULL,
                        `activityType` TEXT NOT NULL,
                        `motionState` TEXT NOT NULL,
                        `localDate` TEXT NOT NULL,
                        `startedAtMs` INTEGER NOT NULL,
                        `durationSeconds` INTEGER NOT NULL,
                        `distanceMeters` REAL NOT NULL,
                        `steps` INTEGER NOT NULL,
                        `caloriesKcal` INTEGER NOT NULL,
                        `avgPaceText` TEXT NOT NULL,
                        `encodedRoute` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_workout_sessions_localDate` ON `workout_sessions` (`localDate`)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `diet_logs` ADD COLUMN `photoPath` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `sleep_records` ADD COLUMN `deepMinutes` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sleep_records` ADD COLUMN `lightMinutes` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sleep_records` ADD COLUMN `remMinutes` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sleep_records` ADD COLUMN `awakeMinutes` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sleep_records` ADD COLUMN `snoreCount` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sleep_records` ADD COLUMN `sleepTalkCount` INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sleep_audio_events` (
                        `id` TEXT NOT NULL,
                        `sleepRecordId` TEXT NOT NULL,
                        `localDate` TEXT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `timestampMs` INTEGER NOT NULL,
                        `durationSec` INTEGER NOT NULL,
                        `peakDb` INTEGER NOT NULL,
                        `clipPath` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sleep_audio_events_localDate` ON `sleep_audio_events` (`localDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sleep_audio_events_timestampMs` ON `sleep_audio_events` (`timestampMs`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_items` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subject` TEXT NOT NULL,
                        `completedMinutes` INTEGER NOT NULL,
                        `targetMinutes` INTEGER NOT NULL,
                        `pomodoroCount` INTEGER NOT NULL,
                        `reviewNote` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `diary_entries` (
                        `id` TEXT NOT NULL,
                        `localDate` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `mood` TEXT NOT NULL,
                        `tags` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_diary_entries_localDate` ON `diary_entries` (`localDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_diary_entries_createdAtMs` ON `diary_entries` (`createdAtMs`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `knowledge_notes` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `tags` TEXT NOT NULL,
                        `pinned` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_knowledge_notes_pinned` ON `knowledge_notes` (`pinned`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_knowledge_notes_updatedAtMs` ON `knowledge_notes` (`updatedAtMs`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `project_items` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `progressPercent` INTEGER NOT NULL,
                        `deadlineDate` TEXT NOT NULL,
                        `milestonesEncoded` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `asset_liabilities` ADD COLUMN `totalPeriods` INTEGER NOT NULL DEFAULT 12")
                db.execSQL("ALTER TABLE `asset_liabilities` ADD COLUMN `paidPeriods` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `asset_liabilities` ADD COLUMN `principalCents` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `asset_liabilities` ADD COLUMN `annualRateBps` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `asset_liabilities` ADD COLUMN `penaltyRateBps` INTEGER NOT NULL DEFAULT 300")
                db.execSQL("ALTER TABLE `asset_liabilities` ADD COLUMN `repaymentMethod` TEXT NOT NULL DEFAULT '等额本息'")
                db.execSQL("ALTER TABLE `asset_liabilities` ADD COLUMN `bankBillNote` TEXT NOT NULL DEFAULT ''")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `storage_items` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `location` TEXT NOT NULL,
                        `purchasePriceCents` INTEGER NOT NULL,
                        `estimatedValueCents` INTEGER NOT NULL,
                        `purchaseDate` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_storage_items_category` ON `storage_items` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_storage_items_updatedAtMs` ON `storage_items` (`updatedAtMs`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `channel_integrations` (
                        `id` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `endpointUrl` TEXT NOT NULL,
                        `secretRef` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `connected` INTEGER NOT NULL,
                        `lastStatusNote` TEXT NOT NULL,
                        `lastSyncedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE `ai_chat_messages` ADD COLUMN `attachmentType` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ai_chat_messages` ADD COLUMN `attachmentLabel` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ai_chat_messages` ADD COLUMN `attachmentPath` TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_chat_sessions` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `previewText` TEXT NOT NULL,
                        `pinned` INTEGER NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_chat_sessions_updatedAtMs` ON `ai_chat_sessions` (`updatedAtMs`)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_statuses` (
                        `localDate` TEXT NOT NULL,
                        `monthKey` TEXT NOT NULL,
                        `completedCount` INTEGER NOT NULL,
                        `totalCount` INTEGER NOT NULL,
                        `statusCode` TEXT NOT NULL,
                        `waterMl` INTEGER NOT NULL DEFAULT 0,
                        `dietKcal` INTEGER NOT NULL DEFAULT 0,
                        `sleepScore` INTEGER NOT NULL DEFAULT 0,
                        `note` TEXT NOT NULL DEFAULT '',
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`localDate`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_statuses_monthKey` ON `daily_statuses` (`monthKey`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_recipes` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `authorName` TEXT NOT NULL,
                        `authorLocation` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `coverUrl` TEXT NOT NULL,
                        `sourceUrl` TEXT NOT NULL,
                        `ingredientsJson` TEXT NOT NULL,
                        `stepsJson` TEXT NOT NULL,
                        `estimatedKcal` INTEGER NOT NULL,
                        `savedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_recipes_savedAtMs` ON `saved_recipes` (`savedAtMs`)")
            }
        }

        /**
         * Explicit forward migration registry.
         * Never enable destructive fallback in production builds to guarantee zero local data loss.
         */
        val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)

        fun build(context: Context): DayOsDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                DayOsDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(*ALL_MIGRATIONS)
                .build()
        }

        fun buildInMemory(context: Context): DayOsDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                DayOsDatabase::class.java
            )
                .allowMainThreadQueries()
                .build()
        }
    }
}
