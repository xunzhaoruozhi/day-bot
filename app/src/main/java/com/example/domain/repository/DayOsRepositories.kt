package com.example.domain.repository

import com.example.core.common.MoneyCents
import com.example.core.result.AppResult
import com.example.data.AiMessage
import com.example.data.AiPlanAssessment
import com.example.data.AppModuleItem
import com.example.data.AssetState
import com.example.data.BodyState
import com.example.data.HabitItem
import com.example.data.LocalAiSettings
import com.example.data.LocalBackupSnapshot
import com.example.data.ModelProviderType
import com.example.data.ModelRole
import com.example.data.NotificationItem
import com.example.data.PlanState
import com.example.data.TaskItem
import com.example.core.hardware.LiveWorkoutTelemetry
import com.example.core.hardware.SleepSessionSummary
import com.example.data.ChannelIntegrationConfig
import com.example.data.DailyTaskStatusRecord
import com.example.data.ExtensionModulesState
import com.example.data.LiabilityItem
import com.example.data.RecipeDetail
import com.example.data.SleepAudioEventRecord
import com.example.data.StorageItem
import com.example.data.TaskPriority
import com.example.data.UserProfile
import com.example.data.WorkoutSessionRecord
import kotlinx.coroutines.flow.Flow

interface ProfileRepository {
    fun observeProfile(): Flow<UserProfile>
    fun observeAppModules(): Flow<List<AppModuleItem>>
    fun observeNotifications(): Flow<List<NotificationItem>>
    suspend fun getProfileOnce(): UserProfile
    suspend fun updateProfile(
        name: String? = null,
        gender: String? = null,
        heightCm: Float? = null,
        currentWeightKg: Float? = null,
        targetWeightKg: Float? = null,
        wakeTime: String? = null,
        sleepTime: String? = null,
        primaryGoal: String? = null
    ): AppResult<Unit>

    suspend fun toggleAppModuleEnabled(moduleId: String): AppResult<Unit>
    suspend fun toggleAppModulePinned(moduleId: String): AppResult<Unit>
    suspend fun markAllNotificationsRead(): AppResult<Unit>
}

interface BodyRepository {
    fun observeBodyState(): Flow<BodyState>
    suspend fun getBodyStateOnce(): BodyState
    suspend fun recordWeight(weightKg: Float): AppResult<Unit>
    suspend fun updateMeasurement(partKey: String, valueCm: Float): AppResult<Unit>
    suspend fun addDietOrExerciseLog(
        title: String,
        type: String,
        kcal: Int,
        note: String,
        photoPath: String = ""
    ): AppResult<Unit>
    suspend fun deleteDietOrExerciseLog(logId: String, type: String): AppResult<Unit>
    suspend fun addWaterIntake(amountMl: Int): AppResult<Int>
    fun observeWorkoutSessions(): Flow<List<WorkoutSessionRecord>>
    suspend fun saveWorkoutSession(telemetry: LiveWorkoutTelemetry): AppResult<String>
    fun observeSleepAudioEvents(): Flow<List<SleepAudioEventRecord>>
    suspend fun saveSleepMonitorSession(summary: SleepSessionSummary): AppResult<Unit>
    suspend fun logManualSleep(bedTime: String, wakeTime: String, note: String): AppResult<Unit>
    fun observeSavedRecipes(): Flow<List<RecipeDetail>>
    suspend fun toggleSaveRecipe(recipe: RecipeDetail): AppResult<Boolean>
    suspend fun deleteSavedRecipe(recipeId: String): AppResult<Unit>
}

interface PlanRepository {
    fun observePlanState(): Flow<PlanState>
    suspend fun getPlanStateOnce(): PlanState
    suspend fun togglePlanLock(locked: Boolean): AppResult<Unit>
    suspend fun syncCompletionPercent(percent: Int): AppResult<Unit>
    suspend fun applyPlanAssessment(assessment: AiPlanAssessment): AppResult<String>
}

interface TaskRepository {
    fun observeTasks(): Flow<List<TaskItem>>
    fun observeHabits(): Flow<List<HabitItem>>
    fun observeDailyStatuses(): Flow<List<DailyTaskStatusRecord>>
    suspend fun getTasksOnce(): List<TaskItem>
    suspend fun toggleTask(taskId: String): AppResult<Int>
    suspend fun addTask(
        title: String,
        category: String,
        timeLabel: String,
        priority: TaskPriority,
        repeatRule: String
    ): AppResult<String>

    suspend fun addTaskForDate(
        scheduledDate: String,
        title: String,
        category: String,
        timeLabel: String,
        priority: TaskPriority,
        repeatRule: String
    ): AppResult<String>

    suspend fun carryOverUnfinishedTasks(fromDate: String, toDate: String): AppResult<Int>
    suspend fun updateDailyStatus(
        localDate: String,
        statusCode: String? = null,
        note: String? = null
    ): AppResult<Unit>

    suspend fun updateTask(taskId: String, title: String? = null, timeLabel: String? = null, completed: Boolean? = null): AppResult<Unit>
    suspend fun deleteTask(taskId: String): AppResult<Unit>
    suspend fun toggleHabit(habitId: String): AppResult<Unit>
    suspend fun addHabit(title: String, targetLabel: String): AppResult<String>
    suspend fun deleteHabit(habitId: String): AppResult<Unit>
}

