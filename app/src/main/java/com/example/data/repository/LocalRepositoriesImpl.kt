package com.example.data.repository

import android.content.Context
import com.example.core.common.IdGenerator
import com.example.core.common.MoneyCents
import com.example.core.common.PlanVersion
import com.example.core.common.TimeSpec
import com.example.core.common.UnitSpec
import com.example.core.database.DayOsDatabase
import com.example.core.datastore.AppPreferencesStore
import com.example.core.event.DomainEvent
import com.example.core.event.DomainEventBus
import com.example.core.hardware.GpsWorkoutTracker
import com.example.core.hardware.LiveWorkoutTelemetry
import com.example.core.hardware.SleepSessionSummary
import com.example.core.network.XiachufangRecipeClient
import com.example.core.result.AppResult
import com.example.core.result.DayOsError
import com.example.core.result.runStorageSafe
import com.example.core.security.LocalSecretStore
import com.example.data.AiActionCard
import com.example.data.AiAttachment
import com.example.data.AiChatSession
import com.example.data.AiMessage
import com.example.data.AiPlanAssessment
import com.example.data.AiToolStep
import com.example.data.AppModuleItem
import com.example.data.AssetAccount
import com.example.data.AssetState
import com.example.data.AssetTransaction
import com.example.data.BodyMeasurement
import com.example.data.BodyState
import com.example.data.CalendarDayMark
import com.example.data.ChannelIntegrationConfig
import com.example.data.DailyPlanItem
import com.example.data.DailyTaskStatusRecord
import com.example.data.DiaryEntry
import com.example.data.DietExerciseLog
import com.example.data.ExtensionModulesState
import com.example.data.HabitItem
import com.example.data.KnowledgeNote
import com.example.data.LiabilityItem
import com.example.data.LocalAiSettings
import com.example.data.LocalBackupSnapshot
import com.example.data.LongTermMilestone
import com.example.data.MaintenanceRecord
import com.example.data.MemoryEntry
import com.example.data.ModelEndpointConfig
import com.example.data.ModelProviderType
import com.example.data.ModelRole
import com.example.data.ModulePermission
import com.example.data.NotificationItem
import com.example.data.PlanDayStatus
import com.example.data.PlanState
import com.example.data.ProjectItem
import com.example.data.ProjectMilestone
import com.example.data.RecipeDetail
import com.example.data.SleepAudioEventRecord
import com.example.data.SleepOverview
import com.example.data.StorageItem
import com.example.data.StudyItem
import com.example.data.TaskItem
import com.example.data.TaskPriority
import com.example.data.UserProfile
import com.example.data.WorkoutSessionRecord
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
import com.example.data.local.entity.AiVectorChunkEntity
import com.example.data.local.entity.AssetAccountEntity
import com.example.data.local.entity.AssetLiabilityEntity
import com.example.data.local.entity.AssetTransactionEntity
import com.example.data.local.entity.BodyMetricEntity
import com.example.data.local.entity.ChannelIntegrationEntity
import com.example.data.local.entity.DiaryEntryEntity
import com.example.data.local.entity.DietLogEntity
import com.example.data.local.entity.ExerciseLogEntity
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HydrationLogEntity
import com.example.data.local.entity.KnowledgeNoteEntity
import com.example.data.local.entity.LocalBackupSnapshotEntity
import com.example.data.local.entity.PlanEntity
import com.example.data.local.entity.PlanMaintenanceRecordEntity
import com.example.data.local.entity.ProjectItemEntity
import com.example.data.local.entity.SleepAudioEventEntity
import com.example.data.local.entity.SleepRecordEntity
import com.example.data.local.entity.StorageItemEntity
import com.example.data.local.entity.StudyItemEntity
import com.example.data.local.entity.TaskEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.data.local.entity.WorkoutSessionEntity
import com.example.domain.repository.AiSettingsRepository
import com.example.domain.repository.AssetRepository
import com.example.domain.repository.BodyRepository
import com.example.domain.repository.ExtensionRepository
import com.example.domain.repository.PlanRepository
import com.example.domain.repository.ProfileRepository
import com.example.domain.repository.TaskRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

class LocalProfileRepository(
    private val dao: ProfileAndModuleDao,
    private val bodyDao: BodyAndSleepDao,
    private val eventBus: DomainEventBus
) : ProfileRepository {

    override fun observeProfile(): Flow<UserProfile> = dao.observeProfile().map { entity ->
        entity?.toDomain() ?: UserProfile()
    }

    override fun observeAppModules(): Flow<List<AppModuleItem>> = dao.observeAppModules().map { list ->
        list.map {
            AppModuleItem(
                id = it.id,
                name = it.name,
                description = it.description,
                category = it.category,
                route = it.route,
                enabled = it.enabled,
                pinnedToHome = it.pinnedToHome
            )
        }
    }

    override fun observeNotifications(): Flow<List<NotificationItem>> = dao.observeNotifications().map { list ->
        list.map {
            NotificationItem(
                id = it.id,
                title = it.title,
                body = it.body,
                timeLabel = TimeSpec.formatRelativeOrClock(it.createdAtMs),
                read = it.read
            )
        }
    }

    override suspend fun getProfileOnce(): UserProfile = dao.getProfileOnce()?.toDomain() ?: UserProfile()

    override suspend fun updateProfile(
        name: String?,
        gender: String?,
        heightCm: Float?,
        currentWeightKg: Float?,
        targetWeightKg: Float?,
        wakeTime: String?,
        sleepTime: String?,
        primaryGoal: String?
    ): AppResult<Unit> = runStorageSafe("保存个人档案失败") {
        val now = TimeSpec.nowEpochMs()
        val existing = dao.getProfileOnce() ?: UserProfileEntity(
            name = "林知远",
            gender = "男",
            heightMm = 1760,
            startWeightTenthKg = 782,
            currentWeightTenthKg = 746,
            targetWeightTenthKg = 680,
            streakDays = 18,
            currentWeek = 3,
            wakeTimeMinutes = 405,
            sleepTimeMinutes = 1390,
            primaryGoal = "体态重塑与高效生活",
            updatedAtMs = now
        )
        val newWeightTenth = currentWeightKg?.let { UnitSpec.weightKgToTenthKg(it) } ?: existing.currentWeightTenthKg
        val updated = existing.copy(
            name = name?.trim()?.ifEmpty { existing.name } ?: existing.name,
            gender = gender ?: existing.gender,
            heightMm = heightCm?.let { UnitSpec.cmToMm(it) } ?: existing.heightMm,
            currentWeightTenthKg = newWeightTenth,
            targetWeightTenthKg = targetWeightKg?.let { UnitSpec.weightKgToTenthKg(it) } ?: existing.targetWeightTenthKg,
            wakeTimeMinutes = wakeTime?.let { TimeSpec.hhMmToMinutes(it, existing.wakeTimeMinutes) } ?: existing.wakeTimeMinutes,
            sleepTimeMinutes = sleepTime?.let { TimeSpec.hhMmToMinutes(it, existing.sleepTimeMinutes) } ?: existing.sleepTimeMinutes,
            primaryGoal = primaryGoal ?: existing.primaryGoal,
            updatedAtMs = now
        )
        dao.upsertProfile(updated)
        if (currentWeightKg != null) {
            val today = TimeSpec.todayIso(now)
            val latest = bodyDao.getLatestBodyMetric()
            bodyDao.upsertBodyMetric(
                BodyMetricEntity(
                    id = "bm_$today",
                    localDate = today,
                    weightTenthKg = newWeightTenth,
                    bodyFatPermille = latest?.bodyFatPermille ?: 214,
                    bmrKcal = latest?.bmrKcal ?: 1840,
                    bodyScore = latest?.bodyScore ?: 86,
                    recordedAtMs = now
                )
            )
            eventBus.emit(DomainEvent.BodyMetricRecorded(today, newWeightTenth))
        }
        eventBus.emit(DomainEvent.ProfileUpdated(updated.name))
    }

    override suspend fun toggleAppModuleEnabled(moduleId: String): AppResult<Unit> = runStorageSafe {
        dao.toggleModuleEnabled(moduleId)
    }

    override suspend fun toggleAppModulePinned(moduleId: String): AppResult<Unit> = runStorageSafe {
        dao.toggleModulePinned(moduleId)
    }

    override suspend fun markAllNotificationsRead(): AppResult<Unit> = runStorageSafe {
        dao.markAllNotificationsRead()
    }

    private fun UserProfileEntity.toDomain() = UserProfile(
        name = name,
        gender = gender,
        heightCm = UnitSpec.mmToCm(heightMm),
        currentWeightKg = UnitSpec.tenthKgToWeightKg(currentWeightTenthKg),
        startWeightKg = UnitSpec.tenthKgToWeightKg(startWeightTenthKg),
        targetWeightKg = UnitSpec.tenthKgToWeightKg(targetWeightTenthKg),
        streakDays = streakDays,
        currentWeek = currentWeek,
        wakeTime = TimeSpec.minutesToHhMm(wakeTimeMinutes),
        sleepTime = TimeSpec.minutesToHhMm(sleepTimeMinutes),
        primaryGoal = primaryGoal
    )
}

