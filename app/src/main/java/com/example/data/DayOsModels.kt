package com.example.data

import com.example.core.hardware.LiveActivityStatus
import com.example.core.hardware.LiveSleepMonitorState
import com.example.core.hardware.LiveWorkoutTelemetry

enum class TaskPriority(val label: String) {
    HIGH("高优先级"),
    MEDIUM("中优先级"),
    LOW("低优先级")
}

enum class PlanDayStatus(val label: String) {
    COMPLETED("完成"),
    ADJUSTED("已调整"),
    ACTIVE("执行中"),
    UPCOMING("待执行"),
    ABSENT("缺勤")
}

enum class CalendarDayMark(val label: String) {
    COMPLETED("完成"),
    PARTIAL("部分"),
    REST("休息"),
    ABSENT("缺勤"),
    PLANNED("计划")
}

enum class ModelRole(val title: String, val subtitle: String) {
    CHAT("对话模型", "负责日常推理、计划制定与后台复杂工具调用"),
    VISION("视觉模型", "负责饮食拍照识别、屏幕内容理解与票据解析"),
    EMBEDDING("Embedding 向量模型", "负责本地长期记忆索引与语义检索"),
    REALTIME("MOSS-Live 实时语音模型", "负责全双工语音对话、自然打断、视觉感知与前台任务调度")
}

enum class ModelProviderType(val label: String) {
    LOCAL("本地模型接口"),
    THIRD_PARTY("第三方模型接口")
}

data class UserProfile(
    val name: String = "林知远",
    val gender: String = "男",
    val heightCm: Float = 176f,
    val currentWeightKg: Float = 74.6f,
    val startWeightKg: Float = 78.2f,
    val targetWeightKg: Float = 68.0f,
    val streakDays: Int = 18,
    val currentWeek: Int = 3,
    val wakeTime: String = "06:45",
    val sleepTime: String = "23:10",
    val primaryGoal: String = "体态重塑与高效生活"
) {
    val bmi: Float
        get() {
            val hMeters = (heightCm / 100f).coerceAtLeast(0.5f)
            return currentWeightKg / (hMeters * hMeters)
        }

    val weightLostKg: Float
        get() = (startWeightKg - currentWeightKg).coerceAtLeast(0f)

    val goalProgress: Float
        get() {
            val total = (startWeightKg - targetWeightKg).coerceAtLeast(0.1f)
            return ((startWeightKg - currentWeightKg) / total).coerceIn(0f, 1f)
        }
}

data class BodyMeasurement(
    val key: String,
    val label: String,
    val valueCm: Float,
    val delta30dCm: Float
)

data class DietExerciseLog(
    val id: String,
    val title: String,
    val type: String, // "饮食" or "运动"
    val time: String,
    val kcal: Int,
    val note: String,
    val photoPath: String = ""
)

data class SleepAudioEventRecord(
    val id: String,
    val eventType: String, // SNORE | SLEEP_TALK | NOISE
    val timeLabel: String,
    val durationSec: Int,
    val peakDb: Int,
    val clipPath: String = ""
) {
    val typeLabel: String
        get() = when (eventType) {
            "SNORE" -> "打鼾"
            "SLEEP_TALK" -> "梦话"
            else -> "翻身/环境音"
        }
}

data class SleepOverview(
    val score: Int = 86,
    val rating: String = "良好",
    val avgDuration: String = "7h 20m",
    val bedTime: String = "23:05",
    val wakeTime: String = "06:25",
    val deepSleepPercent: Int = 27,
    val deepMinutes: Int = 118,
    val lightMinutes: Int = 212,
    val remMinutes: Int = 86,
    val awakeMinutes: Int = 16,
    val snoreCount: Int = 0,
    val sleepTalkCount: Int = 0,
    val weeklyHours: List<Float> = listOf(6.5f, 7.1f, 7.8f, 6.9f, 7.4f, 7.6f, 7.2f),
    val weeklyLabels: List<String> = listOf("一", "二", "三", "四", "五", "六", "日"),
    val impactSummary: String = "正向 (+12%)",
    val recoveryStatus: String = "良好",
    val recommendedBedTime: String = "22:30 - 23:00",
    val aiAdvice: String = "可点击上方「开始睡眠监测」在夜间后台静默记录真实打鼾、梦话与深浅睡眠周期，或手动记录作息。"
)

