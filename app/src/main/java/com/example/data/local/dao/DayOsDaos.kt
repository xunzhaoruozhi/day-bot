package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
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
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileAndModuleDao {
    @Query("SELECT * FROM user_profiles WHERE id = :id LIMIT 1")
    fun observeProfile(id: String = UserProfileEntity.DEFAULT_PROFILE_ID): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfileOnce(id: String = UserProfileEntity.DEFAULT_PROFILE_ID): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query("SELECT * FROM app_modules ORDER BY sortOrder ASC")
    fun observeAppModules(): Flow<List<AppModuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppModules(modules: List<AppModuleEntity>)

    @Query("UPDATE app_modules SET enabled = NOT enabled WHERE id = :moduleId")
    suspend fun toggleModuleEnabled(moduleId: String)

    @Query("UPDATE app_modules SET pinnedToHome = NOT pinnedToHome WHERE id = :moduleId")
    suspend fun toggleModulePinned(moduleId: String)

    @Query("SELECT * FROM notifications ORDER BY createdAtMs DESC")
    fun observeNotifications(): Flow<List<NotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotifications(items: List<NotificationEntity>)

    @Query("UPDATE notifications SET read = 1 WHERE read = 0")
    suspend fun markAllNotificationsRead()
}

@Dao
interface BodyAndSleepDao {
    @Query("SELECT * FROM body_metrics ORDER BY localDate ASC")
    fun observeBodyMetrics(): Flow<List<BodyMetricEntity>>

