package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val id: String = DEFAULT_PROFILE_ID,
    val name: String,
    val gender: String,
    val heightMm: Int,
    val startWeightTenthKg: Int,
    val currentWeightTenthKg: Int,
    val targetWeightTenthKg: Int,
    val streakDays: Int,
    val currentWeek: Int,
    val wakeTimeMinutes: Int,
    val sleepTimeMinutes: Int,
    val primaryGoal: String,
    val updatedAtMs: Long
) {
    companion object {
        const val DEFAULT_PROFILE_ID = "profile_primary"
    }
}

@Entity(tableName = "app_modules")
data class AppModuleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val category: String,
    val route: String,
    val enabled: Boolean,
    val pinnedToHome: Boolean,
    val sortOrder: Int
)

@Entity(
    tableName = "body_metrics",
    indices = [Index(value = ["localDate"], unique = true)]
)
data class BodyMetricEntity(
    @PrimaryKey val id: String,
    val localDate: String,
    val weightTenthKg: Int,
    val bodyFatPermille: Int,
    val bmrKcal: Int,
    val bodyScore: Int,
    val recordedAtMs: Long
)

@Entity(
    tableName = "body_measurements",
    indices = [Index(value = ["partKey", "localDate"], unique = true)]
)
data class BodyMeasurementEntity(
    @PrimaryKey val id: String,
    val partKey: String,
    val label: String,
    val localDate: String,
    val valueMm: Int,
    val delta30dMm: Int,
    val sortOrder: Int,
    val recordedAtMs: Long
)

@Entity(
    tableName = "sleep_records",
    indices = [Index(value = ["localDate"], unique = true)]
)
data class SleepRecordEntity(
    @PrimaryKey val id: String,
    val localDate: String,
    val dayShortLabel: String,
    val bedTimeMinutes: Int,
    val wakeTimeMinutes: Int,
    val durationMinutes: Int,
    val deepSleepPercent: Int,
    val score: Int,
    val rating: String,
    val note: String,
    val recordedAtMs: Long,
    val deepMinutes: Int = 0,
    val lightMinutes: Int = 0,
    val remMinutes: Int = 0,
    val awakeMinutes: Int = 0,
    val snoreCount: Int = 0,
    val sleepTalkCount: Int = 0
)

@Entity(
    tableName = "sleep_audio_events",
    indices = [Index(value = ["localDate"]), Index(value = ["timestampMs"])]
)
data class SleepAudioEventEntity(
    @PrimaryKey val id: String,
    val sleepRecordId: String,
    val localDate: String,
    val eventType: String, // SNORE | SLEEP_TALK | NOISE
    val timestampMs: Long,
    val durationSec: Int,
    val peakDb: Int,
    val clipPath: String
)

@Entity(
    tableName = "diet_logs",
    indices = [Index(value = ["localDate"])]
)
data class DietLogEntity(
    @PrimaryKey val id: String,
    val localDate: String,
    val title: String,
    val mealType: String,
    val energyKcal: Int,
    val note: String,
    val loggedAtMs: Long,
    val photoPath: String = ""
)

@Entity(
    tableName = "exercise_logs",
    indices = [Index(value = ["localDate"])]
)
data class ExerciseLogEntity(
    @PrimaryKey val id: String,
    val localDate: String,
    val title: String,
    val durationMinutes: Int,
    val burnedKcal: Int,
    val note: String,
    val loggedAtMs: Long
)

@Entity(
    tableName = "hydration_logs",
    indices = [Index(value = ["localDate"], unique = true)]
)
data class HydrationLogEntity(
    @PrimaryKey val id: String,
    val localDate: String,
    val volumeMl: Int,
    val goalMl: Int,
    val updatedAtMs: Long
)

@Entity(
    tableName = "workout_sessions",
    indices = [Index(value = ["localDate"])]
)
data class WorkoutSessionEntity(
    @PrimaryKey val id: String,
    val activityType: String,
    val motionState: String,
    val localDate: String,
    val startedAtMs: Long,
    val durationSeconds: Long,
    val distanceMeters: Double,
    val steps: Int,
    val caloriesKcal: Int,
    val avgPaceText: String,
    val encodedRoute: String,
    val note: String
)

@Entity(tableName = "plans")
data class PlanEntity(
    @PrimaryKey val id: String,
    val scope: String, // WEEKLY | MONTHLY | LONG_TERM
    val title: String,
    val subtitle: String,
    val startDate: String,
    val endDate: String,
    val versionNumber: Int, // e.g. 12 -> v1.2
    val isLocked: Boolean,
    val completionPercent: Int,
    val stabilityPercent: Int,
    val dietCompliance: String,
    val workoutCompliance: String,
    val sleepCompliance: String,
    val weeklyAdjustLimit: Int,
    val weeklyAdjustUsed: Int,
    val updatedAtMs: Long
) {
    companion object {
        const val ACTIVE_WEEKLY_ID = "plan_weekly_active"
    }
}