data class BodyState(
    val bodyFatPercent: Float = 21.4f,
    val bmrKcal: Int = 1840,
    val bodyScore: Int = 86,
    val targetCalorieKcal: Int = 1850,
    val consumedCalorieKcal: Int = 1420,
    val burnedCalorieKcal: Int = 460,
    val waterMl: Int = 1800,
    val waterGoalMl: Int = 2200,
    val weightTrendLabels: List<String> = listOf("12/22", "12/23", "12/24", "12/25", "12/26", "12/27", "今日"),
    val weightTrendValues: List<Float> = listOf(75.5f, 75.3f, 75.1f, 75.0f, 74.9f, 74.7f, 74.6f),
    val measurements: List<BodyMeasurement> = emptyList(),
    val logs: List<DietExerciseLog> = emptyList(),
    val sleep: SleepOverview = SleepOverview()
)

data class DailyPlanItem(
    val id: String,
    val dayOfWeek: String,
    val dateLabel: String,
    val title: String,
    val status: PlanDayStatus,
    val detail: String
)

data class LongTermMilestone(
    val id: String,
    val horizon: String,
    val title: String,
    val targetDate: String,
    val progress: Float,
    val versionTag: String,
    val summary: String
)

data class MaintenanceRecord(
    val id: String,
    val dateLabel: String,
    val type: String, // "局部调整" | "缺席记录" | "周期复盘"
    val reason: String,
    val versionTag: String,
    val impactNote: String,
    val appliedChanges: String
)

data class AiPlanAssessment(
    val targetDateLabel: String,
    val reasonCategory: String,
    val explanation: String,
    val verdict: String,
    val goalImpact: String,
    val stabilityBefore: Int,
    val stabilityAfter: Int,
    val etaBeforeDays: Int,
    val etaAfterDays: Int,
    val recommendations: List<String>,
    val beforeSummary: String,
    val afterSummary: String
)

data class PlanState(
    val weekTitle: String = "第 3 周 (12/23 - 12/29)",
    val currentVersion: String = "v1.2",
    val completionPercent: Int = 74,
    val dietCompliance: String = "5/7 天",
    val workoutCompliance: String = "4/6 天",
    val sleepCompliance: String = "6/7 天",
    val stabilityPercent: Int = 92,
    val isPlanLocked: Boolean = true,
    val weeklyAdjustmentsUsed: Int = 1,
    val weeklyAdjustmentsLimit: Int = 2,
    val weeklyDays: List<DailyPlanItem> = emptyList(),
    val monthTitle: String = "2026 年 12 月",
    val monthTargetLabel: String = "稳步减重 -3.6 kg (78.2 → 74.6 kg)",
    val monthProgressPercent: Int = 68,
    val monthMarks: Map<Int, CalendarDayMark> = emptyMap(),
    val longTermMilestones: List<LongTermMilestone> = emptyList(),
    val maintenanceRecords: List<MaintenanceRecord> = emptyList(),
    val pendingAssessment: AiPlanAssessment? = null
)

data class TaskItem(
    val id: String,
    val title: String,
    val timeLabel: String,
    val category: String,
    val priority: TaskPriority,
    val repeatRule: String,
    val reminderEnabled: Boolean,
    val completed: Boolean,
    val scheduledDate: String = ""
)

data class DailyTaskStatusRecord(
    val localDate: String,      // "yyyy-MM-dd"
    val monthKey: String,       // "yyyy-MM"
    val completedCount: Int,
    val totalCount: Int,
    val statusCode: String,     // COMPLETED | PARTIAL | UNFINISHED | REST
    val waterMl: Int = 0,
    val dietKcal: Int = 0,
    val sleepScore: Int = 0,
    val note: String = ""
)

data class RecipeCategory(
    val id: String,
    val name: String
)

data class RecipeCategoryGroup(
    val id: String,
    val name: String,
    val categories: List<RecipeCategory>
)

data class RecipeSearchCard(
    val id: String,
    val name: String,
    val description: String,
    val author: String,
    val coverUrl: String,
    val ingredientCount: Int
)

data class RecipeIngredient(
    val name: String,
    val amount: String,
    val category: String = ""
)

data class RecipeStep(
    val index: Int,
    val text: String,
    val imageUrl: String = "",
    val photo800Url: String = ""
)

