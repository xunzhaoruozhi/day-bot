package com.example.viewmodel

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.realtime.LookoutForegroundBackgroundCoordinator
import com.example.ai.realtime.MossLiveRealtimeEngine
import com.example.core.common.TimeSpec
import com.example.core.device.DeviceInfoSnapshot
import com.example.core.device.DevicePermissionItem
import com.example.core.device.ScreenCaptureCoordinator
import com.example.core.di.AppContainer
import com.example.core.hardware.HealthNotificationHelper
import com.example.core.hardware.LiveActivityStatus
import com.example.core.hardware.LiveSleepMonitorState
import com.example.core.hardware.LiveWorkoutTelemetry
import com.example.core.hardware.SleepMonitorCoordinator
import com.example.core.hardware.SleepMonitorForegroundService
import com.example.core.result.AppResult
import com.example.core.result.DayOsError
import com.example.data.AiAttachment
import com.example.data.AiChatSession
import com.example.data.AiMessage
import com.example.data.AiPlanAssessment
import com.example.data.BackgroundAgentJob
import com.example.data.DailyTaskStatusRecord
import com.example.data.DayOsUiState
import com.example.data.ExtensionModulesState
import com.example.data.HealthReminderSettings
import com.example.data.KnowledgeNote
import com.example.data.LiabilityItem
import com.example.data.MealVisionRecognition
import com.example.data.ModelProviderType
import com.example.data.ModelRole
import com.example.data.NotificationItem
import com.example.data.PendingSensitiveAction
import com.example.data.RealtimeVoiceUiState
import com.example.data.RecipeCategoryGroup
import com.example.data.RecipeDetail
import com.example.data.RecipeSearchCard
import com.example.data.SleepAudioEventRecord
import com.example.data.StorageItem
import com.example.data.TaskPriority
import com.example.data.WorkoutSessionRecord
import com.example.domain.finance.DebtLoanCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Reactive UI Facade ViewModel assembling Room + DataStore + Hardware + AI Harness +
 * MOSS-Live Realtime Voice + Lookout Foreground–Background Coordinator streams.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DayOsViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val pendingAssessment = MutableStateFlow<AiPlanAssessment?>(null)
    private val toastMessage = MutableStateFlow<String?>(null)
    private val activeCabinSessionId = MutableStateFlow("session_cabin_main")
    private val streamingReplyText = MutableStateFlow("")
    private val isStreamingReply = MutableStateFlow(false)
    private val cabinSensitiveAction = MutableStateFlow<PendingSensitiveAction?>(null)

    private val gpsTracker = container.createGpsWorkoutTracker(viewModelScope)
    private val stepMonitor = container.createStepAndMotionMonitor { _, nowEpochMs ->
        viewModelScope.launch {
            container.preferencesStore.recordStandUpReset(nowEpochMs)
            container.preferencesStore.saveDailySteps(
                TimeSpec.todayIso(nowEpochMs),
                stepMonitorStatusSnapshot()
            )
        }
    }

    private lateinit var mossLiveEngine: MossLiveRealtimeEngine
    private val lookoutCoordinator: LookoutForegroundBackgroundCoordinator =
        LookoutForegroundBackgroundCoordinator(
            agentEngine = container.aiAgentEngine,
            scope = viewModelScope,
            onProactiveAnnouncement = { summary ->
                if (::mossLiveEngine.isInitialized) {
                    mossLiveEngine.speakProactively(summary)
                }
            }
        )

    init {
        mossLiveEngine = MossLiveRealtimeEngine(
            context = container.appContext,
            secretStore = container.secretStore,
            scope = viewModelScope,
            onDelegateToBackground = { prompt ->
                lookoutCoordinator.dispatchBackgroundTask(prompt, activeCabinSessionId.value)
            }
        )

        viewModelScope.launch {
            runCatching { container.initialSeed.ensureSeeded() }
                .onFailure { toastMessage.value = "本地数据初始化异常，请重试" }

            val prefs = container.preferencesStore.preferencesFlow.first()
            stepMonitor.restorePersistedTodaySteps(
                savedDate = prefs.dailyStepsDate,
                savedSteps = prefs.dailyStepsCount,
                stepGoal = prefs.dailyStepGoal
            )
            stepMonitor.startMonitoring()
        }

        // Sync GPS workout steps & movement directly into live step/sedentary monitor
        viewModelScope.launch {
            var lastWorkoutSteps = 0
            gpsTracker.telemetry.collect { telemetry ->
                if (telemetry.isTracking) {
                    val delta = (telemetry.steps - lastWorkoutSteps).coerceAtLeast(0)
                    lastWorkoutSteps = telemetry.steps
                    val moving = telemetry.currentSpeedKmh > 2.2f
                    if (delta > 0 || moving) {
                        stepMonitor.syncFromGpsWorkout(delta, moving)
                    }
                } else {
                    lastWorkoutSteps = 0
                }
            }
        }
    }

    private fun stepMonitorStatusSnapshot(): Int = stepMonitor.status.value.todaySteps

    override fun onCleared() {
        gpsTracker.stopAndReset()
        stepMonitor.stopMonitoring()
        mossLiveEngine.release()
        super.onCleared()
    }

    private val coreProfileFlow = combine(
        container.preferencesStore.preferencesFlow,
        container.profileRepository.observeProfile(),
        container.profileRepository.observeAppModules(),
        container.profileRepository.observeNotifications()
    ) { prefs, profile, modules, notifications ->
        CoreProfileBundle(
            onboardingCompleted = prefs.onboardingCompleted,
            onboardingStep = prefs.onboardingStep,
            profile = profile,
            modules = modules,
            notifications = notifications,
            healthReminders = HealthReminderSettings(
                waterGoalMl = prefs.waterGoalMl,
                waterReminderEnabled = prefs.waterReminderEnabled,
                waterIntervalMinutes = prefs.waterIntervalMinutes,
                sedentaryReminderEnabled = prefs.sedentaryReminderEnabled,
                sedentaryThresholdMinutes = prefs.sedentaryThresholdMinutes,
                lastStandUpEpochMs = prefs.lastStandUpEpochMs
            ),
            homeHiddenModules = prefs.homeHiddenModules
        )
    }

    private val lifeDomainFlow = combine(
        container.bodyRepository.observeBodyState(),
        container.planRepository.observePlanState(),
        container.taskRepository.observeTasks(),
        container.taskRepository.observeHabits(),
        container.assetRepository.observeAssetState()
    ) { body, plan, tasks, habits, assets ->
        LifeDomainBundle(body, plan, tasks, habits, assets)
    }

    private val workoutAndAiFlow = combine(
        container.aiSettingsRepository.observeAiSettings(),
        container.aiSettingsRepository.observeChatMessages(),
        container.bodyRepository.observeWorkoutSessions(),
        gpsTracker.telemetry,
        combine(pendingAssessment, toastMessage) { a, t -> Pair(a, t) }
    ) { aiSettings, chatMessages, workouts, liveWorkout, (assessment, toast) ->
        AiTransientBundle(
            aiSettings = aiSettings.copy(harnessToolCount = container.toolRegistry.registeredTools().size),
            chatMessages = chatMessages,
            workoutSessions = workouts,
            liveWorkout = liveWorkout,
            pendingAssessment = assessment,
            toast = toast
        )
    }

    private val cabinMessagesFlow = activeCabinSessionId.flatMapLatest { sid ->
        container.aiSettingsRepository.observeChatMessagesForSession(sid)
    }

    private val cabinAndVoiceFlow = combine(
        container.aiSettingsRepository.observeChatSessions(),
        activeCabinSessionId,
        cabinMessagesFlow,
        combine(streamingReplyText, isStreamingReply) { s, streaming -> s to streaming },
        combine(
            mossLiveEngine.uiState,
            lookoutCoordinator.jobs,
            cabinSensitiveAction,
            lookoutCoordinator.pendingSensitive
        ) { voice, jobs, cabSens, lookSens ->
            VoiceAndJobBundle(voice, jobs, cabSens ?: lookSens)
        }
    ) { sessions, activeSid, cabMsgs, (streamTxt, streaming), voiceBundle ->
        CabinAndVoiceBundle(
            sessions = sessions,
            activeSessionId = activeSid,
            cabinMessages = cabMsgs,
            streamingReplyText = streamTxt,
            isStreamingReply = streaming,
            realtimeVoice = voiceBundle.voice,
            backgroundJobs = voiceBundle.jobs,
            pendingSensitiveAction = voiceBundle.pendingSensitive
        )
    }

    private val sleepAndExtensionsFlow = combine(
        SleepMonitorCoordinator.state,
        container.bodyRepository.observeSleepAudioEvents(),
        container.extensionRepository.observeExtensions(),
        stepMonitor.status,
        combine(
            container.taskRepository.observeDailyStatuses(),
            container.bodyRepository.observeSavedRecipes()
        ) { statuses, recipes -> statuses to recipes }
    ) { liveSleep, audioEvents, extensions, liveActivity, (dailyStatuses, savedRecipes) ->
        SleepAndExtensionBundle(liveSleep, audioEvents, extensions, liveActivity, dailyStatuses, savedRecipes)
    }

    val uiState: StateFlow<DayOsUiState> = combine(
        coreProfileFlow,
        lifeDomainFlow,
        workoutAndAiFlow,
        sleepAndExtensionsFlow,
        cabinAndVoiceFlow
    ) { core, life, ai, extra, cabin ->
        val mergedNotifications = buildDynamicInsights(
            persisted = core.notifications,
            life = life,
            reminders = core.healthReminders,
            liveActivity = extra.liveActivity
        )
        DayOsUiState(
            onboardingCompleted = core.onboardingCompleted,
            onboardingStep = core.onboardingStep,
            profile = core.profile,
            body = life.body,
            plan = life.plan.copy(pendingAssessment = ai.pendingAssessment),
            tasks = life.tasks,
            habits = life.habits,
            assets = life.assets,
            aiMessages = ai.chatMessages,
            cabinSessions = cabin.sessions,
            activeCabinSessionId = cabin.activeSessionId,
            cabinMessages = cabin.cabinMessages,
            streamingReplyText = cabin.streamingReplyText,
            isStreamingReply = cabin.isStreamingReply,
            pendingSensitiveAction = cabin.pendingSensitiveAction,
            backgroundJobs = cabin.backgroundJobs,
            realtimeVoice = cabin.realtimeVoice,
            aiSettings = ai.aiSettings,
            appModules = core.modules,
            notifications = mergedNotifications,
            workoutSessions = ai.workoutSessions,
            liveWorkout = ai.liveWorkout,
            healthReminders = core.healthReminders,
            liveActivity = extra.liveActivity,
            liveSleepMonitor = extra.liveSleepMonitor,
            sleepAudioEvents = extra.sleepAudioEvents,
            homeHiddenModules = core.homeHiddenModules,
            extensions = extra.extensions,
            dailyStatuses = extra.dailyStatuses,
            savedRecipes = extra.savedRecipes,
            toastMessage = ai.toast
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DayOsUiState()
    )

    private fun buildDynamicInsights(
        persisted: List<NotificationItem>,
        life: LifeDomainBundle,
        reminders: HealthReminderSettings,
        liveActivity: LiveActivityStatus
    ): List<NotificationItem> {
        val dynamic = mutableListOf<NotificationItem>()
        val waterPct = (life.body.waterMl * 100 / reminders.waterGoalMl.coerceAtLeast(100))
        if (waterPct < 80) {
            dynamic += NotificationItem(
                id = "dyn_water",
                title = "饮水进度提醒 ($waterPct%)",
                body = "今日已饮水 ${life.body.waterMl}/${reminders.waterGoalMl} ml，建议补充一杯温水维持代谢。",
                timeLabel = "实时洞察",
                read = false
            )
        }
        val sitMins = reminders.minutesSinceLastStandUp()
        if (sitMins >= reminders.sedentaryThresholdMinutes) {
            dynamic += NotificationItem(
                id = "dyn_sedentary",
                title = "久坐监测预警（已静坐 ${sitMins} 分钟）",
                body = "当前今日步数 ${liveActivity.todaySteps} 步，建议起身走动 2 分钟，步数传感或 GPS 移动将自动重置计时。",
                timeLabel = "传感器联动",
                read = false
            )
        }
        if (life.assets.liabilities.isNotEmpty()) {
            val advice = DebtLoanCalculator.buildPortfolioAssetAdvice(life.assets)
            dynamic += NotificationItem(
                id = "dyn_asset_health",
                title = "资产与负债洞察 · ${advice.healthLevel} (${advice.healthScore}分)",
                body = advice.actionSuggestion,
                timeLabel = "财务算法",
                read = false
            )
        }
        return dynamic + persisted
    }

    fun clearToast() {
        toastMessage.value = null
    }

    private fun showToast(message: String) {
        toastMessage.value = message
    }

    // --- First-Launch Onboarding ---
    fun setOnboardingStep(step: Int) {
        viewModelScope.launch { container.preferencesStore.setOnboardingStep(step) }
    }

    fun completeOnboarding(skipped: Boolean = false) {
        viewModelScope.launch {
            container.preferencesStore.setOnboardingCompleted(true)
            showToast(if (skipped) "已跳过非必要配置，可随时在「我的」中补充" else "Day OS 初始化完成，已持久化到本地")
        }
    }

    fun restartOnboarding() {
        viewModelScope.launch { container.preferencesStore.setOnboardingCompleted(false) }
    }

    // --- Profile ---
    fun updateProfile(
        name: String? = null,
        gender: String? = null,
        heightCm: Float? = null,
        currentWeightKg: Float? = null,
        targetWeightKg: Float? = null,
        wakeTime: String? = null,
        sleepTime: String? = null,
        primaryGoal: String? = null
    ) {
        viewModelScope.launch {
            container.profileRepository.updateProfile(
                name, gender, heightCm, currentWeightKg, targetWeightKg, wakeTime, sleepTime, primaryGoal
            ).onFailure { showToast(it.userMessage) }
        }
    }

    // --- Body & Sleep ---
    fun updateMeasurement(key: String, newValueCm: Float) {
        viewModelScope.launch {
            container.updateBodyMeasurementUseCase(key, newValueCm)
                .onSuccess { showToast("已保存围度记录到本地数据库") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun addDietOrExerciseLog(title: String, type: String, kcal: Int, note: String, photoPath: String = "") {
        if (title.isBlank()) return
        viewModelScope.launch {
            container.bodyRepository.addDietOrExerciseLog(title, type, kcal, note, photoPath)
                .onSuccess { showToast("已保存${type}记录：${title.trim()}") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    suspend fun saveMealPhotoBitmap(bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(container.appContext.filesDir, "meal_photos").apply { mkdirs() }
            val outFile = File(dir, "meal_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos -> bitmap.compress(Bitmap.CompressFormat.JPEG, 86, fos) }
            outFile.absolutePath
        }.getOrDefault("")
    }

    suspend fun copyMealPhotoUri(uri: Uri): String = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(container.appContext.filesDir, "meal_photos").apply { mkdirs() }
            val outFile = File(dir, "meal_${System.currentTimeMillis()}.jpg")
            container.appContext.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            }
            outFile.absolutePath
        }.getOrDefault("")
    }

    fun startSleepMonitor() {
        SleepMonitorForegroundService.start(container.appContext)
        showToast("已开启后台睡眠监测，锁屏后仍会静默分析打鼾与梦话")
    }

    fun stopSleepMonitorAndSave() {
        SleepMonitorForegroundService.stop(container.appContext)
        val summary = SleepMonitorCoordinator.snapshotAndReset()
        viewModelScope.launch {
            container.bodyRepository.saveSleepMonitorSession(summary)
                .onSuccess { showToast("睡眠报告已生成：综合 ${summary.score} 分（${summary.rating}）· 打鼾 ${summary.snoreCount} 次") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun logManualSleep(bedTime: String, wakeTime: String, note: String) {
        viewModelScope.launch {
            container.bodyRepository.logManualSleep(bedTime, wakeTime, note)
                .onSuccess { showToast("已保存昨晚睡眠记录（$bedTime - $wakeTime）") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun toggleHomeModuleVisibility(moduleKey: String) {
        viewModelScope.launch { container.preferencesStore.toggleHomeModuleVisibility(moduleKey) }
    }

    fun addWaterIntake(amountMl: Int = 250) {
        viewModelScope.launch {
            container.bodyRepository.addWaterIntake(amountMl)
                .onSuccess { total -> showToast("饮水 +${amountMl} ml（今日累计 ${total} ml）") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun refreshStepMonitorPermissions() {
        stepMonitor.startMonitoring()
    }

    fun deleteDietOrExerciseLog(logId: String, type: String) {
        viewModelScope.launch {
            container.bodyRepository.deleteDietOrExerciseLog(logId, type)
                .onSuccess { showToast("已删除该条${type}记录") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    /**
     * Recognizes a photographed/selected meal using the user's connected Vision model
     * and returns structured dish name + estimated kcal + nutrition note.
     */
    suspend fun recognizeMealPhotoWithVision(photoPath: String): AppResult<MealVisionRecognition> =
        withContext(Dispatchers.IO) {
            if (photoPath.isBlank()) {
                return@withContext AppResult.Failure(DayOsError.Validation("请先拍照或选择餐食照片"))
            }
            val file = File(photoPath)
            if (!file.exists()) {
                return@withContext AppResult.Failure(DayOsError.NotFound("未找到本地餐食图片文件"))
            }
            val settings = container.aiSettingsRepository.getAiSettingsOnce()
            val visionModel = settings.models.firstOrNull { it.role == ModelRole.VISION && it.connected }
                ?: return@withContext AppResult.Failure(
                    DayOsError.Validation("请先在「AI 引擎中心」配置并连通视觉模型（如 agens/agnes-2.5-flash），即可自动识图估热量")
                )

            val bytes = runCatching { file.readBytes() }.getOrNull()
                ?: return@withContext AppResult.Failure(DayOsError.Unexpected("读取图片失败"))
            val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            val sysPrompt = "你是专业的营养师与视觉识图助手。请严格只返回一行 JSON，不要包含 Markdown 代码块或多余文字，格式：{\"dishName\":\"菜名\",\"kcal\":450,\"note\":\"简短营养成分与份量估算\"}"
            val userPrompt = "请识别这张照片里的食物或菜品，估算整份大约热量（单位 kcal，整数），并给出一句不超过 30 字的营养点评。"
            when (
                val res = container.modelAdapter.streamGenerateText(
                    config = visionModel,
                    systemPrompt = sysPrompt,
                    history = emptyList(),
                    userPrompt = userPrompt,
                    imageBase64Jpeg = b64,
                    onTokenDelta = {}
                )
            ) {
                is AppResult.Success -> {
                    val parsed = parseMealVisionJson(res.data)
                    AppResult.Success(parsed)
                }
                is AppResult.Failure -> res
            }
        }

    private fun parseMealVisionJson(raw: String): MealVisionRecognition {
        val cleaned = raw.trim()
            .removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val jsonSlice = run {
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
        }
        return runCatching {
            val obj = org.json.JSONObject(jsonSlice)
            val name = obj.optString("dishName", "").ifBlank { obj.optString("name", "AI 识别餐食") }.trim()
            val kcal = obj.optInt("kcal", 420).coerceIn(30, 3000)
            val note = obj.optString("note", "AI 视觉估算热量").trim()
            MealVisionRecognition(name, kcal, note)
        }.getOrElse {
            val num = Regex("""(\d{2,4})\s*(?:kcal|大卡|千卡)?""", RegexOption.IGNORE_CASE)
                .find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(30, 3000) ?: 420
            MealVisionRecognition(
                dishName = raw.lineSequence().firstOrNull { it.isNotBlank() }?.take(18)?.trim() ?: "AI 识别餐食",
                estimatedKcal = num,
                nutritionNote = raw.take(60).trim()
            )
        }
    }

    // --- Xiachufang (下厨房) Recipe Search, Category Tree, Detail & Favorites ---
    suspend fun fetchRecipeCategories(forceRefresh: Boolean = false): AppResult<List<RecipeCategoryGroup>> =
        container.xiachufangRecipeClient.fetchCategories(forceRefresh)

    suspend fun searchXiachufangRecipes(keyword: String): AppResult<List<RecipeSearchCard>> =
        container.xiachufangRecipeClient.searchRecipes(keyword)

    suspend fun fetchXiachufangRecipeDetail(recipeId: String): AppResult<RecipeDetail> =
        container.xiachufangRecipeClient.fetchRecipeDetail(recipeId)

    fun toggleSaveRecipe(recipe: RecipeDetail) {
        viewModelScope.launch {
            container.bodyRepository.toggleSaveRecipe(recipe)
                .onSuccess { saved ->
                    showToast(if (saved) "已收藏菜谱「${recipe.name}」到本地" else "已取消收藏「${recipe.name}」")
                }
                .onFailure { showToast(it.userMessage) }
        }
    }

    // --- Tasks, Habits & Monthly Calendar Status ---
    fun toggleTask(taskId: String) {
        viewModelScope.launch {
            container.toggleTaskWithPlanSyncUseCase(taskId).onFailure { showToast(it.userMessage) }
        }
    }

    fun addTask(title: String, category: String, timeLabel: String, priority: TaskPriority, repeatRule: String) {
        viewModelScope.launch {
            container.createTaskUseCase(title, category, timeLabel, priority, repeatRule)
                .onSuccess { showToast("已新增任务：${title.trim()}") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun addTaskForDate(
        scheduledDate: String,
        title: String,
        category: String,
        timeLabel: String,
        priority: TaskPriority,
        repeatRule: String
    ) {
        viewModelScope.launch {
            container.taskRepository.addTaskForDate(scheduledDate, title, category, timeLabel, priority, repeatRule)
                .onSuccess { showToast("已为 $scheduledDate 新增任务：${title.trim()}") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun carryOverUnfinishedTasks(fromDate: String, toDate: String) {
        viewModelScope.launch {
            container.taskRepository.carryOverUnfinishedTasks(fromDate, toDate)
                .onSuccess { count ->
                    if (count > 0) {
                        showToast("已将 $count 项未完成任务顺延至 $toDate")
                    } else {
                        showToast("该日没有需要顺延的未完成任务")
                    }
                }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun updateDailyStatus(localDate: String, statusCode: String? = null, note: String? = null) {
        viewModelScope.launch {
            container.taskRepository.updateDailyStatus(localDate, statusCode, note)
                .onSuccess { showToast("已更新 $localDate 的每日状态记录") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun toggleHabit(habitId: String) {
        viewModelScope.launch {
            container.taskRepository.toggleHabit(habitId).onFailure { showToast(it.userMessage) }
        }
    }

    // --- Plan & Plan Maintenance ---
    fun togglePlanLock(locked: Boolean) {
        viewModelScope.launch {
            container.planRepository.togglePlanLock(locked)
                .onSuccess { showToast(if (locked) "已开启计划保护锁定" else "已暂时关闭计划锁定（建议保持开启）") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun submitMaintenanceRequest(dateLabel: String, reasonCategory: String, explanation: String) {
        val currentPlan = uiState.value.plan
        when (val result = container.evaluatePlanAdjustmentUseCase(currentPlan, dateLabel, reasonCategory, explanation)) {
            is AppResult.Success -> pendingAssessment.value = result.data
            is AppResult.Failure -> showToast(result.error.userMessage)
        }
    }

    fun applyPendingAssessment() {
        val assessment = pendingAssessment.value ?: return
        viewModelScope.launch {
            container.applyPlanMaintenanceUseCase(assessment)
                .onSuccess { newVersion ->
                    pendingAssessment.value = null
                    showToast("已原子应用调整方案，计划更新至 $newVersion")
                }
                .onFailure { showToast(it.userMessage) }
        }
    }

    // --- Assets, Payment Accounts, Liabilities & Storage Box ---
    fun addTransaction(title: String, category: String, accountId: String, amount: Double, isIncome: Boolean) {
        viewModelScope.launch {
            container.recordTransactionUseCase(title, category, accountId, amount, isIncome)
                .onSuccess {
                    val label = if (isIncome) "收入" else "支出"
                    showToast("已记入${label} ¥${String.format(Locale.US, "%.2f", amount)}")
                }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun deleteTransaction(txId: String) {
        viewModelScope.launch {
            container.assetRepository.deleteTransaction(txId)
                .onSuccess { showToast("已删除该笔流水") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun addAssetAccount(name: String, channel: String, initialBalanceYuan: Double, note: String) {
        viewModelScope.launch {
            container.assetRepository.addAccount(name, channel, initialBalanceYuan, note)
                .onSuccess { showToast("已添加支付方式：$name ($channel)") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun deleteAssetAccount(accountId: String) {
        viewModelScope.launch {
            container.assetRepository.deleteAccount(accountId)
                .onSuccess { showToast("已移除该账户") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun upsertLiability(item: LiabilityItem) {
        viewModelScope.launch {
            container.assetRepository.upsertLiability(item)
                .onSuccess { showToast("已保存负债计划：${item.title}") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun deleteLiability(liabilityId: String) {
        viewModelScope.launch {
            container.assetRepository.deleteLiability(liabilityId)
                .onSuccess { showToast("已删除该笔负债记录") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun upsertStorageItem(item: StorageItem) {
        viewModelScope.launch {
            container.assetRepository.upsertStorageItem(item)
                .onSuccess { showToast("已登记储物箱物品：${item.name}") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun deleteStorageItem(itemId: String) {
        viewModelScope.launch {
            container.assetRepository.deleteStorageItem(itemId)
                .onSuccess { showToast("已从储物箱移除该物品") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    // --- Global AI Dispatch Center ---
    fun sendAiMessage(userText: String) {
        viewModelScope.launch {
            container.aiAgentEngine.processSessionMessage("session_default", userText, null) {}
                .onSuccess { turn ->
                    if (turn.pendingSensitiveAction != null) {
                        cabinSensitiveAction.value = turn.pendingSensitiveAction
                    }
                }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun executeAiActionCard(messageId: String, onOpenMaintenance: () -> Unit) {
        val msg = uiState.value.aiMessages.firstOrNull { it.id == messageId }
            ?: uiState.value.cabinMessages.firstOrNull { it.id == messageId }
            ?: return
        val card = msg.actionCard ?: return
        if (card.executed) return

        viewModelScope.launch {
            if (card.actionType == "OPEN_MAINTENANCE") {
                container.aiSettingsRepository.markChatActionExecuted(messageId)
                onOpenMaintenance()
                return@launch
            }
            when (val res = container.aiAgentEngine.executeActionCard(card.actionType)) {
                is AppResult.Success -> {
                    container.aiSettingsRepository.markChatActionExecuted(messageId)
                    showToast(res.data)
                }
                is AppResult.Failure -> showToast(res.error.userMessage)
            }
        }
    }

    // --- AI Cabin (AI 小屋) Multi-Session Streaming & Multimodal ---
    fun selectCabinSession(sessionId: String) {
        activeCabinSessionId.value = sessionId
    }

    fun createCabinSession(title: String = "新对话") {
        viewModelScope.launch {
            container.aiSettingsRepository.createChatSession(title)
                .onSuccess { newId ->
                    activeCabinSessionId.value = newId
                    showToast("已新建会话：$title")
                }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun renameCabinSession(sessionId: String, newTitle: String) {
        viewModelScope.launch {
            container.aiSettingsRepository.renameChatSession(sessionId, newTitle)
                .onSuccess { showToast("会话已重命名为：$newTitle") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun deleteCabinSession(sessionId: String) {
        viewModelScope.launch {
            container.aiSettingsRepository.deleteChatSession(sessionId)
                .onSuccess {
                    if (activeCabinSessionId.value == sessionId) {
                        val fallback = uiState.value.cabinSessions.firstOrNull { it.id != sessionId }?.id
                            ?: "session_cabin_main"
                        activeCabinSessionId.value = fallback
                    }
                    showToast("已删除该历史会话")
                }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun sendCabinMessage(userText: String, attachment: AiAttachment? = null) {
        val sid = activeCabinSessionId.value
        if (isStreamingReply.value) return
        viewModelScope.launch {
            isStreamingReply.value = true
            streamingReplyText.value = ""
            try {
                val res = container.aiAgentEngine.processSessionMessage(
                    sessionId = sid,
                    userText = userText,
                    attachment = attachment,
                    onTokenDelta = { delta ->
                        streamingReplyText.value += delta
                    }
                )
                when (res) {
                    is AppResult.Success -> {
                        if (res.data.pendingSensitiveAction != null) {
                            cabinSensitiveAction.value = res.data.pendingSensitiveAction
                        }
                    }
                    is AppResult.Failure -> showToast(res.error.userMessage)
                }
            } finally {
                isStreamingReply.value = false
                streamingReplyText.value = ""
            }
        }
    }

    fun captureScreenAttachmentForCabin(): AiAttachment? {
        if (!ScreenCaptureCoordinator.state.value.isActive) {
            showToast("请先开启「屏幕共享」授权后再截取屏幕内容")
            return null
        }
        val file = ScreenCaptureCoordinator.captureAndSaveToCache(container.appContext)
        if (file == null) {
            showToast("尚未采集到屏幕帧，请稍后重试")
            return null
        }
        showToast("已附加当前屏幕画面")
        return AiAttachment(type = "SCREEN", label = "当前屏幕截图", path = file.absolutePath)
    }

    fun approveSensitiveAction() {
        val cabinAct = cabinSensitiveAction.value
        if (cabinAct != null) {
            cabinSensitiveAction.value = null
            viewModelScope.launch {
                container.aiAgentEngine.executeConfirmedSensitiveAction(cabinAct)
                    .onSuccess { showToast("已按确认执行：${cabinAct.title}") }
                    .onFailure { showToast(it.userMessage) }
            }
            return
        }
        lookoutCoordinator.approvePendingSensitiveAction()
    }

    fun rejectSensitiveAction() {
        val cabinAct = cabinSensitiveAction.value
        if (cabinAct != null) {
            cabinSensitiveAction.value = null
            showToast("已取消敏感操作：${cabinAct.title}")
            return
        }
        lookoutCoordinator.rejectPendingSensitiveAction()
    }

    // --- MOSS-Live Realtime Voice & Lookout Dual-Model Coordinator ---
    fun startRealtimeVoice() {
        val cfg = uiState.value.aiSettings.models.firstOrNull { it.role == ModelRole.REALTIME }
        mossLiveEngine.startSession(cfg)
    }

    fun stopRealtimeVoice() = mossLiveEngine.stopSession()
    fun toggleRealtimeMute() = mossLiveEngine.toggleMute()
    fun toggleRealtimeStandby() = mossLiveEngine.toggleStandbyMode()
    fun toggleRealtimeBargeIn() = mossLiveEngine.toggleBargeIn()
    fun interruptRealtimeSpeech() = mossLiveEngine.interruptAiSpeech()
    fun sendRealtimeUtterance(text: String) = mossLiveEngine.sendUserUtterance(text)
    fun setRealtimeCameraActive(active: Boolean) = mossLiveEngine.setCameraPerceptionActive(active)
    fun pushRealtimeCameraFrame(jpegBytes: ByteArray) = mossLiveEngine.pushCameraFrameJpeg(jpegBytes)

    fun dispatchLookoutBackgroundTask(prompt: String) {
        if (prompt.isBlank()) return
        lookoutCoordinator.dispatchBackgroundTask(prompt.trim(), activeCabinSessionId.value)
        showToast("后台推理 Agent 已并行启动，前台对话不受影响")
    }

    fun toggleLookoutPause() = lookoutCoordinator.togglePauseAll()
    fun takeoverLookoutJob(jobId: String) {
        lookoutCoordinator.humanTakeover(jobId)
        showToast("已中止自动执行并交由人工接管")
    }

    // --- Android Device Permissions & Capabilities ---
    fun auditDevicePermissions(): List<DevicePermissionItem> = container.deviceController.auditPermissions()
    fun getDeviceInfoSnapshot(): DeviceInfoSnapshot = container.deviceController.getDeviceInfo()
    fun openSystemAppSettings() {
        container.deviceController.openSystemAction("app_settings")
    }

    fun setAuthorizedSafFolder(treeUri: Uri) {
        container.deviceController.setAuthorizedFolderUri(treeUri)
        showToast("已授权本地文件夹读写能力 (SAF)")
    }

    fun revokeAuthorizedSafFolder() {
        container.deviceController.revokeAuthorizedFolderUri()
        showToast("已撤销本地文件夹访问授权")
    }

    fun startScreenShare(resultCode: Int, data: Intent) {
        ScreenCaptureCoordinator.startSession(container.appContext, resultCode, data)
        showToast("正在开启真实屏幕共享与识屏能力...")
    }

    fun stopScreenShare() {
        ScreenCaptureCoordinator.stopSession(container.appContext)
        showToast("已停止屏幕共享")
    }

    // --- Local AI Architecture, Models & Feishu / WeChat Claw ---
    fun updateModelConfig(
        role: ModelRole,
        providerType: ModelProviderType,
        baseUrl: String,
        apiKey: String,
        modelName: String
    ) {
        viewModelScope.launch {
            container.aiSettingsRepository.updateModelConfig(role, providerType, baseUrl, apiKey, modelName)
                .onSuccess { showToast("已保存 ${role.title} 配置（密钥本地加密存储）") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun testModelConnection(role: ModelRole) {
        viewModelScope.launch {
            container.aiAgentEngine.testModelEndpoint(role)
                .onSuccess { check ->
                    if (role == ModelRole.EMBEDDING && check.vectorDimension > 0) {
                        container.preferencesStore.updateVectorStats(dimension = check.vectorDimension)
                        showToast("${role.title} 连接校验通过 (${check.vectorDimension}维 · ${check.latencyMs}ms)")
                    } else {
                        showToast("${role.title} 连接校验通过 (${check.latencyMs}ms)")
                    }
                }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun saveChannelIntegration(channelId: String, endpointUrl: String, tokenOrSecret: String, enabled: Boolean) {
        viewModelScope.launch {
            container.aiSettingsRepository.saveChannelIntegration(channelId, endpointUrl, tokenOrSecret, enabled)
                .onSuccess { showToast("已保存外部通道配置") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun testChannelIntegration(channelId: String) {
        viewModelScope.launch {
            val cfg = container.aiSettingsRepository.getChannelIntegrationsOnce().firstOrNull { it.id == channelId }
            if (cfg == null) {
                showToast("未找到通道配置")
                return@launch
            }
            when (val probe = container.channelBridgeClient.testConnection(cfg)) {
                is AppResult.Success -> {
                    container.aiSettingsRepository.updateChannelProbeResult(channelId, true, probe.data.message)
                    showToast("${cfg.displayName} 真实连通测试成功 (${probe.data.latencyMs}ms)")
                }
                is AppResult.Failure -> {
                    container.aiSettingsRepository.updateChannelProbeResult(channelId, false, probe.error.userMessage)
                    showToast("${cfg.displayName} 测试失败：${probe.error.userMessage}")
                }
            }
        }
    }

    fun rebuildVectorIndex() {
        viewModelScope.launch {
            container.vectorStore.rebuildIndex()
                .onSuccess { count -> showToast("本地向量索引已重建完成（同步 $count 条记忆分片）") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun toggleMemoryPin(id: String) {
        viewModelScope.launch { container.aiSettingsRepository.toggleMemoryPin(id) }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch {
            container.aiSettingsRepository.deleteMemory(id).onSuccess { showToast("已移除该条本地记忆") }
        }
    }

    fun addMemory(category: String, content: String) {
        viewModelScope.launch {
            container.aiSettingsRepository.addMemory(category, content)
                .onSuccess { showToast("已写入本地长期记忆并更新索引") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun updateContextSettings(
        tokenBudget: Int? = null,
        injectBody: Boolean? = null,
        injectPlan: Boolean? = null,
        injectAsset: Boolean? = null,
        showTransferDisclosure: Boolean? = null
    ) {
        viewModelScope.launch {
            container.aiSettingsRepository.updateContextSettings(
                tokenBudget, injectBody, injectPlan, injectAsset, showTransferDisclosure
            )
        }
    }

    fun updateModulePermission(moduleId: String, canRead: Boolean? = null, canWrite: Boolean? = null) {
        viewModelScope.launch {
            container.aiSettingsRepository.updateModulePermission(moduleId, canRead, canWrite)
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun createLocalBackup() {
        viewModelScope.launch {
            container.aiSettingsRepository.createLocalBackup()
                .onSuccess { snap -> showToast("已生成本地备份：${snap.title}") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun simulateExportOrRestore(message: String) = showToast(message)

    // --- App Modules & Notifications ---
    fun toggleAppModuleEnabled(moduleId: String) {
        viewModelScope.launch { container.profileRepository.toggleAppModuleEnabled(moduleId) }
    }

    fun toggleAppModulePinned(moduleId: String) {
        viewModelScope.launch { container.profileRepository.toggleAppModulePinned(moduleId) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { container.profileRepository.markAllNotificationsRead() }
    }

    // --- Health & Sedentary Reminders ---
    fun updateHealthReminderSettings(
        waterGoalMl: Int? = null,
        waterReminderEnabled: Boolean? = null,
        waterIntervalMinutes: Int? = null,
        sedentaryReminderEnabled: Boolean? = null,
        sedentaryThresholdMinutes: Int? = null
    ) {
        viewModelScope.launch {
            container.preferencesStore.updateHealthReminderSettings(
                waterGoalMl, waterReminderEnabled, waterIntervalMinutes,
                sedentaryReminderEnabled, sedentaryThresholdMinutes
            )
            showToast("健康提醒设置已保存到本机")
        }
    }

    fun recordStandUpReset() {
        viewModelScope.launch {
            container.preferencesStore.recordStandUpReset(TimeSpec.nowEpochMs())
            showToast("已记录起身活动，久坐计时已重置")
        }
    }

    fun sendTestHealthNotification(isWater: Boolean) {
        val sent = if (isWater) {
            val state = uiState.value
            container.healthNotificationHelper.sendReminder(
                id = HealthNotificationHelper.NOTIF_ID_WATER,
                title = "Day OS 喝水提醒",
                content = "今日已饮水 ${state.body.waterMl}/${state.healthReminders.waterGoalMl} ml，记得补充一杯温水。"
            )
        } else {
            val threshold = uiState.value.healthReminders.sedentaryThresholdMinutes
            container.healthNotificationHelper.sendReminder(
                id = HealthNotificationHelper.NOTIF_ID_SEDENTARY,
                title = "Day OS 久坐起身提醒",
                content = "专注已超过 $threshold 分钟，起身伸展 2 分钟并远眺放松一下吧。"
            )
        }
        showToast(
            if (sent) {
                if (isWater) "已发送本地喝水通知提醒" else "已发送本地久坐起身通知提醒"
            } else {
                "请先允许通知权限以接收本地健康提醒"
            }
        )
    }

    // --- Live Foreground GPS Workout Tracking ---
    fun selectWorkoutActivityType(type: String) = gpsTracker.selectActivityType(type)
    fun startGpsWorkout() = gpsTracker.startTracking()
    fun togglePauseGpsWorkout() = gpsTracker.togglePause()

    fun finishAndSaveGpsWorkout() {
        val snapshot = gpsTracker.stopAndReset()
        if (snapshot.elapsedSeconds < 1L && snapshot.distanceMeters < 1.0 && snapshot.steps == 0) {
            showToast("已结束本次运动")
            return
        }
        viewModelScope.launch {
            container.bodyRepository.saveWorkoutSession(snapshot)
                .onSuccess {
                    val km = String.format(Locale.US, "%.2f", snapshot.distanceKm)
                    showToast("运动记录已保存到本地：$km km · ${snapshot.estimatedKcal} kcal")
                }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun discardGpsWorkout() {
        gpsTracker.stopAndReset()
        showToast("已取消本次运动记录")
    }

    // --- Phase-2 Extension Modules ---
    fun addStudyItem(title: String, subject: String, targetMinutes: Int, reviewNote: String) {
        viewModelScope.launch {
            container.extensionRepository.addStudyItem(title, subject, targetMinutes, reviewNote)
                .onSuccess { showToast("已添加学习计划：${title.trim()}") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun logStudyPomodoro(studyId: String, minutes: Int = 25) {
        viewModelScope.launch {
            container.extensionRepository.logStudyPomodoro(studyId, minutes)
                .onSuccess { showToast("已完成 1 个专注番茄（+${minutes} 分钟）") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun deleteStudyItem(studyId: String) {
        viewModelScope.launch {
            container.extensionRepository.deleteStudyItem(studyId).onSuccess { showToast("已删除该学习项") }
        }
    }

    fun addDiaryEntry(title: String, content: String, mood: String, tags: String) {
        viewModelScope.launch {
            container.extensionRepository.addDiaryEntry(title, content, mood, tags)
                .onSuccess { showToast("私人日记已安全保存至本机") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun deleteDiaryEntry(entryId: String) {
        viewModelScope.launch {
            container.extensionRepository.deleteDiaryEntry(entryId).onSuccess { showToast("已删除该篇日记") }
        }
    }

    fun addKnowledgeNote(title: String, category: String, content: String, tags: String) {
        viewModelScope.launch {
            container.extensionRepository.addKnowledgeNote(title, category, content, tags)
                .onSuccess { showToast("已存入个人知识库") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun toggleKnowledgePin(noteId: String) {
        viewModelScope.launch { container.extensionRepository.toggleKnowledgePin(noteId) }
    }

    fun deleteKnowledgeNote(noteId: String) {
        viewModelScope.launch {
            container.extensionRepository.deleteKnowledgeNote(noteId).onSuccess { showToast("已移除该知识卡片") }
        }
    }

    fun syncKnowledgeNoteToAiMemory(note: KnowledgeNote) {
        viewModelScope.launch {
            val summary = "【${note.title}】${note.content.take(180)}"
            container.aiSettingsRepository.addMemory("知识库 · ${note.category}", summary, sourceModule = "knowledge")
                .onSuccess { showToast("已同步至 AI 本地长期记忆库") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun addProjectItem(title: String, description: String, deadlineDate: String, milestones: List<String>) {
        viewModelScope.launch {
            container.extensionRepository.addProjectItem(title, description, deadlineDate, milestones)
                .onSuccess { showToast("已创建项目：${title.trim()}") }
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun toggleProjectMilestone(projectId: String, milestoneIndex: Int) {
        viewModelScope.launch {
            container.extensionRepository.toggleProjectMilestone(projectId, milestoneIndex)
                .onFailure { showToast(it.userMessage) }
        }
    }

    fun deleteProjectItem(projectId: String) {
        viewModelScope.launch {
            container.extensionRepository.deleteProjectItem(projectId).onSuccess { showToast("已删除该项目") }
        }
    }
}

private data class CoreProfileBundle(
    val onboardingCompleted: Boolean,
    val onboardingStep: Int,
    val profile: com.example.data.UserProfile,
    val modules: List<com.example.data.AppModuleItem>,
    val notifications: List<NotificationItem>,
    val healthReminders: HealthReminderSettings,
    val homeHiddenModules: Set<String>
)

private data class LifeDomainBundle(
    val body: com.example.data.BodyState,
    val plan: com.example.data.PlanState,
    val tasks: List<com.example.data.TaskItem>,
    val habits: List<com.example.data.HabitItem>,
    val assets: com.example.data.AssetState
)

private data class AiTransientBundle(
    val aiSettings: com.example.data.LocalAiSettings,
    val chatMessages: List<AiMessage>,
    val workoutSessions: List<WorkoutSessionRecord>,
    val liveWorkout: LiveWorkoutTelemetry,
    val pendingAssessment: AiPlanAssessment?,
    val toast: String?
)

private data class SleepAndExtensionBundle(
    val liveSleepMonitor: LiveSleepMonitorState,
    val sleepAudioEvents: List<SleepAudioEventRecord>,
    val extensions: ExtensionModulesState,
    val liveActivity: LiveActivityStatus,
    val dailyStatuses: List<DailyTaskStatusRecord>,
    val savedRecipes: List<RecipeDetail>
)

private data class VoiceAndJobBundle(
    val voice: RealtimeVoiceUiState,
    val jobs: List<BackgroundAgentJob>,
    val pendingSensitive: PendingSensitiveAction?
)

private data class CabinAndVoiceBundle(
    val sessions: List<AiChatSession>,
    val activeSessionId: String,
    val cabinMessages: List<AiMessage>,
    val streamingReplyText: String,
    val isStreamingReply: Boolean,
    val realtimeVoice: RealtimeVoiceUiState,
    val backgroundJobs: List<BackgroundAgentJob>,
    val pendingSensitiveAction: PendingSensitiveAction?
)