@Entity(
    tableName = "plan_days",
    foreignKeys = [
        ForeignKey(
            entity = PlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["planId"]), Index(value = ["localDate"])]
)
data class PlanDayEntity(
    @PrimaryKey val id: String,
    val planId: String,
    val localDate: String,
    val dayOfWeekLabel: String,
    val dateShortLabel: String,
    val title: String,
    val status: String, // COMPLETED | ADJUSTED | ACTIVE | UPCOMING | ABSENT
    val detail: String,
    val sortOrder: Int
)

@Entity(
    tableName = "plan_calendar_marks",
    indices = [Index(value = ["monthKey", "dayOfMonth"], unique = true)]
)
data class PlanCalendarMarkEntity(
    @PrimaryKey val id: String,
    val monthKey: String, // e.g. "2026-12"
    val dayOfMonth: Int,
    val markType: String // COMPLETED | PARTIAL | REST | ABSENT | PLANNED
)

@Entity(tableName = "plan_milestones")
data class PlanMilestoneEntity(
    @PrimaryKey val id: String,
    val horizon: String,
    val title: String,
    val targetDate: String,
    val progressPermille: Int,
    val versionNumber: Int,
    val summary: String,
    val sortOrder: Int
)

@Entity(
    tableName = "plan_maintenance_records",
    foreignKeys = [
        ForeignKey(
            entity = PlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["planId"]), Index(value = ["createdAtMs"])]
)
data class PlanMaintenanceRecordEntity(
    @PrimaryKey val id: String,
    val planId: String,
    val targetDateLabel: String,
    val recordType: String, // 局部调整 | 缺席记录 | 周期复盘
    val reason: String,
    val versionNumber: Int,
    val impactNote: String,
    val appliedChanges: String,
    val createdAtMs: Long
)

@Entity(
    tableName = "tasks",
    indices = [Index(value = ["scheduledDate"]), Index(value = ["completed"])]
)
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val scheduledDate: String,
    val timeLabel: String,
    val category: String,
    val priority: String, // HIGH | MEDIUM | LOW
    val repeatRule: String,
    val reminderEnabled: Boolean,
    val completed: Boolean,
    val completedAtMs: Long?,
    val createdAtMs: Long
)

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey val id: String,
    val title: String,
    val targetLabel: String,
    val streakDays: Int,
    val lastCheckedDate: String?,
    val createdAtMs: Long
)

@Entity(tableName = "asset_accounts")
data class AssetAccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val channel: String, // 银行卡 | 现金 | 微信 | 支付宝
    val balanceCents: Long,
    val currencyCode: String,
    val note: String,
    val sortOrder: Int,
    val updatedAtMs: Long
)

@Entity(
    tableName = "asset_transactions",
    foreignKeys = [
        ForeignKey(
            entity = AssetAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["accountId"]), Index(value = ["occurredAtMs"])]
)
data class AssetTransactionEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val accountNameSnapshot: String,
    val title: String,
    val category: String,
    val amountCents: Long, // positive = income, negative = expense
    val currencyCode: String,
    val localDate: String,
    val occurredAtMs: Long
)

@Entity(tableName = "asset_liabilities")
data class AssetLiabilityEntity(
    @PrimaryKey val id: String,
    val title: String,
    val totalAmountCents: Long,
    val remainingAmountCents: Long,
    val monthlyPaymentCents: Long,
    val nextDueDateLabel: String,
    val updatedAtMs: Long,
    val totalPeriods: Int = 12,
    val paidPeriods: Int = 0,
    val principalCents: Long = 0L,
    val annualRateBps: Int = 0,
    val penaltyRateBps: Int = 300, // Unified 3.00%
    val repaymentMethod: String = "等额本息",
    val bankBillNote: String = ""
)

@Entity(tableName = "ai_model_configs")
data class AiModelConfigEntity(
    @PrimaryKey val role: String, // CHAT | VISION | EMBEDDING
    val providerType: String, // LOCAL | THIRD_PARTY
    val baseUrl: String,
    val modelName: String,
    val secretKeyRef: String, // Pointer into LocalSecretStore (no plaintext key in DB)
    val connected: Boolean,
    val latencyMs: Int,
    val lastTestedNote: String,
    val updatedAtMs: Long
)

@Entity(
    tableName = "ai_memories",
    indices = [Index(value = ["pinned"]), Index(value = ["updatedAtMs"])]
)
data class AiMemoryEntity(
    @PrimaryKey val id: String,
    val category: String,
    val content: String,
    val pinned: Boolean,
    val sourceModule: String,
    val updatedAtMs: Long
)