data class RecipeDetail(
    val id: String,
    val name: String,
    val description: String,
    val url: String,
    val authorName: String,
    val authorLocation: String,
    val coverUrl: String,
    val ingredients: List<RecipeIngredient>,
    val steps: List<RecipeStep>,
    val estimatedKcal: Int = 420,
    val isSaved: Boolean = false
)

data class MealVisionRecognition(
    val dishName: String,
    val estimatedKcal: Int,
    val nutritionNote: String
)

data class HabitItem(
    val id: String,
    val title: String,
    val targetLabel: String,
    val streakDays: Int,
    val completedToday: Boolean
)

data class AssetAccount(
    val id: String,
    val name: String,
    val channel: String, // 银行卡 / 现金 / 微信 / 支付宝
    val balance: Double,
    val note: String
)

data class AssetTransaction(
    val id: String,
    val title: String,
    val category: String,
    val accountName: String,
    val amount: Double, // positive = income, negative = expense
    val dateLabel: String
)

data class LiabilityItem(
    val id: String,
    val title: String,
    val totalAmount: Double,
    val remainingAmount: Double,
    val nextDueDate: String,
    val monthlyPayment: Double,
    val totalPeriods: Int = 12,
    val paidPeriods: Int = 0,
    val principalAmount: Double = totalAmount,
    val annualRatePercent: Double = 0.0,
    val penaltyRatePercent: Double = 3.0, // Unified 3% early-payoff penalty
    val repaymentMethod: String = "等额本息",
    val bankBillNote: String = ""
)

data class StorageItem(
    val id: String,
    val name: String,
    val category: String,
    val location: String,
    val purchasePrice: Double,
    val estimatedValue: Double,
    val purchaseDate: String,
    val status: String,
    val note: String
)

data class ChannelIntegrationConfig(
    val id: String, // "feishu" | "wechat_claw"
    val displayName: String,
    val endpointUrl: String,
    val maskedToken: String,
    val enabled: Boolean,
    val connected: Boolean,
    val lastStatusNote: String,
    val lastSyncedLabel: String
)

data class AssetState(
    val accounts: List<AssetAccount> = emptyList(),
    val transactions: List<AssetTransaction> = emptyList(),
    val liabilities: List<LiabilityItem> = emptyList(),
    val storageItems: List<StorageItem> = emptyList(),
    val monthlyBudget: Double = 6500.0,
    val netWorthLabels: List<String> = listOf("7月", "8月", "9月", "10月", "11月", "12月"),
    val netWorthSeries: List<Float> = listOf(14.2f, 14.9f, 15.6f, 16.3f, 17.1f, 18.4f) // 单位：万元
) {
    val totalAssets: Double get() = accounts.sumOf { it.balance }
    val totalStorageValue: Double get() = storageItems.sumOf { it.estimatedValue }
    val totalStorageCost: Double get() = storageItems.sumOf { it.purchasePrice }
    val totalLiabilities: Double get() = liabilities.sumOf { it.remainingAmount }
    val netWorth: Double get() = totalAssets - totalLiabilities
    val comprehensiveNetWorth: Double get() = totalAssets + totalStorageValue - totalLiabilities
    val monthlyIncome: Double get() = transactions.filter { it.amount > 0 }.sumOf { it.amount }
    val monthlyExpense: Double get() = transactions.filter { it.amount < 0 }.sumOf { -it.amount }
}

data class AiToolStep(
    val moduleName: String,
    val actionDesc: String,
    val status: String = "已完成"
)

data class AiActionCard(
    val id: String,
    val title: String,
    val subtitle: String,
    val actionType: String, // "ADD_TASK", "LOG_WEIGHT", "OPEN_MAINTENANCE", "ADD_EXPENSE"
    val executed: Boolean = false
)

data class AiAttachment(
    val type: String, // IMAGE | FILE | SCREEN
    val label: String,
    val path: String
)

data class AiChatSession(
    val id: String,
    val title: String,
    val previewText: String,
    val updatedLabel: String,
    val pinned: Boolean = false
)

data class PendingSensitiveAction(
    val id: String,
    val toolId: String,
    val title: String,
    val detail: String,
    val params: Map<String, String> = emptyMap(),
    val sessionId: String = "session_cabin_main"
)