interface AssetRepository {
    fun observeAssetState(): Flow<AssetState>
    suspend fun getAssetStateOnce(): AssetState
    suspend fun recordTransaction(
        title: String,
        category: String,
        accountId: String,
        amount: MoneyCents,
        isIncome: Boolean
    ): AppResult<String>
    suspend fun deleteTransaction(transactionId: String): AppResult<Unit>
    suspend fun addAccount(name: String, channel: String, initialBalanceYuan: Double, note: String): AppResult<String>
    suspend fun updateAccountBalance(accountId: String, newBalanceYuan: Double): AppResult<Unit>
    suspend fun deleteAccount(accountId: String): AppResult<Unit>

    suspend fun upsertLiability(item: LiabilityItem): AppResult<String>
    suspend fun deleteLiability(liabilityId: String): AppResult<Unit>

    suspend fun upsertStorageItem(item: StorageItem): AppResult<String>
    suspend fun deleteStorageItem(itemId: String): AppResult<Unit>
}

interface AiSettingsRepository {
    fun observeAiSettings(): Flow<LocalAiSettings>
    fun observeChatMessages(): Flow<List<AiMessage>>
    suspend fun getAiSettingsOnce(): LocalAiSettings
    suspend fun updateModelConfig(
        role: ModelRole,
        providerType: ModelProviderType,
        baseUrl: String,
        apiKey: String,
        modelName: String
    ): AppResult<Unit>

    suspend fun updateModelTestResult(
        role: ModelRole,
        connected: Boolean,
        latencyMs: Int,
        note: String
    ): AppResult<Unit>

    suspend fun rebuildVectorIndex(): AppResult<Int>
    suspend fun toggleMemoryPin(memoryId: String): AppResult<Unit>
    suspend fun deleteMemory(memoryId: String): AppResult<Unit>
    suspend fun addMemory(category: String, content: String, sourceModule: String = "manual"): AppResult<String>
    suspend fun updateContextSettings(
        tokenBudget: Int? = null,
        injectBody: Boolean? = null,
        injectPlan: Boolean? = null,
        injectAsset: Boolean? = null,
        showTransferDisclosure: Boolean? = null
    ): AppResult<Unit>

    suspend fun updateModulePermission(
        moduleId: String,
        canRead: Boolean? = null,
        canWrite: Boolean? = null
    ): AppResult<Unit>

    suspend fun checkPermission(moduleId: String, requireWrite: Boolean): Boolean
    suspend fun saveChatMessage(message: AiMessage, sessionId: String = "session_default"): AppResult<Unit>
    suspend fun clearChatHistory(sessionId: String = "session_default"): AppResult<Unit>
    suspend fun markChatActionExecuted(messageId: String): AppResult<Unit>
    suspend fun createLocalBackup(): AppResult<LocalBackupSnapshot>

    // AI Cabin multi-session management
    fun observeChatSessions(): Flow<List<com.example.data.AiChatSession>>
    fun observeChatMessagesForSession(sessionId: String): Flow<List<AiMessage>>
    suspend fun getChatMessagesOnce(sessionId: String): List<AiMessage>
    suspend fun createChatSession(title: String = "新对话"): AppResult<String>
    suspend fun renameChatSession(sessionId: String, newTitle: String): AppResult<Unit>
    suspend fun deleteChatSession(sessionId: String): AppResult<Unit>

    suspend fun getChannelIntegrationsOnce(): List<ChannelIntegrationConfig>
    suspend fun saveChannelIntegration(
        channelId: String,
        endpointUrl: String,
        tokenOrSecret: String,
        enabled: Boolean
    ): AppResult<Unit>
    suspend fun updateChannelProbeResult(
        channelId: String,
        connected: Boolean,
        statusNote: String
    ): AppResult<Unit>
}

interface ExtensionRepository {
    fun observeExtensions(): Flow<ExtensionModulesState>
    suspend fun addStudyItem(title: String, subject: String, targetMinutes: Int, reviewNote: String): AppResult<String>
    suspend fun logStudyPomodoro(studyId: String, minutes: Int): AppResult<Unit>
    suspend fun deleteStudyItem(studyId: String): AppResult<Unit>

    suspend fun addDiaryEntry(title: String, content: String, mood: String, tags: String): AppResult<String>
    suspend fun deleteDiaryEntry(entryId: String): AppResult<Unit>

    suspend fun addKnowledgeNote(title: String, category: String, content: String, tags: String): AppResult<String>
    suspend fun toggleKnowledgePin(noteId: String): AppResult<Unit>
    suspend fun deleteKnowledgeNote(noteId: String): AppResult<Unit>

    suspend fun addProjectItem(title: String, description: String, deadlineDate: String, milestones: List<String>): AppResult<String>
    suspend fun toggleProjectMilestone(projectId: String, milestoneIndex: Int): AppResult<Unit>
    suspend fun deleteProjectItem(projectId: String): AppResult<Unit>
}