    @Query("SELECT * FROM body_metrics ORDER BY localDate DESC LIMIT 1")
    suspend fun getLatestBodyMetric(): BodyMetricEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBodyMetrics(metrics: List<BodyMetricEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBodyMetric(metric: BodyMetricEntity)

    @Query("SELECT * FROM body_measurements ORDER BY sortOrder ASC")
    fun observeMeasurements(): Flow<List<BodyMeasurementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeasurements(items: List<BodyMeasurementEntity>)

    @Query("UPDATE body_measurements SET valueMm = :valueMm, recordedAtMs = :recordedAtMs WHERE partKey = :partKey")
    suspend fun updateMeasurementValue(partKey: String, valueMm: Int, recordedAtMs: Long)

    @Query("SELECT * FROM sleep_records ORDER BY localDate ASC")
    fun observeSleepRecords(): Flow<List<SleepRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSleepRecords(records: List<SleepRecordEntity>)

    @Query("SELECT * FROM diet_logs ORDER BY loggedAtMs DESC")
    fun observeDietLogs(): Flow<List<DietLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDietLogs(logs: List<DietLogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDietLog(log: DietLogEntity)

    @Query("DELETE FROM diet_logs WHERE id = :id")
    suspend fun deleteDietLogById(id: String)

    @Query("SELECT * FROM exercise_logs ORDER BY loggedAtMs DESC")
    fun observeExerciseLogs(): Flow<List<ExerciseLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExerciseLogs(logs: List<ExerciseLogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExerciseLog(log: ExerciseLogEntity)

    @Query("DELETE FROM exercise_logs WHERE id = :id")
    suspend fun deleteExerciseLogById(id: String)

    @Query("SELECT * FROM hydration_logs WHERE localDate = :localDate LIMIT 1")
    fun observeHydrationByDate(localDate: String): Flow<HydrationLogEntity?>

    @Query("SELECT * FROM hydration_logs WHERE localDate = :localDate LIMIT 1")
    suspend fun getHydrationByDate(localDate: String): HydrationLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHydration(log: HydrationLogEntity)

    @Query("SELECT * FROM workout_sessions ORDER BY startedAtMs DESC")
    fun observeWorkoutSessions(): Flow<List<WorkoutSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkoutSession(session: WorkoutSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSleepRecord(record: SleepRecordEntity)

    @Query("SELECT * FROM sleep_audio_events ORDER BY timestampMs DESC LIMIT 60")
    fun observeSleepAudioEvents(): Flow<List<SleepAudioEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSleepAudioEvents(events: List<SleepAudioEventEntity>)

    @Query("SELECT * FROM saved_recipes ORDER BY savedAtMs DESC")
    fun observeSavedRecipes(): Flow<List<SavedRecipeEntity>>

    @Query("SELECT * FROM saved_recipes WHERE id = :recipeId LIMIT 1")
    suspend fun getSavedRecipeOnce(recipeId: String): SavedRecipeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedRecipe(recipe: SavedRecipeEntity)

    @Query("DELETE FROM saved_recipes WHERE id = :recipeId")
    suspend fun deleteSavedRecipeById(recipeId: String)
}

@Dao
interface PlanDao {
    @Query("SELECT * FROM plans WHERE id = :id LIMIT 1")
    fun observeActivePlan(id: String = PlanEntity.ACTIVE_WEEKLY_ID): Flow<PlanEntity?>

    @Query("SELECT * FROM plans WHERE id = :id LIMIT 1")
    suspend fun getActivePlanOnce(id: String = PlanEntity.ACTIVE_WEEKLY_ID): PlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlan(plan: PlanEntity)

    @Update
    suspend fun updatePlan(plan: PlanEntity)

    @Query("UPDATE plans SET isLocked = :locked, updatedAtMs = :updatedAtMs WHERE id = :planId")
    suspend fun setPlanLocked(planId: String, locked: Boolean, updatedAtMs: Long)

    @Query("UPDATE plans SET completionPercent = :percent, updatedAtMs = :updatedAtMs WHERE id = :planId")
    suspend fun updateCompletionPercent(planId: String, percent: Int, updatedAtMs: Long)

    @Query("SELECT * FROM plan_days WHERE planId = :planId ORDER BY sortOrder ASC")
    fun observePlanDays(planId: String = PlanEntity.ACTIVE_WEEKLY_ID): Flow<List<PlanDayEntity>>

    @Query("SELECT * FROM plan_days WHERE planId = :planId ORDER BY sortOrder ASC")
    suspend fun getPlanDaysOnce(planId: String = PlanEntity.ACTIVE_WEEKLY_ID): List<PlanDayEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlanDays(days: List<PlanDayEntity>)

    @Query("SELECT * FROM plan_calendar_marks ORDER BY dayOfMonth ASC")
    fun observeCalendarMarks(): Flow<List<PlanCalendarMarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCalendarMarks(marks: List<PlanCalendarMarkEntity>)

    @Query("SELECT * FROM plan_milestones ORDER BY sortOrder ASC")
    fun observeMilestones(): Flow<List<PlanMilestoneEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMilestones(milestones: List<PlanMilestoneEntity>)

    @Query("SELECT * FROM plan_maintenance_records ORDER BY createdAtMs DESC")
    fun observeMaintenanceRecords(): Flow<List<PlanMaintenanceRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMaintenanceRecords(records: List<PlanMaintenanceRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMaintenanceRecord(record: PlanMaintenanceRecordEntity)

    @Transaction
    suspend fun applyPlanAdjustmentAtomic(
        updatedPlan: PlanEntity,
        updatedDays: List<PlanDayEntity>,
        record: PlanMaintenanceRecordEntity
    ) {
        updatePlan(updatedPlan)
        upsertPlanDays(updatedDays)
        insertMaintenanceRecord(record)
    }
}

@Dao
interface TaskAndHabitDao {
    @Query("SELECT * FROM tasks ORDER BY completed ASC, createdAtMs DESC")
    fun observeTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskOnce(taskId: String): TaskEntity?

    @Query("SELECT COUNT(*) FROM tasks")
    suspend fun countTasks(): Int

    @Query("SELECT COUNT(*) FROM tasks WHERE completed = 1")
    suspend fun countCompletedTasks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTasks(tasks: List<TaskEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :taskId")
    suspend fun deleteTaskById(taskId: String)

    @Query("SELECT * FROM habits ORDER BY createdAtMs ASC")
    fun observeHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits WHERE id = :habitId LIMIT 1")
    suspend fun getHabitOnce(habitId: String): HabitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabits(habits: List<HabitEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabit(habit: HabitEntity)

    @Query("DELETE FROM habits WHERE id = :habitId")
    suspend fun deleteHabitById(habitId: String)

    @Query("SELECT * FROM tasks WHERE scheduledDate = :localDate ORDER BY completed ASC, createdAtMs DESC")
    suspend fun getTasksForDateOnce(localDate: String): List<TaskEntity>

    @Query("SELECT * FROM daily_statuses ORDER BY localDate ASC")
    fun observeDailyStatuses(): Flow<List<DailyStatusEntity>>

    @Query("SELECT * FROM daily_statuses WHERE localDate = :localDate LIMIT 1")
    suspend fun getDailyStatusOnce(localDate: String): DailyStatusEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyStatuses(items: List<DailyStatusEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyStatus(item: DailyStatusEntity)
}

@Dao
interface AssetDao {
    @Query("SELECT * FROM asset_accounts ORDER BY sortOrder ASC")
    fun observeAccounts(): Flow<List<AssetAccountEntity>>

    @Query("SELECT * FROM asset_accounts WHERE id = :accountId LIMIT 1")
    suspend fun getAccountOnce(accountId: String): AssetAccountEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM asset_accounts")
    suspend fun maxAccountSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccounts(accounts: List<AssetAccountEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: AssetAccountEntity)

    @Query("DELETE FROM asset_accounts WHERE id = :accountId")
    suspend fun deleteAccountById(accountId: String)

    @Query("UPDATE asset_accounts SET balanceCents = :newBalanceCents, updatedAtMs = :updatedAtMs WHERE id = :accountId")
    suspend fun updateAccountBalance(accountId: String, newBalanceCents: Long, updatedAtMs: Long)

    @Query("SELECT * FROM asset_transactions ORDER BY occurredAtMs DESC")
    fun observeTransactions(): Flow<List<AssetTransactionEntity>>

    @Query("SELECT * FROM asset_transactions WHERE id = :txId LIMIT 1")
    suspend fun getTransactionOnce(txId: String): AssetTransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(transactions: List<AssetTransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: AssetTransactionEntity)

    @Query("DELETE FROM asset_transactions WHERE id = :txId")
    suspend fun deleteTransactionById(txId: String)

    @Query("SELECT * FROM asset_liabilities ORDER BY nextDueDateLabel ASC")
    fun observeLiabilities(): Flow<List<AssetLiabilityEntity>>

    @Query("SELECT * FROM asset_liabilities WHERE id = :liabilityId LIMIT 1")
    suspend fun getLiabilityOnce(liabilityId: String): AssetLiabilityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLiabilities(liabilities: List<AssetLiabilityEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLiability(liability: AssetLiabilityEntity)

    @Query("DELETE FROM asset_liabilities WHERE id = :liabilityId")
    suspend fun deleteLiabilityById(liabilityId: String)

    @Query("SELECT * FROM storage_items ORDER BY updatedAtMs DESC")
    fun observeStorageItems(): Flow<List<StorageItemEntity>>

    @Query("SELECT * FROM storage_items WHERE id = :itemId LIMIT 1")
    suspend fun getStorageItemOnce(itemId: String): StorageItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStorageItems(items: List<StorageItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStorageItem(item: StorageItemEntity)

    @Query("DELETE FROM storage_items WHERE id = :itemId")
    suspend fun deleteStorageItemById(itemId: String)

    @Transaction
    suspend fun recordTransactionAtomic(
        transaction: AssetTransactionEntity,
        newBalanceCents: Long,
        updatedAtMs: Long
    ) {
        insertTransaction(transaction)
        updateAccountBalance(transaction.accountId, newBalanceCents, updatedAtMs)
    }
}

@Dao
interface AiAndBackupDao {
    @Query("SELECT * FROM ai_model_configs")
    fun observeModelConfigs(): Flow<List<AiModelConfigEntity>>

    @Query("SELECT * FROM ai_model_configs WHERE role = :role LIMIT 1")
    suspend fun getModelConfigOnce(role: String): AiModelConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertModelConfigs(configs: List<AiModelConfigEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertModelConfig(config: AiModelConfigEntity)

    @Query("SELECT * FROM ai_memories ORDER BY pinned DESC, updatedAtMs DESC")
    fun observeMemories(): Flow<List<AiMemoryEntity>>

    @Query("SELECT * FROM ai_memories ORDER BY pinned DESC, updatedAtMs DESC")
    suspend fun getMemoriesOnce(): List<AiMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemories(memories: List<AiMemoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(memory: AiMemoryEntity)

    @Query("UPDATE ai_memories SET pinned = NOT pinned, updatedAtMs = :updatedAtMs WHERE id = :memoryId")
    suspend fun toggleMemoryPinned(memoryId: String, updatedAtMs: Long)

    @Query("DELETE FROM ai_memories WHERE id = :memoryId")
    suspend fun deleteMemoryById(memoryId: String)

    @Query("SELECT COUNT(*) FROM ai_vector_chunks")
    fun observeVectorChunkCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVectorChunks(chunks: List<AiVectorChunkEntity>)

    @Query("SELECT * FROM ai_module_permissions ORDER BY sortOrder ASC")
    fun observePermissions(): Flow<List<AiModulePermissionEntity>>

    @Query("SELECT * FROM ai_module_permissions WHERE moduleId = :moduleId LIMIT 1")
    suspend fun getPermissionOnce(moduleId: String): AiModulePermissionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPermissions(permissions: List<AiModulePermissionEntity>)

    @Query("UPDATE ai_module_permissions SET canRead = :canRead, canWrite = :canWrite, updatedAtMs = :updatedAtMs WHERE moduleId = :moduleId")
    suspend fun updatePermission(moduleId: String, canRead: Boolean, canWrite: Boolean, updatedAtMs: Long)

    @Query("SELECT * FROM ai_chat_messages WHERE sessionId = :sessionId ORDER BY createdAtMs ASC")
    fun observeChatMessages(sessionId: String = DEFAULT_SESSION_ID): Flow<List<AiChatMessageEntity>>

    @Query("SELECT * FROM ai_chat_messages WHERE id = :messageId LIMIT 1")
    suspend fun getChatMessageOnce(messageId: String): AiChatMessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChatMessages(messages: List<AiChatMessageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: AiChatMessageEntity)

    @Query("UPDATE ai_chat_messages SET actionExecuted = 1 WHERE id = :messageId")
    suspend fun markChatActionExecuted(messageId: String)

    @Query("SELECT * FROM local_backup_snapshots ORDER BY createdAtMs DESC")
    fun observeBackups(): Flow<List<LocalBackupSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBackups(backups: List<LocalBackupSnapshotEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackup(backup: LocalBackupSnapshotEntity)

    @Query("SELECT * FROM channel_integrations ORDER BY id ASC")
    fun observeChannelIntegrations(): Flow<List<ChannelIntegrationEntity>>

    @Query("SELECT * FROM channel_integrations WHERE id = :channelId LIMIT 1")
    suspend fun getChannelIntegrationOnce(channelId: String): ChannelIntegrationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannelIntegrations(channels: List<ChannelIntegrationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannelIntegration(channel: ChannelIntegrationEntity)

    @Query("DELETE FROM ai_chat_messages WHERE sessionId = :sessionId")
    suspend fun clearChatMessages(sessionId: String = DEFAULT_SESSION_ID)

    @Query("SELECT * FROM ai_chat_sessions ORDER BY pinned DESC, updatedAtMs DESC")
    fun observeChatSessions(): Flow<List<AiChatSessionEntity>>

    @Query("SELECT * FROM ai_chat_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getChatSessionOnce(sessionId: String): AiChatSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChatSession(session: AiChatSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChatSessions(sessions: List<AiChatSessionEntity>)

    @Query("UPDATE ai_chat_sessions SET title = :newTitle, updatedAtMs = :updatedAtMs WHERE id = :sessionId")
    suspend fun renameChatSession(sessionId: String, newTitle: String, updatedAtMs: Long)

    @Query("DELETE FROM ai_chat_sessions WHERE id = :sessionId")
    suspend fun deleteChatSession(sessionId: String)

    @Query("SELECT * FROM ai_chat_messages WHERE sessionId = :sessionId ORDER BY createdAtMs ASC")
    suspend fun getChatMessagesOnce(sessionId: String): List<AiChatMessageEntity>

    companion object {
        const val DEFAULT_SESSION_ID = "session_default"
        const val CABIN_DEFAULT_SESSION_ID = "session_cabin_main"
    }
}

@Dao
interface ExtensionModulesDao {
    // Study Tracker
    @Query("SELECT * FROM study_items ORDER BY updatedAtMs DESC")
    fun observeStudyItems(): Flow<List<StudyItemEntity>>

    @Query("SELECT * FROM study_items WHERE id = :id LIMIT 1")
    suspend fun getStudyItemOnce(id: String): StudyItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudyItems(items: List<StudyItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudyItem(item: StudyItemEntity)

    @Query("DELETE FROM study_items WHERE id = :id")
    suspend fun deleteStudyItem(id: String)

    // Private Diary
    @Query("SELECT * FROM diary_entries ORDER BY createdAtMs DESC")
    fun observeDiaryEntries(): Flow<List<DiaryEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDiaryEntries(entries: List<DiaryEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDiaryEntry(entry: DiaryEntryEntity)

    @Query("DELETE FROM diary_entries WHERE id = :id")
    suspend fun deleteDiaryEntry(id: String)

    // Personal Knowledge Base
    @Query("SELECT * FROM knowledge_notes ORDER BY pinned DESC, updatedAtMs DESC")
    fun observeKnowledgeNotes(): Flow<List<KnowledgeNoteEntity>>

    @Query("SELECT * FROM knowledge_notes WHERE id = :id LIMIT 1")
    suspend fun getKnowledgeNoteOnce(id: String): KnowledgeNoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKnowledgeNotes(notes: List<KnowledgeNoteEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKnowledgeNote(note: KnowledgeNoteEntity)

    @Query("DELETE FROM knowledge_notes WHERE id = :id")
    suspend fun deleteKnowledgeNote(id: String)

    // Project Management
    @Query("SELECT * FROM project_items ORDER BY updatedAtMs DESC")
    fun observeProjectItems(): Flow<List<ProjectItemEntity>>

    @Query("SELECT * FROM project_items WHERE id = :id LIMIT 1")
    suspend fun getProjectItemOnce(id: String): ProjectItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProjectItems(items: List<ProjectItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProjectItem(item: ProjectItemEntity)

    @Query("DELETE FROM project_items WHERE id = :id")
    suspend fun deleteProjectItem(id: String)
}