data class BackgroundAgentJob(
    val id: String,
    val title: String,
    val status: String, // RUNNING | WAITING_CONFIRMATION | PAUSED | COMPLETED | FAILED
    val latestStep: String,
    val resultSummary: String = "",
    val createdLabel: String = "刚刚"
)

data class RealtimeTranscriptItem(
    val id: String,
    val speaker: String, // "我" | "MOSS-Live" | "后台 Agent"
    val text: String,
    val timeLabel: String
)

data class RealtimeVoiceUiState(
    val isSessionActive: Boolean = false,
    val connectionState: String = "未连接", // 未连接 | 连接中 | MOSS-Live 全双工在线 | 本地语音通道
    val isStandbyMode: Boolean = false,
    val isMuted: Boolean = false,
    val isAiSpeaking: Boolean = false,
    val isUserSpeaking: Boolean = false,
    val bargeInEnabled: Boolean = true,
    val screenShareActive: Boolean = false,
    val cameraPerceptionActive: Boolean = false,
    val micLevelRms: Float = 0f,
    val statusBanner: String = "点击下方通话按钮即可开启全双工语音交流",
    val partialAssistantText: String = "",
    val transcripts: List<RealtimeTranscriptItem> = emptyList()
)

data class AiMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timeLabel: String,
    val toolSteps: List<AiToolStep> = emptyList(),
    val actionCard: AiActionCard? = null,
    val attachment: AiAttachment? = null,
    val sessionId: String = "session_default"
)

data class ModelEndpointConfig(
    val role: ModelRole,
    val providerType: ModelProviderType,
    val baseUrl: String,
    val apiKey: String,
    val modelName: String,
    val connected: Boolean = true,
    val latencyMs: Int = 128,
    val lastTestedNote: String = "本地接口响应正常"
)

data class MemoryEntry(
    val id: String,
    val category: String,
    val content: String,
    val updatedAt: String,
    val pinned: Boolean
)

data class ModulePermission(
    val moduleId: String,
    val moduleName: String,
    val canRead: Boolean,
    val canWrite: Boolean
)

data class LocalBackupSnapshot(
    val id: String,
    val title: String,
    val createdAt: String,
    val sizeLabel: String,
    val encrypted: Boolean = true
)

data class AppModuleItem(
    val id: String,
    val name: String,
    val description: String,
    val category: String, // "核心模块" | "扩展插件"
    val route: String,
    val enabled: Boolean,
    val pinnedToHome: Boolean
)

data class NotificationItem(
    val id: String,
    val title: String,
    val body: String,
    val timeLabel: String,
    val read: Boolean = false
)

data class LocalAiSettings(
    val models: List<ModelEndpointConfig> = emptyList(),
    val vectorChunkCount: Int = 1482,
    val vectorDimension: Int = 1024,
    val vectorStorageMb: Float = 18.6f,
    val contextTokenBudget: Int = 8192,
    val injectBodyContext: Boolean = true,
    val injectPlanContext: Boolean = true,
    val injectAssetContext: Boolean = false,
    val showTransferDisclosure: Boolean = true,
    val memories: List<MemoryEntry> = emptyList(),
    val permissions: List<ModulePermission> = emptyList(),
    val backups: List<LocalBackupSnapshot> = emptyList(),
    val channels: List<ChannelIntegrationConfig> = emptyList(),
    val harnessToolCount: Int = 0
)

data class WorkoutSessionRecord(
    val id: String,
    val activityType: String,
    val motionStateLabel: String,
    val dateLabel: String,
    val durationSeconds: Long,
    val distanceMeters: Double,
    val steps: Int,
    val caloriesKcal: Int,
    val avgPaceText: String,
    val encodedRoute: String,
    val note: String
) {
    val distanceKm: Double get() = distanceMeters / 1000.0
    val durationFormatted: String
        get() {
            val mins = durationSeconds / 60
            val secs = durationSeconds % 60
            return String.format("%02d:%02d", mins, secs)
        }
}

data class HealthReminderSettings(
    val waterGoalMl: Int = 2200,
    val waterReminderEnabled: Boolean = true,
    val waterIntervalMinutes: Int = 90,
    val sedentaryReminderEnabled: Boolean = true,
    val sedentaryThresholdMinutes: Int = 60,
    val lastStandUpEpochMs: Long = 0L
) {
    fun minutesSinceLastStandUp(nowMs: Long = System.currentTimeMillis()): Int {
        if (lastStandUpEpochMs <= 0L) return 32
        val diff = ((nowMs - lastStandUpEpochMs) / 60_000L).toInt()
        return diff.coerceIn(0, 720)
    }
}