@Entity(
    tableName = "ai_vector_chunks",
    indices = [Index(value = ["sourceType", "sourceId"])]
)
data class AiVectorChunkEntity(
    @PrimaryKey val id: String,
    val sourceType: String,
    val sourceId: String,
    val contentPreview: String,
    val dimension: Int,
    val updatedAtMs: Long
)

@Entity(tableName = "ai_module_permissions")
data class AiModulePermissionEntity(
    @PrimaryKey val moduleId: String,
    val moduleName: String,
    val canRead: Boolean,
    val canWrite: Boolean,
    val sortOrder: Int,
    val updatedAtMs: Long
)

@Entity(
    tableName = "ai_chat_messages",
    indices = [Index(value = ["sessionId", "createdAtMs"])]
)
data class AiChatMessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val isUser: Boolean,
    val text: String,
    val toolStepsEncoded: String,
    val actionId: String?,
    val actionTitle: String?,
    val actionSubtitle: String?,
    val actionType: String?,
    val actionExecuted: Boolean,
    val createdAtMs: Long,
    val attachmentType: String = "", // "" | IMAGE | FILE | SCREEN
    val attachmentLabel: String = "",
    val attachmentPath: String = ""
)

@Entity(
    tableName = "ai_chat_sessions",
    indices = [Index(value = ["updatedAtMs"])]
)
data class AiChatSessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val previewText: String,
    val pinned: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(
    tableName = "local_backup_snapshots",
    indices = [Index(value = ["createdAtMs"])]
)
data class LocalBackupSnapshotEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val sizeBytes: Long,
    val schemaVersion: Int,
    val encrypted: Boolean,
    val createdAtMs: Long
)

@Entity(
    tableName = "notifications",
    indices = [Index(value = ["createdAtMs"])]
)
data class NotificationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    val read: Boolean,
    val createdAtMs: Long
)

@Entity(tableName = "study_items")
data class StudyItemEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subject: String,
    val completedMinutes: Int,
    val targetMinutes: Int,
    val pomodoroCount: Int,
    val reviewNote: String,
    val updatedAtMs: Long
)

@Entity(
    tableName = "diary_entries",
    indices = [Index(value = ["localDate"]), Index(value = ["createdAtMs"])]
)
data class DiaryEntryEntity(
    @PrimaryKey val id: String,
    val localDate: String,
    val title: String,
    val content: String,
    val mood: String, // 平静 | 开心 | 专注 | 疲惫 | 焦虑
    val tags: String,
    val createdAtMs: Long
)

@Entity(
    tableName = "knowledge_notes",
    indices = [Index(value = ["pinned"]), Index(value = ["updatedAtMs"])]
)
data class KnowledgeNoteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val content: String,
    val tags: String,
    val pinned: Boolean,
    val updatedAtMs: Long
)

@Entity(tableName = "project_items")
data class ProjectItemEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val status: String, // 进行中 | 计划中 | 已完成
    val progressPercent: Int,
    val deadlineDate: String,
    val milestonesEncoded: String, // "done::label||todo::label"
    val updatedAtMs: Long
)

@Entity(
    tableName = "storage_items",
    indices = [Index(value = ["category"]), Index(value = ["updatedAtMs"])]
)
data class StorageItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String, // 数码电子 | 居家家电 | 穿戴配饰 | 运动装备 | 收藏/其他
    val location: String, // e.g., 书房储物柜 / 卧室衣柜 / 随身背包
    val purchasePriceCents: Long,
    val estimatedValueCents: Long,
    val purchaseDate: String,
    val status: String, // 在用 | 闲置 | 收藏 | 质保中
    val note: String,
    val updatedAtMs: Long
)

@Entity(tableName = "channel_integrations")
data class ChannelIntegrationEntity(
    @PrimaryKey val id: String, // "feishu" | "wechat_claw"
    val displayName: String,
    val endpointUrl: String,
    val secretRef: String,
    val enabled: Boolean,
    val connected: Boolean,
    val lastStatusNote: String,
    val lastSyncedAtMs: Long
)

@Entity(
    tableName = "daily_statuses",
    indices = [Index(value = ["monthKey"])]
)
data class DailyStatusEntity(
    @PrimaryKey val localDate: String, // "yyyy-MM-dd"
    val monthKey: String,              // "yyyy-MM"
    val completedCount: Int,
    val totalCount: Int,
    val statusCode: String,            // COMPLETED | PARTIAL | UNFINISHED | REST
    val waterMl: Int = 0,
    val dietKcal: Int = 0,
    val sleepScore: Int = 0,
    val note: String = "",
    val updatedAtMs: Long
)

@Entity(
    tableName = "saved_recipes",
    indices = [Index(value = ["savedAtMs"])]
)
data class SavedRecipeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val authorName: String,
    val authorLocation: String,
    val description: String,
    val coverUrl: String,
    val sourceUrl: String,
    val ingredientsJson: String,
    val stepsJson: String,
    val estimatedKcal: Int,
    val savedAtMs: Long
)