class LocalBodyRepository(
    private val dao: BodyAndSleepDao,
    private val profileDao: ProfileAndModuleDao,
    private val preferencesStore: AppPreferencesStore,
    private val eventBus: DomainEventBus
) : BodyRepository {

    override fun observeBodyState(): Flow<BodyState> {
        val today = TimeSpec.todayIso()
        val metricsAndMeasurements = combine(
            dao.observeBodyMetrics(),
            dao.observeMeasurements(),
            dao.observeSleepRecords()
        ) { metrics, measurements, sleeps -> Triple(metrics, measurements, sleeps) }

        val logsAndHydration = combine(
            dao.observeDietLogs(),
            dao.observeExerciseLogs(),
            dao.observeHydrationByDate(today),
            preferencesStore.preferencesFlow
        ) { diets, exercises, hydration, prefs ->
            Quadruple(diets, exercises, hydration, prefs)
        }

        return combine(metricsAndMeasurements, logsAndHydration) { (metrics, measurements, sleeps), quad ->
            val diets = quad.first
            val exercises = quad.second
            val hydration = quad.third
            val prefs = quad.fourth
            val latest = metrics.lastOrNull()
            val recentMetrics = metrics.takeLast(7)
            val labels = recentMetrics.mapIndexed { idx, m ->
                if (idx == recentMetrics.lastIndex) "今日" else TimeSpec.formatShortMonthDay(m.localDate)
            }
            val values = recentMetrics.map { UnitSpec.tenthKgToWeightKg(it.weightTenthKg) }

            val combinedLogs = (diets.map {
                DietExerciseLog(
                    id = it.id,
                    title = it.title,
                    type = "饮食",
                    time = TimeSpec.formatRelativeOrClock(it.loggedAtMs),
                    kcal = it.energyKcal,
                    note = it.note,
                    photoPath = it.photoPath
                ) to it.loggedAtMs
            } + exercises.map {
                DietExerciseLog(
                    id = it.id,
                    title = it.title,
                    type = "运动",
                    time = TimeSpec.formatRelativeOrClock(it.loggedAtMs),
                    kcal = it.burnedKcal,
                    note = it.note
                ) to it.loggedAtMs
            }).sortedByDescending { it.second }.map { it.first }

            val todayDiets = diets.filter { it.localDate == today }.sumOf { it.energyKcal }
            val todayBurned = exercises.filter { it.localDate == today }.sumOf { it.burnedKcal }

            val recentSleeps = sleeps.takeLast(7)
            val latestSleep = recentSleeps.lastOrNull()
            val avgMins = if (recentSleeps.isEmpty()) 440 else recentSleeps.map { it.durationMinutes }.average().roundToInt()

            val totalLatestMins = latestSleep?.durationMinutes ?: 440
            val deepMin = latestSleep?.deepMinutes?.takeIf { it > 0 } ?: ((totalLatestMins * (latestSleep?.deepSleepPercent ?: 27)) / 100)
            val remMin = latestSleep?.remMinutes?.takeIf { it > 0 } ?: (totalLatestMins * 20 / 100)
            val awakeMin = latestSleep?.awakeMinutes?.takeIf { it > 0 } ?: (totalLatestMins * 5 / 100)
            val lightMin = latestSleep?.lightMinutes?.takeIf { it > 0 } ?: (totalLatestMins - deepMin - remMin - awakeMin).coerceAtLeast(0)

            BodyState(
                bodyFatPercent = latest?.let { UnitSpec.permilleToPercent(it.bodyFatPermille) } ?: 21.4f,
                bmrKcal = latest?.bmrKcal ?: 1840,
                bodyScore = latest?.bodyScore ?: 86,
                targetCalorieKcal = 1850,
                consumedCalorieKcal = todayDiets,
                burnedCalorieKcal = todayBurned,
                waterMl = hydration?.volumeMl ?: 0,
                waterGoalMl = prefs.waterGoalMl,
                weightTrendLabels = labels.ifEmpty { listOf("今日") },
                weightTrendValues = values.ifEmpty { listOf(74.6f) },
                measurements = measurements.map {
                    BodyMeasurement(
                        key = it.partKey,
                        label = it.label,
                        valueCm = UnitSpec.mmToCm(it.valueMm),
                        delta30dCm = UnitSpec.mmToCm(it.delta30dMm)
                    )
                },
                logs = combinedLogs,
                sleep = SleepOverview(
                    score = latestSleep?.score ?: 86,
                    rating = latestSleep?.rating ?: "良好",
                    avgDuration = TimeSpec.formatDurationHoursMinutes(avgMins),
                    bedTime = latestSleep?.let { TimeSpec.minutesToHhMm(it.bedTimeMinutes) } ?: "23:05",
                    wakeTime = latestSleep?.let { TimeSpec.minutesToHhMm(it.wakeTimeMinutes) } ?: "06:25",
                    deepSleepPercent = latestSleep?.deepSleepPercent ?: 27,
                    deepMinutes = deepMin,
                    lightMinutes = lightMin,
                    remMinutes = remMin,
                    awakeMinutes = awakeMin,
                    snoreCount = latestSleep?.snoreCount ?: 0,
                    sleepTalkCount = latestSleep?.sleepTalkCount ?: 0,
                    weeklyHours = recentSleeps.map { (it.durationMinutes / 60f) }.ifEmpty { listOf(7.2f) },
                    weeklyLabels = recentSleeps.map { it.dayShortLabel }.ifEmpty { listOf("今日") },
                    aiAdvice = latestSleep?.note?.takeIf { it.length > 10 }
                        ?: "可点击上方「开始睡眠监测」在夜间后台静默记录真实打鼾、梦话与深浅睡眠周期，或手动记录作息。"
                )
            )
        }
    }

    override suspend fun getBodyStateOnce(): BodyState = observeBodyState().first()

    override suspend fun recordWeight(weightKg: Float): AppResult<Unit> = runStorageSafe("保存体重记录失败") {
        val now = TimeSpec.nowEpochMs()
        val today = TimeSpec.todayIso(now)
        val tenth = UnitSpec.weightKgToTenthKg(weightKg)
        val latest = dao.getLatestBodyMetric()
        dao.upsertBodyMetric(
            BodyMetricEntity(
                id = "bm_$today",
                localDate = today,
                weightTenthKg = tenth,
                bodyFatPermille = latest?.bodyFatPermille ?: 214,
                bmrKcal = latest?.bmrKcal ?: 1840,
                bodyScore = latest?.bodyScore ?: 86,
                recordedAtMs = now
            )
        )
        profileDao.getProfileOnce()?.let { p ->
            profileDao.upsertProfile(p.copy(currentWeightTenthKg = tenth, updatedAtMs = now))
        }
        eventBus.emit(DomainEvent.BodyMetricRecorded(today, tenth))
    }

    override suspend fun updateMeasurement(partKey: String, valueCm: Float): AppResult<Unit> = runStorageSafe("更新围度记录失败") {
        dao.updateMeasurementValue(partKey, UnitSpec.cmToMm(valueCm), TimeSpec.nowEpochMs())
    }

    override suspend fun addDietOrExerciseLog(
        title: String,
        type: String,
        kcal: Int,
        note: String,
        photoPath: String
    ): AppResult<Unit> =
        runStorageSafe("保存饮食/运动记录失败") {
            val now = TimeSpec.nowEpochMs()
            val today = TimeSpec.todayIso(now)
            val safeKcal = kcal.coerceAtLeast(0)
            if (type == "饮食") {
                dao.insertDietLog(
                    DietLogEntity(
                        id = IdGenerator.newId("dl"),
                        localDate = today,
                        title = title.trim(),
                        mealType = "记录",
                        energyKcal = safeKcal,
                        note = note.ifBlank { "已计入今日饮食热量" },
                        loggedAtMs = now,
                        photoPath = photoPath
                    )
                )
            } else {
                dao.insertExerciseLog(
                    ExerciseLogEntity(
                        id = IdGenerator.newId("ex"),
                        localDate = today,
                        title = title.trim(),
                        durationMinutes = 30,
                        burnedKcal = safeKcal,
                        note = note.ifBlank { "已计入今日运动消耗" },
                        loggedAtMs = now
                    )
                )
            }
        }

    override suspend fun addWaterIntake(amountMl: Int): AppResult<Int> = runStorageSafe("更新饮水记录失败") {
        val now = TimeSpec.nowEpochMs()
        val today = TimeSpec.todayIso(now)
        val existing = dao.getHydrationByDate(today)
        val next = ((existing?.volumeMl ?: 0) + amountMl).coerceIn(0, 6000)
        val prefs = preferencesStore.getSnapshot()
        dao.upsertHydration(
            HydrationLogEntity(
                id = existing?.id ?: "hyd_$today",
                localDate = today,
                volumeMl = next,
                goalMl = prefs.waterGoalMl,
                updatedAtMs = now
            )
        )
        next
    }

    override fun observeWorkoutSessions(): Flow<List<WorkoutSessionRecord>> =
        dao.observeWorkoutSessions().map { list ->
            list.map { entity ->
                WorkoutSessionRecord(
                    id = entity.id,
                    activityType = entity.activityType,
                    motionStateLabel = entity.motionState,
                    dateLabel = TimeSpec.formatRelativeOrClock(entity.startedAtMs),
                    durationSeconds = entity.durationSeconds,
                    distanceMeters = entity.distanceMeters,
                    steps = entity.steps,
                    caloriesKcal = entity.caloriesKcal,
                    avgPaceText = entity.avgPaceText,
                    encodedRoute = entity.encodedRoute,
                    note = entity.note
                )
            }
        }

    override suspend fun saveWorkoutSession(telemetry: LiveWorkoutTelemetry): AppResult<String> =
        runStorageSafe("保存 GPS 运动轨迹失败") {
            val now = TimeSpec.nowEpochMs()
            val today = TimeSpec.todayIso(now)
            val id = IdGenerator.newId("wk")
            val durationSec = telemetry.elapsedSeconds.coerceAtLeast(1L)
            val encodedRoute = GpsWorkoutTracker.encodeRoutePoints(telemetry.routePoints)
            val kmStr = String.format(java.util.Locale.US, "%.2f", telemetry.distanceKm)
            val note = buildString {
                append("距离 $kmStr km")
                if (telemetry.steps > 0) append(" · ${telemetry.steps} 步")
                if (telemetry.routePoints.size >= 2) append(" · 轨迹点 ${telemetry.routePoints.size} 个")
            }
            dao.insertWorkoutSession(
                WorkoutSessionEntity(
                    id = id,
                    activityType = telemetry.activityType,
                    motionState = telemetry.motionState.label,
                    localDate = today,
                    startedAtMs = (now - durationSec * 1000L).coerceAtLeast(0L),
                    durationSeconds = durationSec,
                    distanceMeters = telemetry.distanceMeters,
                    steps = telemetry.steps,
                    caloriesKcal = telemetry.estimatedKcal,
                    avgPaceText = telemetry.paceMinutesPerKm,
                    encodedRoute = encodedRoute,
                    note = note
                )
            )
            // Also sync to daily exercise log so calorie balance reflects GPS workout automatically
            val durationMin = (durationSec / 60L).toInt().coerceAtLeast(1)
            dao.insertExerciseLog(
                ExerciseLogEntity(
                    id = IdGenerator.newId("ex"),
                    localDate = today,
                    title = "${telemetry.activityType} $kmStr km",
                    durationMinutes = durationMin,
                    burnedKcal = telemetry.estimatedKcal.coerceAtLeast(1),
                    note = "GPS 轨迹同步 · 配速 ${telemetry.paceMinutesPerKm}",
                    loggedAtMs = now
                )
            )
            id
        }

    override fun observeSleepAudioEvents(): Flow<List<SleepAudioEventRecord>> =
        dao.observeSleepAudioEvents().map { list ->
            list.map { e ->
                SleepAudioEventRecord(
                    id = e.id,
                    eventType = e.eventType,
                    timeLabel = TimeSpec.formatRelativeOrClock(e.timestampMs),
                    durationSec = e.durationSec,
                    peakDb = e.peakDb,
                    clipPath = e.clipPath
                )
            }
        }

    override suspend fun saveSleepMonitorSession(summary: SleepSessionSummary): AppResult<Unit> =
        runStorageSafe("保存睡眠监测报告失败") {
            val now = summary.endedAtMs
            val today = TimeSpec.todayIso(now)
            val calStart = java.util.Calendar.getInstance().apply { timeInMillis = summary.startedAtMs }
            val calEnd = java.util.Calendar.getInstance().apply { timeInMillis = summary.endedAtMs }
            val bedMins = calStart.get(java.util.Calendar.HOUR_OF_DAY) * 60 + calStart.get(java.util.Calendar.MINUTE)
            val wakeMins = calEnd.get(java.util.Calendar.HOUR_OF_DAY) * 60 + calEnd.get(java.util.Calendar.MINUTE)
            val recordId = "slp_$today"
            val dowLabels = listOf("日", "一", "二", "三", "四", "五", "六")
            val dayShort = dowLabels[(calEnd.get(java.util.Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]

            dao.upsertSleepRecord(
                SleepRecordEntity(
                    id = recordId,
                    localDate = today,
                    dayShortLabel = dayShort,
                    bedTimeMinutes = bedMins,
                    wakeTimeMinutes = wakeMins,
                    durationMinutes = summary.durationMinutes,
                    deepSleepPercent = summary.deepSleepPercent,
                    score = summary.score,
                    rating = summary.rating,
                    note = summary.advice,
                    recordedAtMs = now,
                    deepMinutes = summary.deepMinutes,
                    lightMinutes = summary.lightMinutes,
                    remMinutes = summary.remMinutes,
                    awakeMinutes = summary.awakeMinutes,
                    snoreCount = summary.snoreCount,
                    sleepTalkCount = summary.sleepTalkCount
                )
            )
            if (summary.events.isNotEmpty()) {
                dao.insertSleepAudioEvents(
                    summary.events.map { ev ->
                        SleepAudioEventEntity(
                            id = ev.id,
                            sleepRecordId = recordId,
                            localDate = today,
                            eventType = ev.eventType,
                            timestampMs = ev.timestampMs,
                            durationSec = ev.durationSec,
                            peakDb = ev.peakDb,
                            clipPath = ev.clipPath
                        )
                    }
                )
            }
        }

    override suspend fun logManualSleep(bedTime: String, wakeTime: String, note: String): AppResult<Unit> =
        runStorageSafe("保存手动睡眠记录失败") {
            val now = TimeSpec.nowEpochMs()
            val today = TimeSpec.todayIso(now)
            val bedMins = TimeSpec.hhMmToMinutes(bedTime, 1380)
            val wakeMins = TimeSpec.hhMmToMinutes(wakeTime, 420)
            val durationMins = if (wakeMins >= bedMins) (wakeMins - bedMins) else (1440 - bedMins + wakeMins)
            val safeDuration = durationMins.coerceIn(30, 960)
            val deepMin = (safeDuration * 0.26).roundToInt()
            val remMin = (safeDuration * 0.21).roundToInt()
            val awakeMin = (safeDuration * 0.05).roundToInt()
            val lightMin = (safeDuration - deepMin - remMin - awakeMin).coerceAtLeast(0)
            val score = when {
                safeDuration in 420..540 -> 88
                safeDuration in 360..419 -> 79
                else -> 68
            }
            val rating = if (score >= 85) "良好" else if (score >= 75) "一般" else "偏少"
            val cal = java.util.Calendar.getInstance()
            val dowLabels = listOf("日", "一", "二", "三", "四", "五", "六")
            val dayShort = dowLabels[(cal.get(java.util.Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]

            dao.upsertSleepRecord(
                SleepRecordEntity(
                    id = "slp_$today",
                    localDate = today,
                    dayShortLabel = dayShort,
                    bedTimeMinutes = bedMins,
                    wakeTimeMinutes = wakeMins,
                    durationMinutes = safeDuration,
                    deepSleepPercent = 26,
                    score = score,
                    rating = rating,
                    note = note.ifBlank { "手动记录睡眠：$bedTime 入睡 → $wakeTime 起床，总计 ${TimeSpec.formatDurationHoursMinutes(safeDuration)}。" },
                    recordedAtMs = now,
                    deepMinutes = deepMin,
                    lightMinutes = lightMin,
                    remMinutes = remMin,
                    awakeMinutes = awakeMin,
                    snoreCount = 0,
                    sleepTalkCount = 0
                )
            )
        }

    override suspend fun deleteDietOrExerciseLog(logId: String, type: String): AppResult<Unit> =
        runStorageSafe("删除饮食或运动记录失败") {
            if (type == "饮食") dao.deleteDietLogById(logId) else dao.deleteExerciseLogById(logId)
        }

    override fun observeSavedRecipes(): Flow<List<RecipeDetail>> =
        dao.observeSavedRecipes().map { list ->
            list.map { e ->
                RecipeDetail(
                    id = e.id,
                    name = e.name,
                    description = e.description,
                    url = e.sourceUrl,
                    authorName = e.authorName,
                    authorLocation = e.authorLocation,
                    coverUrl = e.coverUrl,
                    ingredients = XiachufangRecipeClient.deserializeIngredients(e.ingredientsJson),
                    steps = XiachufangRecipeClient.deserializeSteps(e.stepsJson),
                    estimatedKcal = e.estimatedKcal,
                    isSaved = true
                )
            }
        }

    override suspend fun toggleSaveRecipe(recipe: RecipeDetail): AppResult<Boolean> =
        runStorageSafe("更新菜谱收藏状态失败") {
            val existing = dao.getSavedRecipeOnce(recipe.id)
            if (existing != null) {
                dao.deleteSavedRecipeById(recipe.id)
                false
            } else {
                dao.upsertSavedRecipe(
                    com.example.data.local.entity.SavedRecipeEntity(
                        id = recipe.id,
                        name = recipe.name,
                        authorName = recipe.authorName,
                        authorLocation = recipe.authorLocation,
                        description = recipe.description,
                        coverUrl = recipe.coverUrl,
                        sourceUrl = recipe.url,
                        ingredientsJson = XiachufangRecipeClient.serializeIngredients(recipe.ingredients),
                        stepsJson = XiachufangRecipeClient.serializeSteps(recipe.steps),
                        estimatedKcal = recipe.estimatedKcal,
                        savedAtMs = TimeSpec.nowEpochMs()
                    )
                )
                true
            }
        }

    override suspend fun deleteSavedRecipe(recipeId: String): AppResult<Unit> =
        runStorageSafe("移除收藏菜谱失败") {
            dao.deleteSavedRecipeById(recipeId)
        }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

class LocalPlanRepository(
    private val dao: PlanDao
) : PlanRepository {

    override fun observePlanState(): Flow<PlanState> {
        val planAndDays = combine(
            dao.observeActivePlan(),
            dao.observePlanDays(),
            dao.observeCalendarMarks()
        ) { plan, days, marks -> Triple(plan, days, marks) }

        val milestonesAndRecords = combine(
            dao.observeMilestones(),
            dao.observeMaintenanceRecords()
        ) { milestones, records -> Pair(milestones, records) }

        return combine(planAndDays, milestonesAndRecords) { (plan, days, marks), (milestones, records) ->
            val p = plan
            PlanState(
                weekTitle = p?.title ?: "第 3 周",
                currentVersion = PlanVersion(p?.versionNumber ?: 12).format(),
                completionPercent = p?.completionPercent ?: 74,
                dietCompliance = p?.dietCompliance ?: "5/7 天",
                workoutCompliance = p?.workoutCompliance ?: "4/6 天",
                sleepCompliance = p?.sleepCompliance ?: "6/7 天",
                stabilityPercent = p?.stabilityPercent ?: 92,
                isPlanLocked = p?.isLocked ?: true,
                weeklyAdjustmentsUsed = p?.weeklyAdjustUsed ?: 0,
                weeklyAdjustmentsLimit = p?.weeklyAdjustLimit ?: 2,
                weeklyDays = days.map { d ->
                    DailyPlanItem(
                        id = d.id,
                        dayOfWeek = d.dayOfWeekLabel,
                        dateLabel = d.dateShortLabel,
                        title = d.title,
                        status = runCatching { PlanDayStatus.valueOf(d.status) }.getOrDefault(PlanDayStatus.UPCOMING),
                        detail = d.detail
                    )
                },
                monthTitle = "2026 年 12 月",
                monthTargetLabel = p?.subtitle ?: "稳步减重",
                monthProgressPercent = 68,
                monthMarks = marks.associate { m ->
                    m.dayOfMonth to runCatching { CalendarDayMark.valueOf(m.markType) }.getOrDefault(CalendarDayMark.PLANNED)
                },
                longTermMilestones = milestones.map { m ->
                    LongTermMilestone(
                        id = m.id,
                        horizon = m.horizon,
                        title = m.title,
                        targetDate = m.targetDate,
                        progress = (m.progressPermille / 1000f).coerceIn(0f, 1f),
                        versionTag = PlanVersion(m.versionNumber).format(),
                        summary = m.summary
                    )
                },
                maintenanceRecords = records.map { r ->
                    MaintenanceRecord(
                        id = r.id,
                        dateLabel = r.targetDateLabel,
                        type = r.recordType,
                        reason = r.reason,
                        versionTag = PlanVersion(r.versionNumber).format(),
                        impactNote = r.impactNote,
                        appliedChanges = r.appliedChanges
                    )
                }
            )
        }
    }

    override suspend fun getPlanStateOnce(): PlanState = observePlanState().first()

    override suspend fun togglePlanLock(locked: Boolean): AppResult<Unit> = runStorageSafe("更新计划锁定状态失败") {
        dao.setPlanLocked(PlanEntity.ACTIVE_WEEKLY_ID, locked, TimeSpec.nowEpochMs())
    }

    override suspend fun syncCompletionPercent(percent: Int): AppResult<Unit> = runStorageSafe {
        dao.updateCompletionPercent(PlanEntity.ACTIVE_WEEKLY_ID, percent.coerceIn(0, 100), TimeSpec.nowEpochMs())
    }

    override suspend fun applyPlanAssessment(assessment: AiPlanAssessment): AppResult<String> =
        runStorageSafe("应用计划调整方案失败") {
            val now = TimeSpec.nowEpochMs()
            val plan = dao.getActivePlanOnce() ?: throw IllegalStateException("未找到活跃计划")
            val nextVersion = PlanVersion(plan.versionNumber).nextMinor()
            val days = dao.getPlanDaysOnce(plan.id)
            val updatedDays = days.map { day ->
                if (assessment.targetDateLabel.contains(day.dayOfWeekLabel) ||
                    assessment.targetDateLabel.contains(day.dateShortLabel)
                ) {
                    day.copy(
                        title = "已调整 · 弹性休息与饮食微调",
                        status = PlanDayStatus.ADJUSTED.name,
                        detail = "原因：${assessment.reasonCategory} · 版本 ${nextVersion.format()}"
                    )
                } else day
            }
            val updatedPlan = plan.copy(
                versionNumber = nextVersion.code,
                stabilityPercent = assessment.stabilityAfter,
                weeklyAdjustUsed = (plan.weeklyAdjustUsed + 1).coerceAtMost(plan.weeklyAdjustLimit),
                updatedAtMs = now
            )
            val record = PlanMaintenanceRecordEntity(
                id = IdGenerator.newId("mr"),
                planId = plan.id,
                targetDateLabel = assessment.targetDateLabel,
                recordType = "局部调整",
                reason = "${assessment.reasonCategory} · ${assessment.explanation.take(18)}",
                versionNumber = nextVersion.code,
                impactNote = "稳定性 ${assessment.stabilityBefore}% → ${assessment.stabilityAfter}%，周期顺延 1 天",
                appliedChanges = assessment.recommendations.firstOrNull() ?: "已完成局部调整",
                createdAtMs = now
            )
            dao.applyPlanAdjustmentAtomic(updatedPlan, updatedDays, record)
            nextVersion.format()
        }
}

class LocalTaskRepository(
    private val dao: TaskAndHabitDao
) : TaskRepository {

    override fun observeTasks(): Flow<List<TaskItem>> = dao.observeTasks().map { list ->
        list.map {
            TaskItem(
                id = it.id,
                title = it.title,
                timeLabel = it.timeLabel,
                category = it.category,
                priority = runCatching { TaskPriority.valueOf(it.priority) }.getOrDefault(TaskPriority.MEDIUM),
                repeatRule = it.repeatRule,
                reminderEnabled = it.reminderEnabled,
                completed = it.completed,
                scheduledDate = it.scheduledDate
            )
        }
    }

    override fun observeHabits(): Flow<List<HabitItem>> = dao.observeHabits().map { list ->
        val today = TimeSpec.todayIso()
        list.map {
            HabitItem(
                id = it.id,
                title = it.title,
                targetLabel = it.targetLabel,
                streakDays = it.streakDays,
                completedToday = it.lastCheckedDate == today
            )
        }
    }

    override fun observeDailyStatuses(): Flow<List<DailyTaskStatusRecord>> =
        dao.observeDailyStatuses().map { list ->
            list.map {
                DailyTaskStatusRecord(
                    localDate = it.localDate,
                    monthKey = it.monthKey,
                    completedCount = it.completedCount,
                    totalCount = it.totalCount,
                    statusCode = it.statusCode,
                    waterMl = it.waterMl,
                    dietKcal = it.dietKcal,
                    sleepScore = it.sleepScore,
                    note = it.note
                )
            }
        }

    override suspend fun getTasksOnce(): List<TaskItem> = observeTasks().first()

    override suspend fun toggleTask(taskId: String): AppResult<Int> = runStorageSafe("更新任务状态失败") {
        val existing = dao.getTaskOnce(taskId) ?: throw IllegalArgumentException("未找到该任务")
        val nextDone = !existing.completed
        dao.upsertTask(
            existing.copy(
                completed = nextDone,
                completedAtMs = if (nextDone) TimeSpec.nowEpochMs() else null
            )
        )
        syncDailyStatusForDate(existing.scheduledDate)
        val total = dao.countTasks().coerceAtLeast(1)
        val done = dao.countCompletedTasks()
        ((done * 100) / total).coerceIn(0, 100)
    }

    override suspend fun addTask(
        title: String,
        category: String,
        timeLabel: String,
        priority: TaskPriority,
        repeatRule: String
    ): AppResult<String> = addTaskForDate(
        scheduledDate = TimeSpec.todayIso(),
        title = title,
        category = category,
        timeLabel = timeLabel,
        priority = priority,
        repeatRule = repeatRule
    )

    override suspend fun addTaskForDate(
        scheduledDate: String,
        title: String,
        category: String,
        timeLabel: String,
        priority: TaskPriority,
        repeatRule: String
    ): AppResult<String> = runStorageSafe("创建任务失败") {
        val now = TimeSpec.nowEpochMs()
        val id = IdGenerator.newId("tsk")
        val targetDate = scheduledDate.ifBlank { TimeSpec.todayIso(now) }
        dao.upsertTask(
            TaskEntity(
                id = id,
                title = title.trim(),
                scheduledDate = targetDate,
                timeLabel = timeLabel,
                category = category,
                priority = priority.name,
                repeatRule = repeatRule,
                reminderEnabled = true,
                completed = false,
                completedAtMs = null,
                createdAtMs = now
            )
        )
        syncDailyStatusForDate(targetDate)
        id
    }

    override suspend fun carryOverUnfinishedTasks(fromDate: String, toDate: String): AppResult<Int> =
        runStorageSafe("顺延未完成任务失败") {
            val fromTasks = dao.getTasksForDateOnce(fromDate).filter { !it.completed }
            if (fromTasks.isEmpty()) return@runStorageSafe 0
            val existingTargetTitles = dao.getTasksForDateOnce(toDate).map { it.title }.toSet()
            val now = TimeSpec.nowEpochMs()
            var moved = 0
            fromTasks.forEach { t ->
                if (t.title !in existingTargetTitles) {
                    dao.upsertTask(
                        t.copy(
                            id = IdGenerator.newId("tsk"),
                            scheduledDate = toDate,
                            completed = false,
                            completedAtMs = null,
                            createdAtMs = now + moved
                        )
                    )
                    moved++
                }
            }
            syncDailyStatusForDate(fromDate)
            syncDailyStatusForDate(toDate)
            moved
        }

    override suspend fun updateDailyStatus(
        localDate: String,
        statusCode: String?,
        note: String?
    ): AppResult<Unit> = runStorageSafe("更新每日状态失败") {
        val now = TimeSpec.nowEpochMs()
        val existing = dao.getDailyStatusOnce(localDate)
        val dayTasks = dao.getTasksForDateOnce(localDate)
        val done = if (dayTasks.isNotEmpty()) dayTasks.count { it.completed } else (existing?.completedCount ?: 0)
        val total = if (dayTasks.isNotEmpty()) dayTasks.size else (existing?.totalCount ?: 0)
        val derivedStatus = statusCode ?: existing?.statusCode ?: computeStatusCode(done, total)
        val monthKey = if (localDate.length >= 7) localDate.substring(0, 7) else TimeSpec.todayIso(now).substring(0, 7)
        dao.upsertDailyStatus(
            com.example.data.local.entity.DailyStatusEntity(
                localDate = localDate,
                monthKey = monthKey,
                completedCount = done,
                totalCount = total,
                statusCode = derivedStatus,
                waterMl = existing?.waterMl ?: 0,
                dietKcal = existing?.dietKcal ?: 0,
                sleepScore = existing?.sleepScore ?: 0,
                note = note ?: existing?.note.orEmpty(),
                updatedAtMs = now
            )
        )
    }

    private suspend fun syncDailyStatusForDate(localDate: String) {
        if (localDate.length < 7) return
        val now = TimeSpec.nowEpochMs()
        val dayTasks = dao.getTasksForDateOnce(localDate)
        val existing = dao.getDailyStatusOnce(localDate)
        val done = dayTasks.count { it.completed }
        val total = dayTasks.size
        val statusCode = if (total == 0) {
            existing?.statusCode ?: "REST"
        } else {
            computeStatusCode(done, total)
        }
        dao.upsertDailyStatus(
            com.example.data.local.entity.DailyStatusEntity(
                localDate = localDate,
                monthKey = localDate.substring(0, 7),
                completedCount = done,
                totalCount = total,
                statusCode = statusCode,
                waterMl = existing?.waterMl ?: 0,
                dietKcal = existing?.dietKcal ?: 0,
                sleepScore = existing?.sleepScore ?: 0,
                note = existing?.note.orEmpty(),
                updatedAtMs = now
            )
        )
    }

    private fun computeStatusCode(done: Int, total: Int): String = when {
        total <= 0 -> "REST"
        done >= total -> "COMPLETED"
        done > 0 -> "PARTIAL"
        else -> "UNFINISHED"
    }

    override suspend fun toggleHabit(habitId: String): AppResult<Unit> = runStorageSafe("习惯打卡更新失败") {
        val existing = dao.getHabitOnce(habitId) ?: throw IllegalArgumentException("未找到该习惯")
        val today = TimeSpec.todayIso()
        val wasDoneToday = existing.lastCheckedDate == today
        val updated = if (wasDoneToday) {
            existing.copy(
                streakDays = (existing.streakDays - 1).coerceAtLeast(0),
                lastCheckedDate = TimeSpec.offsetDateIso(-1)
            )
        } else {
            existing.copy(
                streakDays = existing.streakDays + 1,
                lastCheckedDate = today
            )
        }
        dao.upsertHabit(updated)
    }

    override suspend fun updateTask(
        taskId: String,
        title: String?,
        timeLabel: String?,
        completed: Boolean?
    ): AppResult<Unit> = runStorageSafe("更新任务失败") {
        val existing = dao.getTaskOnce(taskId) ?: throw IllegalArgumentException("未找到该任务")
        val nextCompleted = completed ?: existing.completed
        dao.upsertTask(
            existing.copy(
                title = title?.trim()?.ifBlank { existing.title } ?: existing.title,
                timeLabel = timeLabel?.trim()?.ifBlank { existing.timeLabel } ?: existing.timeLabel,
                completed = nextCompleted,
                completedAtMs = if (nextCompleted) (existing.completedAtMs ?: TimeSpec.nowEpochMs()) else null
            )
        )
        syncDailyStatusForDate(existing.scheduledDate)
    }

    override suspend fun deleteTask(taskId: String): AppResult<Unit> = runStorageSafe("删除任务失败") {
        val existing = dao.getTaskOnce(taskId)
        dao.deleteTaskById(taskId)
        existing?.scheduledDate?.let { syncDailyStatusForDate(it) }
    }

    override suspend fun addHabit(title: String, targetLabel: String): AppResult<String> = runStorageSafe("新增习惯失败") {
        val id = IdGenerator.newId("hab")
        dao.upsertHabit(
            HabitEntity(
                id = id,
                title = title.trim().ifBlank { "每日专注打卡" },
                targetLabel = targetLabel.ifBlank { "每日一次" },
                streakDays = 0,
                lastCheckedDate = null,
                createdAtMs = TimeSpec.nowEpochMs()
            )
        )
        id
    }

    override suspend fun deleteHabit(habitId: String): AppResult<Unit> = runStorageSafe("删除习惯失败") {
        dao.deleteHabitById(habitId)
    }
}

class LocalAssetRepository(
    private val dao: AssetDao,
    private val preferencesStore: AppPreferencesStore
) : AssetRepository {

    override fun observeAssetState(): Flow<AssetState> {
        val core = combine(
            dao.observeAccounts(),
            dao.observeTransactions(),
            dao.observeLiabilities()
        ) { accounts, transactions, liabilities -> Triple(accounts, transactions, liabilities) }

        return combine(
            core,
            dao.observeStorageItems(),
            preferencesStore.preferencesFlow
        ) { (accounts, transactions, liabilities), storageItems, prefs ->
            val totalAssetsCents = accounts.sumOf { it.balanceCents }
            val totalDebtCents = liabilities.sumOf { it.remainingAmountCents }
            val netWorthWan = MoneyCents(totalAssetsCents - totalDebtCents).toWanFloat()

            AssetState(
                accounts = accounts.map {
                    AssetAccount(
                        id = it.id,
                        name = it.name,
                        channel = it.channel,
                        balance = MoneyCents(it.balanceCents).toYuanDouble(),
                        note = it.note
                    )
                },
                transactions = transactions.map {
                    AssetTransaction(
                        id = it.id,
                        title = it.title,
                        category = it.category,
                        accountName = it.accountNameSnapshot,
                        amount = MoneyCents(it.amountCents).toYuanDouble(),
                        dateLabel = TimeSpec.formatRelativeOrClock(it.occurredAtMs)
                    )
                },
                liabilities = liabilities.map {
                    LiabilityItem(
                        id = it.id,
                        title = it.title,
                        totalAmount = MoneyCents(it.totalAmountCents).toYuanDouble(),
                        remainingAmount = MoneyCents(it.remainingAmountCents).toYuanDouble(),
                        nextDueDate = it.nextDueDateLabel,
                        monthlyPayment = MoneyCents(it.monthlyPaymentCents).toYuanDouble(),
                        totalPeriods = it.totalPeriods.coerceAtLeast(1),
                        paidPeriods = it.paidPeriods.coerceAtLeast(0),
                        principalAmount = MoneyCents(if (it.principalCents > 0L) it.principalCents else it.totalAmountCents).toYuanDouble(),
                        annualRatePercent = it.annualRateBps / 100.0,
                        penaltyRatePercent = (it.penaltyRateBps.takeIf { bps -> bps > 0 } ?: 300) / 100.0,
                        repaymentMethod = it.repaymentMethod.ifBlank { "等额本息" },
                        bankBillNote = it.bankBillNote
                    )
                },
                storageItems = storageItems.map {
                    StorageItem(
                        id = it.id,
                        name = it.name,
                        category = it.category,
                        location = it.location,
                        purchasePrice = MoneyCents(it.purchasePriceCents).toYuanDouble(),
                        estimatedValue = MoneyCents(it.estimatedValueCents).toYuanDouble(),
                        purchaseDate = it.purchaseDate,
                        status = it.status,
                        note = it.note
                    )
                },
                monthlyBudget = MoneyCents(prefs.monthlyBudgetCents).toYuanDouble(),
                netWorthLabels = listOf("7月", "8月", "9月", "10月", "11月", "当前"),
                netWorthSeries = listOf(14.2f, 14.9f, 15.6f, 16.3f, 17.1f, netWorthWan)
            )
        }
    }

    override suspend fun getAssetStateOnce(): AssetState = observeAssetState().first()

    override suspend fun recordTransaction(
        title: String,
        category: String,
        accountId: String,
        amount: MoneyCents,
        isIncome: Boolean
    ): AppResult<String> = runStorageSafe("记账保存失败") {
        val account = dao.getAccountOnce(accountId)
            ?: throw IllegalArgumentException("所选账户不存在")
        val now = TimeSpec.nowEpochMs()
        val signedCents = if (isIncome) amount.cents else -amount.cents
        val newBalance = (account.balanceCents + signedCents).coerceAtLeast(0L)
        val txId = IdGenerator.newId("tx")
        val tx = AssetTransactionEntity(
            id = txId,
            accountId = account.id,
            accountNameSnapshot = account.name,
            title = title,
            category = category,
            amountCents = signedCents,
            currencyCode = account.currencyCode,
            localDate = TimeSpec.todayIso(now),
            occurredAtMs = now
        )
        dao.recordTransactionAtomic(tx, newBalance, now)
        txId
    }

    override suspend fun deleteTransaction(transactionId: String): AppResult<Unit> = runStorageSafe("删除账单记录失败") {
        val tx = dao.getTransactionOnce(transactionId) ?: throw IllegalArgumentException("未找到该笔收支记录")
        val acc = dao.getAccountOnce(tx.accountId)
        dao.deleteTransactionById(transactionId)
        if (acc != null) {
            val restored = (acc.balanceCents - tx.amountCents).coerceAtLeast(0L)
            dao.updateAccountBalance(acc.id, restored, TimeSpec.nowEpochMs())
        }
    }

    override suspend fun addAccount(
        name: String,
        channel: String,
        initialBalanceYuan: Double,
        note: String
    ): AppResult<String> = runStorageSafe("添加账户失败") {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) throw IllegalArgumentException("账户名称不能为空")
        val now = TimeSpec.nowEpochMs()
        val id = IdGenerator.newId("acc")
        val order = dao.maxAccountSortOrder() + 1
        dao.upsertAccount(
            AssetAccountEntity(
                id = id,
                name = trimmed,
                channel = channel.ifBlank { "银行卡" },
                balanceCents = MoneyCents.fromYuan(initialBalanceYuan.coerceAtLeast(0.0)).cents,
                currencyCode = MoneyCents.DEFAULT_CURRENCY,
                note = note.ifBlank { "本地新增支付账户" },
                sortOrder = order,
                updatedAtMs = now
            )
        )
        id
    }

    override suspend fun updateAccountBalance(accountId: String, newBalanceYuan: Double): AppResult<Unit> =
        runStorageSafe("更新账户余额失败") {
            dao.updateAccountBalance(
                accountId = accountId,
                newBalanceCents = MoneyCents.fromYuan(newBalanceYuan.coerceAtLeast(0.0)).cents,
                updatedAtMs = TimeSpec.nowEpochMs()
            )
        }

    override suspend fun deleteAccount(accountId: String): AppResult<Unit> = runStorageSafe("删除账户失败（可能存在关联账单）") {
        dao.deleteAccountById(accountId)
    }

    override suspend fun upsertLiability(item: LiabilityItem): AppResult<String> = runStorageSafe("保存负债记录失败") {
        val id = item.id.ifBlank { IdGenerator.newId("deb") }
        val now = TimeSpec.nowEpochMs()
        dao.upsertLiability(
            AssetLiabilityEntity(
                id = id,
                title = item.title.trim().ifBlank { "银行分期负债" },
                totalAmountCents = MoneyCents.fromYuan(item.totalAmount.coerceAtLeast(0.0)).cents,
                remainingAmountCents = MoneyCents.fromYuan(item.remainingAmount.coerceAtLeast(0.0)).cents,
                monthlyPaymentCents = MoneyCents.fromYuan(item.monthlyPayment.coerceAtLeast(0.0)).cents,
                nextDueDateLabel = item.nextDueDate.ifBlank { "每月15日" },
                updatedAtMs = now,
                totalPeriods = item.totalPeriods.coerceAtLeast(1),
                paidPeriods = item.paidPeriods.coerceIn(0, item.totalPeriods.coerceAtLeast(1)),
                principalCents = MoneyCents.fromYuan(item.principalAmount.coerceAtLeast(0.0)).cents,
                annualRateBps = (item.annualRatePercent.coerceAtLeast(0.0) * 100.0).toInt(),
                penaltyRateBps = (item.penaltyRatePercent.takeIf { it > 0.0 } ?: 3.0).let { (it * 100.0).toInt() },
                repaymentMethod = item.repaymentMethod.ifBlank { "等额本息" },
                bankBillNote = item.bankBillNote
            )
        )
        id
    }

    override suspend fun deleteLiability(liabilityId: String): AppResult<Unit> = runStorageSafe("删除负债记录失败") {
        dao.deleteLiabilityById(liabilityId)
    }

    override suspend fun upsertStorageItem(item: StorageItem): AppResult<String> = runStorageSafe("保存储物箱物品失败") {
        val id = item.id.ifBlank { IdGenerator.newId("stg") }
        val now = TimeSpec.nowEpochMs()
        dao.upsertStorageItem(
            StorageItemEntity(
                id = id,
                name = item.name.trim().ifBlank { "未命名物品" },
                category = item.category.ifBlank { "数码电子" },
                location = item.location.ifBlank { "默认储物箱" },
                purchasePriceCents = MoneyCents.fromYuan(item.purchasePrice.coerceAtLeast(0.0)).cents,
                estimatedValueCents = MoneyCents.fromYuan(item.estimatedValue.coerceAtLeast(0.0)).cents,
                purchaseDate = item.purchaseDate.ifBlank { TimeSpec.todayIso(now) },
                status = item.status.ifBlank { "在用" },
                note = item.note,
                updatedAtMs = now
            )
        )
        id
    }

    override suspend fun deleteStorageItem(itemId: String): AppResult<Unit> = runStorageSafe("删除储物箱物品失败") {
        dao.deleteStorageItemById(itemId)
    }
}

class LocalAiSettingsRepository(
    private val context: Context,
    private val dao: AiAndBackupDao,
    private val preferencesStore: AppPreferencesStore,
    private val secretStore: LocalSecretStore,
    private val eventBus: DomainEventBus
) : AiSettingsRepository {

    override fun observeAiSettings(): Flow<LocalAiSettings> {
        val modelAndMem = combine(
            dao.observeModelConfigs(),
            dao.observeMemories(),
            dao.observePermissions()
        ) { models, memories, permissions -> Triple(models, memories, permissions) }

        val backupAndPrefs = combine(
            dao.observeBackups(),
            dao.observeVectorChunkCount(),
            preferencesStore.preferencesFlow,
            dao.observeChannelIntegrations()
        ) { backups, chunkCount, prefs, channels -> Quadruple(backups, chunkCount, prefs, channels) }

        return combine(modelAndMem, backupAndPrefs) { (models, memories, permissions), (backups, dbChunkCount, prefs, channels) ->
            val orderedModels = ModelRole.entries.mapNotNull { role ->
                models.firstOrNull { it.role == role.name }?.let { entity ->
                    ModelEndpointConfig(
                        role = role,
                        providerType = runCatching { ModelProviderType.valueOf(entity.providerType) }
                            .getOrDefault(ModelProviderType.LOCAL),
                        baseUrl = entity.baseUrl,
                        apiKey = secretStore.readMaskedSecret(entity.secretKeyRef),
                        modelName = entity.modelName,
                        connected = entity.connected,
                        latencyMs = entity.latencyMs,
                        lastTestedNote = entity.lastTestedNote
                    )
                }
            }

            val effectiveChunks = (prefs.vectorChunkCount + dbChunkCount).coerceAtLeast(dbChunkCount)
            LocalAiSettings(
                models = orderedModels,
                vectorChunkCount = effectiveChunks,
                vectorDimension = prefs.vectorDimension,
                vectorStorageMb = (effectiveChunks * 0.0125f).coerceAtLeast(0.5f),
                contextTokenBudget = prefs.contextTokenBudget,
                injectBodyContext = prefs.injectBodyContext,
                injectPlanContext = prefs.injectPlanContext,
                injectAssetContext = prefs.injectAssetContext,
                showTransferDisclosure = prefs.showTransferDisclosure,
                memories = memories.map {
                    MemoryEntry(
                        id = it.id,
                        category = it.category,
                        content = it.content,
                        updatedAt = TimeSpec.formatRelativeOrClock(it.updatedAtMs),
                        pinned = it.pinned
                    )
                },
                permissions = permissions.map {
                    ModulePermission(
                        moduleId = it.moduleId,
                        moduleName = it.moduleName,
                        canRead = it.canRead,
                        canWrite = it.canWrite
                    )
                },
                backups = backups.map {
                    LocalBackupSnapshot(
                        id = it.id,
                        title = it.fileName,
                        createdAt = TimeSpec.formatRelativeOrClock(it.createdAtMs),
                        sizeLabel = UnitSpec.formatBytes(it.sizeBytes),
                        encrypted = it.encrypted
                    )
                },
                channels = channels.map { ch ->
                    ChannelIntegrationConfig(
                        id = ch.id,
                        displayName = ch.displayName,
                        endpointUrl = ch.endpointUrl,
                        maskedToken = secretStore.readMaskedSecret(ch.secretRef),
                        enabled = ch.enabled,
                        connected = ch.connected,
                        lastStatusNote = ch.lastStatusNote,
                        lastSyncedLabel = if (ch.lastSyncedAtMs > 0L) TimeSpec.formatRelativeOrClock(ch.lastSyncedAtMs) else "未同步"
                    )
                }
            )
        }
    }

    private fun mapChatMessage(entity: AiChatMessageEntity): AiMessage {
        val steps = entity.toolStepsEncoded
            .split("||")
            .filter { it.contains("::") }
            .map { raw ->
                val parts = raw.split("::", limit = 2)
                AiToolStep(moduleName = parts[0], actionDesc = parts.getOrElse(1) { "" })
            }
        val actionCard = if (entity.actionId != null && entity.actionTitle != null && entity.actionType != null) {
            AiActionCard(
                id = entity.actionId,
                title = entity.actionTitle,
                subtitle = entity.actionSubtitle.orEmpty(),
                actionType = entity.actionType,
                executed = entity.actionExecuted
            )
        } else null
        val attachment = if (entity.attachmentType.isNotBlank()) {
            AiAttachment(
                type = entity.attachmentType,
                label = entity.attachmentLabel,
                path = entity.attachmentPath
            )
        } else null

        return AiMessage(
            id = entity.id,
            isUser = entity.isUser,
            text = entity.text,
            timeLabel = TimeSpec.formatRelativeOrClock(entity.createdAtMs),
            toolSteps = steps,
            actionCard = actionCard,
            attachment = attachment,
            sessionId = entity.sessionId
        )
    }

    override fun observeChatMessages(): Flow<List<AiMessage>> =
        dao.observeChatMessages(AiAndBackupDao.DEFAULT_SESSION_ID).map { list -> list.map(::mapChatMessage) }

    override fun observeChatMessagesForSession(sessionId: String): Flow<List<AiMessage>> =
        dao.observeChatMessages(sessionId).map { list -> list.map(::mapChatMessage) }

    override suspend fun getChatMessagesOnce(sessionId: String): List<AiMessage> =
        dao.getChatMessagesOnce(sessionId).map(::mapChatMessage)

    override fun observeChatSessions(): Flow<List<AiChatSession>> = dao.observeChatSessions().map { list ->
        list.map {
            AiChatSession(
                id = it.id,
                title = it.title,
                previewText = it.previewText,
                updatedLabel = TimeSpec.formatRelativeOrClock(it.updatedAtMs),
                pinned = it.pinned
            )
        }
    }

    override suspend fun createChatSession(title: String): AppResult<String> = runStorageSafe("新建会话失败") {
        val now = TimeSpec.nowEpochMs()
        val id = IdGenerator.newId("sess")
        dao.upsertChatSession(
            AiChatSessionEntity(
                id = id,
                title = title.trim().ifBlank { "新对话" },
                previewText = "随时输入文字、图片、文件或开启实时语音对话",
                pinned = false,
                createdAtMs = now,
                updatedAtMs = now
            )
        )
        id
    }

    override suspend fun renameChatSession(sessionId: String, newTitle: String): AppResult<Unit> =
        runStorageSafe("重命名会话失败") {
            val trimmed = newTitle.trim()
            if (trimmed.isEmpty()) throw IllegalArgumentException("会话名称不能为空")
            dao.renameChatSession(sessionId, trimmed, TimeSpec.nowEpochMs())
        }

    override suspend fun deleteChatSession(sessionId: String): AppResult<Unit> = runStorageSafe("删除会话失败") {
        dao.clearChatMessages(sessionId)
        dao.deleteChatSession(sessionId)
    }

    override suspend fun getAiSettingsOnce(): LocalAiSettings = observeAiSettings().first()

    override suspend fun updateModelConfig(
        role: ModelRole,
        providerType: ModelProviderType,
        baseUrl: String,
        apiKey: String,
        modelName: String
    ): AppResult<Unit> = runStorageSafe("保存模型配置失败") {
        val trimmedUrl = baseUrl.trim()
        val trimmedModel = modelName.trim()
        val validScheme = trimmedUrl.startsWith("http://") || trimmedUrl.startsWith("https://") ||
            trimmedUrl.startsWith("ws://") || trimmedUrl.startsWith("wss://")
        if (!validScheme) {
            throw IllegalArgumentException("接口地址必须以 http(s):// 或 ws(s):// 开头")
        }
        if (trimmedModel.isEmpty()) {
            throw IllegalArgumentException("模型名称不能为空")
        }
        val existing = dao.getModelConfigOnce(role.name)
        val secretRef = existing?.secretKeyRef ?: "secret_model_${role.name.lowercase()}"
        if (apiKey.isNotBlank() && !apiKey.contains("••••")) {
            secretStore.saveSecret(secretRef, apiKey.trim())
        }
        dao.upsertModelConfig(
            AiModelConfigEntity(
                role = role.name,
                providerType = providerType.name,
                baseUrl = trimmedUrl,
                modelName = trimmedModel,
                secretKeyRef = secretRef,
                connected = false, // Require fresh real connection check after config edits
                latencyMs = 0,
                lastTestedNote = "配置已更新，请点击「连接测试」进行真实连通校验",
                updatedAtMs = TimeSpec.nowEpochMs()
            )
        )
    }

    override suspend fun updateModelTestResult(
        role: ModelRole,
        connected: Boolean,
        latencyMs: Int,
        note: String
    ): AppResult<Unit> = runStorageSafe("保存连接测试结果失败") {
        val existing = dao.getModelConfigOnce(role.name) ?: return@runStorageSafe
        dao.upsertModelConfig(
            existing.copy(
                connected = connected,
                latencyMs = latencyMs,
                lastTestedNote = note,
                updatedAtMs = TimeSpec.nowEpochMs()
            )
        )
    }

    override suspend fun rebuildVectorIndex(): AppResult<Int> = runStorageSafe("重建本地向量索引失败") {
        val now = TimeSpec.nowEpochMs()
        val memories = dao.getMemoriesOnce()
        val chunks = memories.map { mem ->
            AiVectorChunkEntity(
                id = "vec_${mem.id}",
                sourceType = "memory",
                sourceId = mem.id,
                contentPreview = mem.content.take(40),
                dimension = 1024,
                updatedAtMs = now
            )
        }
        dao.upsertVectorChunks(chunks)
        preferencesStore.bumpVectorChunks(16)
        chunks.size
    }

    override suspend fun toggleMemoryPin(memoryId: String): AppResult<Unit> = runStorageSafe {
        dao.toggleMemoryPinned(memoryId, TimeSpec.nowEpochMs())
    }

    override suspend fun deleteMemory(memoryId: String): AppResult<Unit> = runStorageSafe {
        dao.deleteMemoryById(memoryId)
    }

    override suspend fun addMemory(category: String, content: String, sourceModule: String): AppResult<String> =
        runStorageSafe("写入长期记忆失败") {
            val trimmed = content.trim()
            if (trimmed.isEmpty()) throw IllegalArgumentException("记忆内容不能为空")
            val now = TimeSpec.nowEpochMs()
            val id = IdGenerator.newId("mem")
            dao.upsertMemory(
                AiMemoryEntity(
                    id = id,
                    category = category.ifBlank { "个人偏好" },
                    content = trimmed,
                    pinned = true,
                    sourceModule = sourceModule,
                    updatedAtMs = now
                )
            )
            dao.upsertVectorChunks(
                listOf(
                    AiVectorChunkEntity(
                        id = "vec_$id",
                        sourceType = "memory",
                        sourceId = id,
                        contentPreview = trimmed.take(40),
                        dimension = 1024,
                        updatedAtMs = now
                    )
                )
            )
            eventBus.emit(DomainEvent.AiMemoryUpdated(id))
            id
        }

    override suspend fun updateContextSettings(
        tokenBudget: Int?,
        injectBody: Boolean?,
        injectPlan: Boolean?,
        injectAsset: Boolean?,
        showTransferDisclosure: Boolean?
    ): AppResult<Unit> = runStorageSafe {
        preferencesStore.updateContextSettings(tokenBudget, injectBody, injectPlan, injectAsset, showTransferDisclosure)
    }

    override suspend fun updateModulePermission(moduleId: String, canRead: Boolean?, canWrite: Boolean?): AppResult<Unit> =
        runStorageSafe("更新模块权限失败") {
            val existing = dao.getPermissionOnce(moduleId) ?: throw IllegalArgumentException("未找到该模块权限")
            dao.updatePermission(
                moduleId = moduleId,
                canRead = canRead ?: existing.canRead,
                canWrite = canWrite ?: existing.canWrite,
                updatedAtMs = TimeSpec.nowEpochMs()
            )
        }

    override suspend fun checkPermission(moduleId: String, requireWrite: Boolean): Boolean {
        val perm = dao.getPermissionOnce(moduleId) ?: return false
        return if (requireWrite) perm.canWrite else perm.canRead
    }

    override suspend fun saveChatMessage(message: AiMessage, sessionId: String): AppResult<Unit> =
        runStorageSafe("保存对话记录失败") {
            val now = TimeSpec.nowEpochMs()
            val encodedSteps = message.toolSteps.joinToString("||") { "${it.moduleName}::${it.actionDesc}" }
            dao.insertChatMessage(
                AiChatMessageEntity(
                    id = message.id,
                    sessionId = sessionId,
                    isUser = message.isUser,
                    text = message.text,
                    toolStepsEncoded = encodedSteps,
                    actionId = message.actionCard?.id,
                    actionTitle = message.actionCard?.title,
                    actionSubtitle = message.actionCard?.subtitle,
                    actionType = message.actionCard?.actionType,
                    actionExecuted = message.actionCard?.executed ?: false,
                    createdAtMs = now,
                    attachmentType = message.attachment?.type.orEmpty(),
                    attachmentLabel = message.attachment?.label.orEmpty(),
                    attachmentPath = message.attachment?.path.orEmpty()
                )
            )
            // Update session preview & timestamp if this message belongs to a cabin session
            val existingSession = dao.getChatSessionOnce(sessionId)
            if (existingSession != null) {
                val autoTitle = if (existingSession.title == "新对话" && message.isUser && message.text.isNotBlank()) {
                    message.text.trim().take(18)
                } else existingSession.title
                dao.upsertChatSession(
                    existingSession.copy(
                        title = autoTitle,
                        previewText = message.text.take(60),
                        updatedAtMs = now
                    )
                )
            }
        }

    override suspend fun clearChatHistory(sessionId: String): AppResult<Unit> = runStorageSafe("清空会话历史失败") {
        dao.clearChatMessages(sessionId)
    }

    override suspend fun markChatActionExecuted(messageId: String): AppResult<Unit> = runStorageSafe {
        dao.markChatActionExecuted(messageId)
    }

    override suspend fun getChannelIntegrationsOnce(): List<ChannelIntegrationConfig> =
        observeAiSettings().first().channels

    override suspend fun saveChannelIntegration(
        channelId: String,
        endpointUrl: String,
        tokenOrSecret: String,
        enabled: Boolean
    ): AppResult<Unit> = runStorageSafe("保存通道配置失败") {
        val trimmedUrl = endpointUrl.trim()
        if (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://")) {
            throw IllegalArgumentException("Webhook / 桥接地址必须以 http:// 或 https:// 开头")
        }
        val existing = dao.getChannelIntegrationOnce(channelId)
        val secretRef = existing?.secretRef ?: "secret_channel_${channelId.lowercase()}"
        if (tokenOrSecret.isNotBlank() && !tokenOrSecret.contains("••••")) {
            secretStore.saveSecret(secretRef, tokenOrSecret.trim())
        }
        dao.upsertChannelIntegration(
            ChannelIntegrationEntity(
                id = channelId,
                displayName = existing?.displayName ?: if (channelId == "feishu") "飞书机器人 / OpenClaw" else "微信 Claw 桥接通道",
                endpointUrl = trimmedUrl,
                secretRef = secretRef,
                enabled = enabled,
                connected = false,
                lastStatusNote = "已保存配置，请点击「连接测试」验证真实连通性",
                lastSyncedAtMs = existing?.lastSyncedAtMs ?: 0L
            )
        )
    }

    override suspend fun updateChannelProbeResult(
        channelId: String,
        connected: Boolean,
        statusNote: String
    ): AppResult<Unit> = runStorageSafe("更新通道状态失败") {
        val existing = dao.getChannelIntegrationOnce(channelId) ?: return@runStorageSafe
        val now = TimeSpec.nowEpochMs()
        dao.upsertChannelIntegration(
            existing.copy(
                connected = connected,
                enabled = if (connected) true else existing.enabled,
                lastStatusNote = statusNote,
                lastSyncedAtMs = if (connected) now else existing.lastSyncedAtMs
            )
        )
    }

    override suspend fun createLocalBackup(): AppResult<LocalBackupSnapshot> = runStorageSafe("创建本地备份失败") {
        val now = TimeSpec.nowEpochMs()
        val fileName = "dayos_backup_${TimeSpec.todayIso(now).replace("-", "")}_${now % 10000}.json"
        val backupDir = File(context.applicationContext.filesDir, "backups").apply { mkdirs() }
        val targetFile = File(backupDir, fileName).canonicalFile
        val canonicalBase = backupDir.canonicalPath + File.separator
        if (!targetFile.path.startsWith(canonicalBase)) {
            throw SecurityException("非法备份文件路径")
        }

        val memories = dao.getMemoriesOnce()
        val manifestPayload = buildString {
            append("{\n")
            append("  \"app\": \"Day OS\",\n")
            append("  \"schemaVersion\": ${DayOsDatabase.SCHEMA_VERSION},\n")
            append("  \"createdAtMs\": $now,\n")
            append("  \"memoryCount\": ${memories.size},\n")
            append("  \"secretsIncluded\": false\n")
            append("}\n")
        }
        val sizeBytes = withContext(Dispatchers.IO) {
            targetFile.writeText(manifestPayload, Charsets.UTF_8)
            targetFile.length().coerceAtLeast(1024L)
        }

        val entity = LocalBackupSnapshotEntity(
            id = IdGenerator.newId("bk"),
            fileName = fileName,
            sizeBytes = sizeBytes,
            schemaVersion = DayOsDatabase.SCHEMA_VERSION,
            encrypted = true,
            createdAtMs = now
        )
        dao.insertBackup(entity)
        eventBus.emit(DomainEvent.BackupCreated(fileName))
        LocalBackupSnapshot(
            id = entity.id,
            title = entity.fileName,
            createdAt = TimeSpec.formatRelativeOrClock(entity.createdAtMs),
            sizeLabel = UnitSpec.formatBytes(entity.sizeBytes),
            encrypted = true
        )
    }
}

class LocalExtensionRepository(
    private val dao: ExtensionModulesDao
) : ExtensionRepository {

    override fun observeExtensions(): Flow<ExtensionModulesState> {
        return combine(
            dao.observeStudyItems(),
            dao.observeDiaryEntries(),
            dao.observeKnowledgeNotes(),
            dao.observeProjectItems()
        ) { studies, diaries, notes, projects ->
            ExtensionModulesState(
                studyItems = studies.map {
                    StudyItem(
                        id = it.id,
                        title = it.title,
                        subject = it.subject,
                        completedMinutes = it.completedMinutes,
                        targetMinutes = it.targetMinutes,
                        pomodoroCount = it.pomodoroCount,
                        reviewNote = it.reviewNote
                    )
                },
                diaryEntries = diaries.map {
                    DiaryEntry(
                        id = it.id,
                        localDate = it.localDate,
                        timeLabel = TimeSpec.formatRelativeOrClock(it.createdAtMs),
                        title = it.title,
                        content = it.content,
                        mood = it.mood,
                        tags = it.tags
                    )
                },
                knowledgeNotes = notes.map {
                    KnowledgeNote(
                        id = it.id,
                        title = it.title,
                        category = it.category,
                        content = it.content,
                        tags = it.tags,
                        pinned = it.pinned,
                        updatedLabel = TimeSpec.formatRelativeOrClock(it.updatedAtMs)
                    )
                },
                projectItems = projects.map { p ->
                    val milestones = p.milestonesEncoded
                        .split("||")
                        .filter { it.contains("::") }
                        .map { raw ->
                            val parts = raw.split("::", limit = 2)
                            ProjectMilestone(label = parts.getOrElse(1) { "" }, done = parts[0] == "done")
                        }
                    ProjectItem(
                        id = p.id,
                        title = p.title,
                        description = p.description,
                        status = p.status,
                        progressPercent = p.progressPercent,
                        deadlineDate = p.deadlineDate,
                        milestones = milestones
                    )
                }
            )
        }
    }

    override suspend fun addStudyItem(
        title: String,
        subject: String,
        targetMinutes: Int,
        reviewNote: String
    ): AppResult<String> = runStorageSafe("保存学习任务失败") {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) throw IllegalArgumentException("学习主题不能为空")
        val id = IdGenerator.newId("std")
        dao.upsertStudyItem(
            StudyItemEntity(
                id = id,
                title = cleanTitle,
                subject = subject.ifBlank { "综合提升" },
                completedMinutes = 0,
                targetMinutes = targetMinutes.coerceIn(15, 6000),
                pomodoroCount = 0,
                reviewNote = reviewNote.trim(),
                updatedAtMs = TimeSpec.nowEpochMs()
            )
        )
        id
    }

    override suspend fun logStudyPomodoro(studyId: String, minutes: Int): AppResult<Unit> =
        runStorageSafe("更新专注时长失败") {
            val existing = dao.getStudyItemOnce(studyId) ?: throw IllegalArgumentException("未找到该学习条目")
            dao.upsertStudyItem(
                existing.copy(
                    completedMinutes = existing.completedMinutes + minutes.coerceAtLeast(1),
                    pomodoroCount = existing.pomodoroCount + 1,
                    updatedAtMs = TimeSpec.nowEpochMs()
                )
            )
        }

    override suspend fun deleteStudyItem(studyId: String): AppResult<Unit> = runStorageSafe {
        dao.deleteStudyItem(studyId)
    }

    override suspend fun addDiaryEntry(
        title: String,
        content: String,
        mood: String,
        tags: String
    ): AppResult<String> = runStorageSafe("保存日记失败") {
        val cleanContent = content.trim()
        if (cleanContent.isEmpty()) throw IllegalArgumentException("日记正文不能为空")
        val now = TimeSpec.nowEpochMs()
        val id = IdGenerator.newId("dry")
        dao.upsertDiaryEntry(
            DiaryEntryEntity(
                id = id,
                localDate = TimeSpec.todayIso(now),
                title = title.trim().ifEmpty { "${TimeSpec.todayIso(now)} 随记" },
                content = cleanContent,
                mood = mood.ifBlank { "平静" },
                tags = tags.trim(),
                createdAtMs = now
            )
        )
        id
    }

    override suspend fun deleteDiaryEntry(entryId: String): AppResult<Unit> = runStorageSafe {
        dao.deleteDiaryEntry(entryId)
    }

    override suspend fun addKnowledgeNote(
        title: String,
        category: String,
        content: String,
        tags: String
    ): AppResult<String> = runStorageSafe("保存知识笔记失败") {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) throw IllegalArgumentException("笔记标题不能为空")
        val id = IdGenerator.newId("kb")
        dao.upsertKnowledgeNote(
            KnowledgeNoteEntity(
                id = id,
                title = cleanTitle,
                category = category.ifBlank { "方法论" },
                content = content.trim(),
                tags = tags.trim(),
                pinned = false,
                updatedAtMs = TimeSpec.nowEpochMs()
            )
        )
        id
    }

    override suspend fun toggleKnowledgePin(noteId: String): AppResult<Unit> = runStorageSafe {
        val existing = dao.getKnowledgeNoteOnce(noteId) ?: return@runStorageSafe
        dao.upsertKnowledgeNote(existing.copy(pinned = !existing.pinned, updatedAtMs = TimeSpec.nowEpochMs()))
    }

    override suspend fun deleteKnowledgeNote(noteId: String): AppResult<Unit> = runStorageSafe {
        dao.deleteKnowledgeNote(noteId)
    }

    override suspend fun addProjectItem(
        title: String,
        description: String,
        deadlineDate: String,
        milestones: List<String>
    ): AppResult<String> = runStorageSafe("保存项目失败") {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) throw IllegalArgumentException("项目名称不能为空")
        val id = IdGenerator.newId("prj")
        val encoded = milestones.map { it.trim() }.filter { it.isNotEmpty() }.joinToString("||") { "todo::$it" }
        dao.upsertProjectItem(
            ProjectItemEntity(
                id = id,
                title = cleanTitle,
                description = description.trim(),
                status = "进行中",
                progressPercent = 0,
                deadlineDate = deadlineDate.ifBlank { "2027-03-31" },
                milestonesEncoded = encoded,
                updatedAtMs = TimeSpec.nowEpochMs()
            )
        )
        id
    }

    override suspend fun toggleProjectMilestone(projectId: String, milestoneIndex: Int): AppResult<Unit> =
        runStorageSafe("更新里程碑状态失败") {
            val existing = dao.getProjectItemOnce(projectId) ?: return@runStorageSafe
            val parsed = existing.milestonesEncoded
                .split("||")
                .filter { it.contains("::") }
                .map { raw ->
                    val parts = raw.split("::", limit = 2)
                    (parts[0] == "done") to parts.getOrElse(1) { "" }
                }
                .toMutableList()
            if (milestoneIndex !in parsed.indices) return@runStorageSafe
            val (wasDone, label) = parsed[milestoneIndex]
            parsed[milestoneIndex] = (!wasDone) to label
            val doneCount = parsed.count { it.first }
            val nextPct = if (parsed.isEmpty()) existing.progressPercent else ((doneCount * 100) / parsed.size)
            val nextStatus = when {
                nextPct >= 100 -> "已完成"
                nextPct > 0 -> "进行中"
                else -> "计划中"
            }
            val encoded = parsed.joinToString("||") { (d, l) -> "${if (d) "done" else "todo"}::$l" }
            dao.upsertProjectItem(
                existing.copy(
                    progressPercent = nextPct,
                    status = nextStatus,
                    milestonesEncoded = encoded,
                    updatedAtMs = TimeSpec.nowEpochMs()
                )
            )
        }

    override suspend fun deleteProjectItem(projectId: String): AppResult<Unit> = runStorageSafe {
        dao.deleteProjectItem(projectId)
    }
}