data class StudyItem(
    val id: String,
    val title: String,
    val subject: String,
    val completedMinutes: Int,
    val targetMinutes: Int,
    val pomodoroCount: Int,
    val reviewNote: String
) {
    val progress: Float get() = (completedMinutes.toFloat() / targetMinutes.coerceAtLeast(1)).coerceIn(0f, 1f)
}

data class DiaryEntry(
    val id: String,
    val localDate: String,
    val timeLabel: String,
    val title: String,
    val content: String,
    val mood: String,
    val tags: String
)

data class KnowledgeNote(
    val id: String,
    val title: String,
    val category: String,
    val content: String,
    val tags: String,
    val pinned: Boolean,
    val updatedLabel: String
)

data class ProjectMilestone(
    val label: String,
    val done: Boolean
)

data class ProjectItem(
    val id: String,
    val title: String,
    val description: String,
    val status: String,
    val progressPercent: Int,
    val deadlineDate: String,
    val milestones: List<ProjectMilestone>
)

data class ExtensionModulesState(
    val studyItems: List<StudyItem> = emptyList(),
    val diaryEntries: List<DiaryEntry> = emptyList(),
    val knowledgeNotes: List<KnowledgeNote> = emptyList(),
    val projectItems: List<ProjectItem> = emptyList()
)

object HomeModuleKeys {
    const val BODY = "home_body"
    const val TASKS_WATER = "home_tasks_water"
    const val WORKOUT_SEDENTARY = "home_workout_sedentary"
    const val PLAN_ASSETS = "home_plan_assets"
    const val EXTENSIONS = "home_extensions"
    const val AI_ADVICE = "home_ai_advice"

    val allModules = listOf(
        BODY to "身体与睡眠概览",
        TASKS_WATER to "今日任务与饮水打卡",
        WORKOUT_SEDENTARY to "GPS 运动与久坐提醒",
        PLAN_ASSETS to "计划进度与资产概览",
        EXTENSIONS to "扩展模块快捷看板（学习/日记/知识/项目）",
        AI_ADVICE to "AI 今日主动建议"
    )
}

data class DayOsUiState(
    val onboardingCompleted: Boolean = false,
    val onboardingStep: Int = 0,
    val profile: UserProfile = UserProfile(),
    val body: BodyState = BodyState(),
    val plan: PlanState = PlanState(),
    val tasks: List<TaskItem> = emptyList(),
    val habits: List<HabitItem> = emptyList(),
    val assets: AssetState = AssetState(),
    val aiMessages: List<AiMessage> = emptyList(),
    val cabinSessions: List<AiChatSession> = emptyList(),
    val activeCabinSessionId: String = "session_cabin_main",
    val cabinMessages: List<AiMessage> = emptyList(),
    val streamingReplyText: String = "",
    val isStreamingReply: Boolean = false,
    val pendingSensitiveAction: PendingSensitiveAction? = null,
    val backgroundJobs: List<BackgroundAgentJob> = emptyList(),
    val realtimeVoice: RealtimeVoiceUiState = RealtimeVoiceUiState(),
    val aiSettings: LocalAiSettings = LocalAiSettings(),
    val appModules: List<AppModuleItem> = emptyList(),
    val notifications: List<NotificationItem> = emptyList(),
    val workoutSessions: List<WorkoutSessionRecord> = emptyList(),
    val liveWorkout: LiveWorkoutTelemetry = LiveWorkoutTelemetry(),
    val healthReminders: HealthReminderSettings = HealthReminderSettings(),
    val liveActivity: LiveActivityStatus = LiveActivityStatus(),
    val liveSleepMonitor: LiveSleepMonitorState = LiveSleepMonitorState(),
    val sleepAudioEvents: List<SleepAudioEventRecord> = emptyList(),
    val homeHiddenModules: Set<String> = emptySet(),
    val extensions: ExtensionModulesState = ExtensionModulesState(),
    val dailyStatuses: List<DailyTaskStatusRecord> = emptyList(),
    val savedRecipes: List<RecipeDetail> = emptyList(),
    val toastMessage: String? = null
)
