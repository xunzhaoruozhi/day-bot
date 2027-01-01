package com.example.data.seed

import com.example.core.common.MoneyCents
import com.example.core.common.TimeSpec
import com.example.core.common.UnitSpec
import com.example.core.database.DayOsDatabase
import com.example.core.datastore.AppPreferencesStore
import com.example.core.security.LocalSecretStore
import com.example.data.CalendarDayMark
import com.example.data.ModelProviderType
import com.example.data.ModelRole
import com.example.data.PlanDayStatus
import com.example.data.TaskPriority
import com.example.data.local.dao.AiAndBackupDao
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
import com.example.data.local.entity.SleepRecordEntity
import com.example.data.local.entity.StorageItemEntity
import com.example.data.local.entity.StudyItemEntity
import com.example.data.local.entity.TaskEntity
import com.example.data.local.entity.UserProfileEntity
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Idempotent first-launch database seed initializer.
 * Populates local Room tables ONCE on first boot so users experience realistic Personal OS data
 * immediately, while all subsequent modifications persist across restarts permanently.
 */
class InitialLocalSeed(
    private val database: DayOsDatabase,
    private val preferencesStore: AppPreferencesStore,
    private val secretStore: LocalSecretStore
) {
    private val seedMutex = Mutex()

    suspend fun ensureSeeded() {
        seedMutex.withLock {
            val prefs = preferencesStore.getSnapshot()
            val existingProfile = database.profileAndModuleDao().getProfileOnce()
            if (prefs.seedVersion >= CURRENT_SEED_VERSION && existingProfile != null) {
                return
            }
            // Incremental upgrade from seed v1/v2/v3 -> v4 without touching existing user records
            if (existingProfile != null && prefs.seedVersion < CURRENT_SEED_VERSION) {
                val now = TimeSpec.nowEpochMs()
                val today = TimeSpec.todayIso(now)
                if (prefs.seedVersion < 3) {
                    database.profileAndModuleDao().upsertAppModules(
                        listOf(
                            AppModuleEntity("mod_workout", "GPS 运动轨迹", "实时定位路线、运动状态识别、配速与步数记录", "核心模块", "workout_track", true, true, 6),
                            AppModuleEntity("ext_study", "学习追踪", "课程进度、番茄专注计时与复习笔记", "扩展插件", "ext/study", true, false, 7),
                            AppModuleEntity("ext_diary", "私人日记", "本地加密日记、情绪标签与每日回顾", "扩展插件", "ext/diary", true, false, 8),
                            AppModuleEntity("ext_kb", "个人知识库", "本地知识笔记、检索与一键同步 AI 记忆", "扩展插件", "ext/kb", true, false, 9),
                            AppModuleEntity("ext_proj", "项目管理", "个人项目看板、进度追踪与里程碑拆解", "扩展插件", "ext/proj", true, false, 10)
                        )
                    )
                    seedExtensions(now, today)
                }
                if (prefs.seedVersion < 4) {
                    seedStorageAndChannels(now, today)
                }
                preferencesStore.setSeedVersion(CURRENT_SEED_VERSION)
                return
            }

            val now = TimeSpec.nowEpochMs()
            val today = TimeSpec.todayIso(now)

            seedProfileAndModules(now)
            seedBodyAndSleep(now, today)
            seedPlans(now, today)
            seedTasksAndHabits(now, today)
            seedAssets(now, today)
            seedAiAndBackups(now)
            seedExtensions(now, today)
            seedStorageAndChannels(now, today)

            preferencesStore.setSeedVersion(CURRENT_SEED_VERSION)
        }
    }

    private suspend fun seedProfileAndModules(now: Long) {
        val dao = database.profileAndModuleDao()
        dao.upsertProfile(
            UserProfileEntity(
                id = UserProfileEntity.DEFAULT_PROFILE_ID,
                name = "林知远",
                gender = "男",
                heightMm = 1760,
                startWeightTenthKg = 782,
                currentWeightTenthKg = 746,
                targetWeightTenthKg = 680,
                streakDays = 18,
                currentWeek = 3,
                wakeTimeMinutes = TimeSpec.hhMmToMinutes("06:45", 405),
                sleepTimeMinutes = TimeSpec.hhMmToMinutes("23:10", 1390),
                primaryGoal = "体态重塑与高效生活",
                updatedAtMs = now
            )
        )
        dao.upsertAppModules(
            listOf(
                AppModuleEntity("mod_body", "身体管理", "体重体脂、8 项体型围度、饮食运动与趋势", "核心模块", "body", true, true, 1),
                AppModuleEntity("mod_sleep", "睡眠管理", "睡眠评分、深睡占比、7 日趋势与 AI 建议", "核心模块", "sleep", true, true, 2),
                AppModuleEntity("mod_tasks", "日常任务", "待办清单、优先级、重复规则与习惯打卡", "核心模块", "tasks", true, true, 3),
                AppModuleEntity("mod_assets", "资产管理", "多账户余额、收支记账、负债还款与净资产", "核心模块", "assets", true, true, 4),
                AppModuleEntity("mod_maint", "计划维护", "计划锁定、调整申请、AI 影响评估与复盘", "核心模块", "plan_maintenance", true, false, 5),
                AppModuleEntity("mod_workout", "GPS 运动轨迹", "实时定位路线、运动状态识别、配速与步数记录", "核心模块", "workout_track", true, true, 6),
                AppModuleEntity("ext_study", "学习追踪", "课程进度、番茄专注计时与复习笔记", "扩展插件", "ext/study", true, false, 7),
                AppModuleEntity("ext_diary", "私人日记", "本地加密日记、情绪标签与每日回顾", "扩展插件", "ext/diary", true, false, 8),
                AppModuleEntity("ext_kb", "个人知识库", "本地知识笔记、检索与一键同步 AI 记忆", "扩展插件", "ext/kb", true, false, 9),
                AppModuleEntity("ext_proj", "项目管理", "个人项目看板、进度追踪与里程碑拆解", "扩展插件", "ext/proj", true, false, 10)
            )
        )
        dao.upsertNotifications(
            listOf(
                NotificationEntity("n1", "AI 主动建议已更新", "结合昨晚 86 分睡眠状态，今日有氧训练建议保持 40 分钟中等心率。", false, now - 600_000L),
                NotificationEntity("n2", "计划锁定运行正常", "第 3 周计划处于保护锁定状态，本周已使用 1/2 次调整额度。", false, now - 7_200_000L),
                NotificationEntity("n3", "信用卡还款提醒", "招行信用卡账单 2,650 元将于 01 月 08 日到期，储蓄卡余额充足。", false, now - 86_400_000L)
            )
        )
    }

    private suspend fun seedBodyAndSleep(now: Long, today: String) {
        val dao = database.bodyAndSleepDao()
        val weightSeries = listOf(755, 753, 751, 750, 749, 747, 746)
        dao.upsertBodyMetrics(
            weightSeries.mapIndexed { index, tenthKg ->
                val dayOffset = index - (weightSeries.lastIndex)
                val date = TimeSpec.offsetDateIso(dayOffset, now)
                BodyMetricEntity(
                    id = "bm_$date",
                    localDate = date,
                    weightTenthKg = tenthKg,
                    bodyFatPermille = 214,
                    bmrKcal = 1840,
                    bodyScore = 86,
                    recordedAtMs = now + dayOffset * 86_400_000L
                )
            }
        )

        dao.upsertMeasurements(
            listOf(
                BodyMeasurementEntity("m_chest", "chest", "胸围", today, UnitSpec.cmToMm(98.5f), -16, 1, now),
                BodyMeasurementEntity("m_shoulder", "shoulder", "肩宽", today, UnitSpec.cmToMm(45.2f), 3, 2, now),
                BodyMeasurementEntity("m_waist", "waist", "腰围", today, UnitSpec.cmToMm(84.0f), -35, 3, now),
                BodyMeasurementEntity("m_hip", "hip", "臀围", today, UnitSpec.cmToMm(99.2f), -18, 4, now),
                BodyMeasurementEntity("m_thigh", "thigh", "大腿围", today, UnitSpec.cmToMm(56.8f), -11, 5, now),
                BodyMeasurementEntity("m_calf", "calf", "小腿围", today, UnitSpec.cmToMm(36.4f), -4, 6, now),
                BodyMeasurementEntity("m_arm", "arm", "上臂围", today, UnitSpec.cmToMm(31.8f), 4, 7, now),
                BodyMeasurementEntity("m_neck", "neck", "颈围", today, UnitSpec.cmToMm(37.5f), -2, 8, now)
            )
        )

        val sleepDurationsMin = listOf(390, 426, 468, 414, 444, 456, 432)
        val dayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
        dao.upsertSleepRecords(
            sleepDurationsMin.mapIndexed { idx, mins ->
                val dayOffset = idx - (sleepDurationsMin.lastIndex)
                val date = TimeSpec.offsetDateIso(dayOffset, now)
                SleepRecordEntity(
                    id = "slp_$date",
                    localDate = date,
                    dayShortLabel = dayLabels[idx],
                    bedTimeMinutes = TimeSpec.hhMmToMinutes("23:05", 1385),
                    wakeTimeMinutes = TimeSpec.hhMmToMinutes("06:25", 385),
                    durationMinutes = mins,
                    deepSleepPercent = 27,
                    score = 86,
                    rating = "良好",
                    note = "深睡比例稳定",
                    recordedAtMs = now + dayOffset * 86_400_000L
                )
            }
        )

        dao.upsertDietLogs(
            listOf(
                DietLogEntity("dl_1", today, "高蛋白早餐 · 全麦吐司与水煮蛋", "早餐", 420, "蛋白质 28g · 低GI", now - 36_000_000L),
                DietLogEntity("dl_2", today, "轻食鸡胸肉沙拉与糙米饭", "午餐", 580, "均衡碳蛋脂", now - 21_600_000L),
                DietLogEntity("dl_3", today, "无糖酸奶与蓝莓坚果", "加餐", 210, "下午加餐", now - 10_800_000L),
                DietLogEntity("dl_4", today, "清炒时蔬与清蒸鲈鱼", "晚餐", 210, "清淡控碳", now - 3_600_000L)
            )
        )

        dao.upsertExerciseLogs(
            listOf(
                ExerciseLogEntity("ex_1", today, "户外慢跑 6.2 km", 40, 460, "平均心率 142 bpm · 40 分钟", now - 7_200_000L)
            )
        )

        dao.upsertHydration(
            HydrationLogEntity("hyd_$today", today, 1800, 2200, now)
        )
    }

    private suspend fun seedPlans(now: Long, today: String) {
        val dao = database.planDao()
        dao.upsertPlan(
            PlanEntity(
                id = PlanEntity.ACTIVE_WEEKLY_ID,
                scope = "WEEKLY",
                title = "第 3 周 (12/23 - 12/29)",
                subtitle = "稳步减重 -3.6 kg (78.2 → 74.6 kg)",
                startDate = TimeSpec.offsetDateIso(-3, now),
                endDate = TimeSpec.offsetDateIso(3, now),
                versionNumber = 12, // v1.2
                isLocked = true,
                completionPercent = 74,
                stabilityPercent = 92,
                dietCompliance = "5/7 天",
                workoutCompliance = "4/6 天",
                sleepCompliance = "6/7 天",
                weeklyAdjustLimit = 2,
                weeklyAdjustUsed = 1,
                updatedAtMs = now
            )
        )
        dao.upsertPlanDays(
            listOf(
                PlanDayEntity("pd_1", PlanEntity.ACTIVE_WEEKLY_ID, TimeSpec.offsetDateIso(-3, now), "周一", "12/23", "力量训练 · 上肢核心 40 分钟", PlanDayStatus.COMPLETED.name, "饮食 1,820 kcal · 睡眠 7.1h", 1),
                PlanDayEntity("pd_2", PlanEntity.ACTIVE_WEEKLY_ID, TimeSpec.offsetDateIso(-2, now), "周二", "12/24", "有氧燃脂 · 慢跑 45 分钟", PlanDayStatus.COMPLETED.name, "饮食 1,790 kcal · 睡眠 7.8h", 2),
                PlanDayEntity("pd_3", PlanEntity.ACTIVE_WEEKLY_ID, TimeSpec.offsetDateIso(-1, now), "周三", "12/25", "已调整 · 休息日与弹性饮食", PlanDayStatus.ADJUSTED.name, "经计划维护评估通过，热量放宽至 2,000 kcal", 3),
                PlanDayEntity("pd_4", PlanEntity.ACTIVE_WEEKLY_ID, today, "周四", "12/26", "训练 · 有氧慢跑 40 分钟", PlanDayStatus.ACTIVE.name, "今日执行中 · 晚间建议清淡饮食", 4),
                PlanDayEntity("pd_5", PlanEntity.ACTIVE_WEEKLY_ID, TimeSpec.offsetDateIso(1, now), "周五", "12/27", "训练 · 力量训练 35 分钟", PlanDayStatus.UPCOMING.name, "重点强化核心与下肢稳定", 5),
                PlanDayEntity("pd_6", PlanEntity.ACTIVE_WEEKLY_ID, TimeSpec.offsetDateIso(2, now), "周六", "12/28", "训练 · 户外骑行 60 分钟", PlanDayStatus.UPCOMING.name, "结合周末恢复性低心率有氧", 6),
                PlanDayEntity("pd_7", PlanEntity.ACTIVE_WEEKLY_ID, TimeSpec.offsetDateIso(3, now), "周日", "12/29", "恢复 · 拉伸放松与周度复盘", PlanDayStatus.UPCOMING.name, "AI 自动生成第 3 周复盘与第 4 周方案", 7)
            )
        )
        val defaultMarks = mapOf(
            1 to CalendarDayMark.COMPLETED, 2 to CalendarDayMark.COMPLETED, 3 to CalendarDayMark.PARTIAL,
            4 to CalendarDayMark.COMPLETED, 5 to CalendarDayMark.COMPLETED, 6 to CalendarDayMark.REST,
            7 to CalendarDayMark.COMPLETED, 8 to CalendarDayMark.COMPLETED, 9 to CalendarDayMark.COMPLETED,
            10 to CalendarDayMark.PARTIAL, 11 to CalendarDayMark.COMPLETED, 12 to CalendarDayMark.COMPLETED,
            13 to CalendarDayMark.REST, 14 to CalendarDayMark.COMPLETED, 15 to CalendarDayMark.COMPLETED,
            16 to CalendarDayMark.COMPLETED, 17 to CalendarDayMark.ABSENT, 18 to CalendarDayMark.COMPLETED,
            19 to CalendarDayMark.COMPLETED, 20 to CalendarDayMark.REST, 21 to CalendarDayMark.COMPLETED,
            22 to CalendarDayMark.PARTIAL, 23 to CalendarDayMark.COMPLETED, 24 to CalendarDayMark.COMPLETED,
            25 to CalendarDayMark.REST, 26 to CalendarDayMark.COMPLETED, 27 to CalendarDayMark.PLANNED,
            28 to CalendarDayMark.PLANNED, 29 to CalendarDayMark.PLANNED, 30 to CalendarDayMark.PLANNED,
            31 to CalendarDayMark.PLANNED
        )
        dao.upsertCalendarMarks(
            defaultMarks.map { (day, mark) ->
                PlanCalendarMarkEntity("cal_2026_12_$day", "2026-12", day, mark.name)
            }
        )
        dao.upsertMilestones(
            listOf(
                PlanMilestoneEntity("ms_1", "Q1 阶段计划", "体重稳步降至 70.0 kg，体脂率 < 18%", "2027-02-28", 620, 12, "保持每周 4 次训练与 23:00 前入睡，AI 每周日自动微调热量窗口。", 1),
                PlanMilestoneEntity("ms_2", "半年资产目标", "流动应急储备达到 20 万元，负债清零", "2027-06-30", 780, 11, "月均储蓄率保持 42% 以上，严控非必要冲动消费。", 2),
                PlanMilestoneEntity("ms_3", "年度成长计划", "完成本地 AI 知识库搭建与 24 本深度阅读", "2027-12-31", 340, 10, "每日晚间 30 分钟深度阅读并沉淀至本地向量记忆。", 3)
            )
        )
        dao.upsertMaintenanceRecords(
            listOf(
                PlanMaintenanceRecordEntity("mr_1", PlanEntity.ACTIVE_WEEKLY_ID, "12月25日", "局部调整", "外出/聚餐 · 好友年末聚餐", 12, "稳定性 94% → 92%，预计周期顺延 1 天", "12/25 调整为休息日，12/26 有氧增加 10 分钟补偿", now - 86_400_000L),
                PlanMaintenanceRecordEntity("mr_2", PlanEntity.ACTIVE_WEEKLY_ID, "12月17日", "缺席记录", "工作/学习安排 · 临时项目上线加班", 11, "未触发连续缺勤预警，已自动标记为单次缺席", "保持原计划锁定状态，未改动下周强度", now - 9 * 86_400_000L),
                PlanMaintenanceRecordEntity("mr_3", PlanEntity.ACTIVE_WEEKLY_ID, "12月15日", "周期复盘", "第 2 周自动周期复盘", 11, "本周完成率 86%，睡眠稳定性提升 +9%", "AI 建议将晚间训练提前 30 分钟以提升深睡占比", now - 11 * 86_400_000L)
            )
        )
    }

    private suspend fun seedTasksAndHabits(now: Long, today: String) {
        val dao = database.taskAndHabitDao()
        dao.upsertTasks(
            listOf(
                TaskEntity("tsk_1", "饮食热量控制在 1,850 kcal 内", today, "全天", "身体", TaskPriority.HIGH.name, "每日重复", true, true, now - 3600_000L, now - 50_000L),
                TaskEntity("tsk_2", "完成 40 分钟有氧慢跑训练", today, "18:30", "计划", TaskPriority.HIGH.name, "每周四次", true, true, now - 1800_000L, now - 40_000L),
                TaskEntity("tsk_3", "整理季度个人复盘与财务对账", today, "20:30", "效率", TaskPriority.MEDIUM.name, "每周一次", true, false, null, now - 30_000L),
                TaskEntity("tsk_4", "23:00 前放下手机准备入睡", today, "23:00", "睡眠", TaskPriority.HIGH.name, "每日重复", true, false, null, now - 20_000L),
                TaskEntity("tsk_5", "喝水累计达到 2,200 ml", today, "全天", "身体", TaskPriority.LOW.name, "每日重复", false, true, now - 1200_000L, now - 10_000L)
            )
        )
        dao.upsertHabits(
            listOf(
                HabitEntity("hab_1", "晨起空腹称重", "07:00", 18, today, now - 40_000L),
                HabitEntity("hab_2", "饮水 2200ml", "全天 8 杯", 12, today, now - 30_000L),
                HabitEntity("hab_3", "深度阅读 30 分钟", "睡前", 9, TimeSpec.offsetDateIso(-1, now), now - 20_000L),
                HabitEntity("hab_4", "每日记账核对", "21:30", 24, today, now - 10_000L)
            )
        )

        // Seed current-month daily task status history so Monthly Calendar immediately shows rich daily statuses
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = now }
        val currentDay = cal.get(java.util.Calendar.DAY_OF_MONTH)
        val year = cal.get(java.util.Calendar.YEAR)
        val month = cal.get(java.util.Calendar.MONTH) + 1
        val monthKey = String.format(java.util.Locale.US, "%04d-%02d", year, month)
        val seededStatuses = buildList {
            for (d in 1 until currentDay) {
                val dateStr = String.format(java.util.Locale.US, "%04d-%02d-%02d", year, month, d)
                val (done, total, status, note) = when {
                    d % 7 == 0 -> QuadStatus(0, 0, "REST", "周度弹性休息与恢复日")
                    d % 9 == 0 -> QuadStatus(1, 5, "UNFINISHED", "临时加班未完成晚间训练与复盘")
                    d % 4 == 0 -> QuadStatus(3, 5, "PARTIAL", "完成核心运动与饮食控制，2项待办顺延")
                    else -> QuadStatus(5, 5, "COMPLETED", "当日任务全部达成，节奏稳定")
                }
                add(
                    com.example.data.local.entity.DailyStatusEntity(
                        localDate = dateStr,
                        monthKey = monthKey,
                        completedCount = done,
                        totalCount = total,
                        statusCode = status,
                        waterMl = if (status == "UNFINISHED") 1400 else 2200,
                        dietKcal = if (status == "REST") 1980 else 1820,
                        sleepScore = if (status == "UNFINISHED") 74 else 87,
                        note = note,
                        updatedAtMs = now - (currentDay - d) * 86_400_000L
                    )
                )
            }
            add(
                com.example.data.local.entity.DailyStatusEntity(
                    localDate = today,
                    monthKey = monthKey,
                    completedCount = 3,
                    totalCount = 5,
                    statusCode = "PARTIAL",
                    waterMl = 1800,
                    dietKcal = 1350,
                    sleepScore = 86,
                    note = "今日剩余 2 项任务待完成（财务对账 + 23:00 入睡）",
                    updatedAtMs = now
                )
            )
        }
        dao.upsertDailyStatuses(seededStatuses)
    }

    private data class QuadStatus(
        val done: Int,
        val total: Int,
        val status: String,
        val note: String
    )

    private suspend fun seedAssets(now: Long, today: String) {
        val dao = database.assetDao()
        dao.upsertAccounts(
            listOf(
                AssetAccountEntity("acc_bank", "招商银行储蓄卡", "银行卡", MoneyCents.fromYuan(142800.0).cents, MoneyCents.DEFAULT_CURRENCY, "尾号 6842 · 主力储蓄", 1, now),
                AssetAccountEntity("acc_alipay", "支付宝余额宝", "支付宝", MoneyCents.fromYuan(36450.0).cents, MoneyCents.DEFAULT_CURRENCY, "日常消费与灵活理财", 2, now),
                AssetAccountEntity("acc_wechat", "微信零钱通", "微信", MoneyCents.fromYuan(14280.0).cents, MoneyCents.DEFAULT_CURRENCY, "高频小额支付", 3, now),
                AssetAccountEntity("acc_cash", "随身备用现金", "现金", MoneyCents.fromYuan(2100.0).cents, MoneyCents.DEFAULT_CURRENCY, "应急备用金", 4, now)
            )
        )
        dao.upsertTransactions(
            listOf(
                AssetTransactionEntity("tx_1", "acc_bank", "招商银行储蓄卡", "十二月薪资入账", "工资收入", MoneyCents.fromYuan(24500.0).cents, MoneyCents.DEFAULT_CURRENCY, TimeSpec.offsetDateIso(-1, now), now - 86_400_000L),
                AssetTransactionEntity("tx_2", "acc_wechat", "微信零钱通", "轻食健康餐与生鲜采购", "餐饮饮食", -MoneyCents.fromYuan(328.5).cents, MoneyCents.DEFAULT_CURRENCY, today, now - 10_800_000L),
                AssetTransactionEntity("tx_3", "acc_alipay", "支付宝余额宝", "健身房季度卡续费", "运动健康", -MoneyCents.fromYuan(899.0).cents, MoneyCents.DEFAULT_CURRENCY, TimeSpec.offsetDateIso(-2, now), now - 2 * 86_400_000L),
                AssetTransactionEntity("tx_4", "acc_alipay", "支付宝余额宝", "API 额度充值", "效率工具", -MoneyCents.fromYuan(120.0).cents, MoneyCents.DEFAULT_CURRENCY, TimeSpec.offsetDateIso(-4, now), now - 4 * 86_400_000L),
                AssetTransactionEntity("tx_5", "acc_bank", "招商银行储蓄卡", "房租与水电物业", "居住开销", -MoneyCents.fromYuan(3200.0).cents, MoneyCents.DEFAULT_CURRENCY, TimeSpec.offsetDateIso(-11, now), now - 11 * 86_400_000L)
            )
        )
        dao.upsertLiabilities(
            listOf(
                AssetLiabilityEntity(
                    id = "deb_1",
                    title = "招行信用卡本月账单",
                    totalAmountCents = MoneyCents.fromYuan(4800.0).cents,
                    remainingAmountCents = MoneyCents.fromYuan(2650.0).cents,
                    monthlyPaymentCents = MoneyCents.fromYuan(2650.0).cents,
                    nextDueDateLabel = "01月08日",
                    updatedAtMs = now,
                    totalPeriods = 1,
                    paidPeriods = 0,
                    principalCents = MoneyCents.fromYuan(2650.0).cents,
                    annualRateBps = 0,
                    penaltyRateBps = 300,
                    repaymentMethod = "等额本息",
                    bankBillNote = "免息期内全额自动扣款"
                ),
                AssetLiabilityEntity(
                    id = "deb_2",
                    title = "笔记本电脑免息分期",
                    totalAmountCents = MoneyCents.fromYuan(12000.0).cents,
                    remainingAmountCents = MoneyCents.fromYuan(4000.0).cents,
                    monthlyPaymentCents = MoneyCents.fromYuan(1000.0).cents,
                    nextDueDateLabel = "01月15日",
                    updatedAtMs = now,
                    totalPeriods = 12,
                    paidPeriods = 8,
                    principalCents = MoneyCents.fromYuan(12000.0).cents,
                    annualRateBps = 0,
                    penaltyRateBps = 300,
                    repaymentMethod = "等额本息",
                    bankBillNote = "12期免息分期，剩余4期"
                ),
                AssetLiabilityEntity(
                    id = "deb_3",
                    title = "招商银行 e 招贷分期",
                    totalAmountCents = MoneyCents.fromYuan(36000.0).cents,
                    remainingAmountCents = MoneyCents.fromYuan(24680.0).cents,
                    monthlyPaymentCents = MoneyCents.fromYuan(1658.0).cents,
                    nextDueDateLabel = "01月20日",
                    updatedAtMs = now,
                    totalPeriods = 24,
                    paidPeriods = 8,
                    principalCents = MoneyCents.fromYuan(36000.0).cents,
                    annualRateBps = 960, // 9.60% APR
                    penaltyRateBps = 300, // 3.00% early payoff penalty
                    repaymentMethod = "等额本息",
                    bankBillNote = "银行账单分期，支持按 3% 违约金试算提前结清"
                )
            )
        )
    }

    private suspend fun seedAiAndBackups(now: Long) {
        val dao = database.aiAndBackupDao()
        // Save encrypted API key placeholders in LocalSecretStore (never plaintext in Room!)
        secretStore.saveSecret("secret_model_chat", "local-ollama-no-key")
        secretStore.saveSecret("secret_model_vision", "local-vision-unconfigured")
        secretStore.saveSecret("secret_model_embedding", "local-ollama-no-key")
        secretStore.saveSecret("secret_model_realtime", "unconfigured-moss-live-key")

        dao.upsertModelConfigs(
            listOf(
                AiModelConfigEntity(ModelRole.CHAT.name, ModelProviderType.LOCAL.name, "http://127.0.0.1:11434/v1", "qwen2.5:14b-instruct", "secret_model_chat", false, 0, "未测试 · 请配置真实接口后发起检测", now),
                AiModelConfigEntity(ModelRole.VISION.name, ModelProviderType.THIRD_PARTY.name, "https://api.example-llm.com/v1", "vision-pro-2.5", "secret_model_vision", false, 0, "未测试 · 请填写有效地址与 API Key", now),
                AiModelConfigEntity(ModelRole.EMBEDDING.name, ModelProviderType.LOCAL.name, "http://127.0.0.1:11434/v1/embeddings", "bge-m3-local", "secret_model_embedding", false, 0, "未测试 · 请配置向量服务后检测", now),
                AiModelConfigEntity(ModelRole.REALTIME.name, ModelProviderType.THIRD_PARTY.name, "wss://api.mosi.cn/v1/realtime", "moss-live-1.1", "secret_model_realtime", false, 0, "未测试 · 填写 MOSS API Key 或自定义 WSS 地址即可开启全双工语音", now)
            )
        )
        dao.upsertMemories(
            listOf(
                AiMemoryEntity("mem_1", "身体偏好", "膝盖轻微敏感，优先选择慢跑、游泳与椭圆机，避免高频高冲击跳跃。", true, "body", now - 2 * 86_400_000L),
                AiMemoryEntity("mem_2", "作息习惯", "工作日 23:00 前入睡时次日效率最高，晚间 20:00 后尽量不摄入咖啡因。", true, "sleep", now - 4 * 86_400_000L),
                AiMemoryEntity("mem_3", "财务纪律", "月度餐饮与健康支出上限 2,500 元，大额消费前希望 AI 提醒储蓄目标进度。", false, "assets", now - 8 * 86_400_000L),
                AiMemoryEntity("mem_4", "计划风格", "偏好计划锁定机制，临时聚餐时优先采用次日温和补偿而非中断周期。", false, "plan", now - 86_400_000L)
            )
        )
        dao.upsertVectorChunks(
            listOf(
                AiVectorChunkEntity("vec_1", "memory", "mem_1", "膝盖友好训练偏好", 1024, now),
                AiVectorChunkEntity("vec_2", "memory", "mem_2", "23:00 前入睡作息记忆", 1024, now),
                AiVectorChunkEntity("vec_3", "memory", "mem_3", "月度预算与储蓄纪律", 1024, now),
                AiVectorChunkEntity("vec_4", "memory", "mem_4", "计划锁定与温和补偿策略", 1024, now)
            )
        )
        dao.upsertPermissions(
            listOf(
                AiModulePermissionEntity("body", "身体与睡眠管理", canRead = true, canWrite = true, sortOrder = 1, updatedAtMs = now),
                AiModulePermissionEntity("plan", "计划与维护中心", canRead = true, canWrite = true, sortOrder = 2, updatedAtMs = now),
                AiModulePermissionEntity("tasks", "日常任务与习惯", canRead = true, canWrite = true, sortOrder = 3, updatedAtMs = now),
                AiModulePermissionEntity("assets", "资产与收支账本", canRead = true, canWrite = false, sortOrder = 4, updatedAtMs = now),
                AiModulePermissionEntity("apps", "应用中心扩展插件", canRead = true, canWrite = true, sortOrder = 5, updatedAtMs = now),
                AiModulePermissionEntity("device", "Android 设备操控与文件", canRead = true, canWrite = true, sortOrder = 6, updatedAtMs = now)
            )
        )
        dao.upsertChatMessages(
            listOf(
                AiChatMessageEntity(
                    id = "msg_welcome",
                    sessionId = AiAndBackupDao.DEFAULT_SESSION_ID,
                    isUser = false,
                    text = "你好，林知远！我是 Day OS 本地个人 AI 中枢。所有数据已由本地 Room 数据库与安全密钥库驱动，当前本周计划完成度 74%、昨晚睡眠 86 分，随时可以跨模块协同处理。",
                    toolStepsEncoded = "本地记忆库::检索到 4 条本地长期偏好||身体与睡眠::读取体重 74.6kg、昨晚睡眠 7h 20m||计划与资产::校验第 3 周计划稳定性 92% 与本地净资产",
                    actionId = null,
                    actionTitle = null,
                    actionSubtitle = null,
                    actionType = null,
                    actionExecuted = false,
                    createdAtMs = now - 1_800_000L
                )
            )
        )
        dao.upsertBackups(
            listOf(
                LocalBackupSnapshotEntity("bk_1", "dayos_local_v1_initial.enc", 24_800_000L, DayOsDatabase.SCHEMA_VERSION, true, now - 3_600_000L)
            )
        )
    }

    private suspend fun seedExtensions(now: Long, today: String) {
        val dao = database.extensionModulesDao()
        dao.upsertStudyItems(
            listOf(
                StudyItemEntity("std_1", "Kotlin 协程与 Flow 架构进阶", "Android 工程", 175, 300, 7, "重点掌握 StateFlow 与 Room 事务并发", now - 3_600_000L),
                StudyItemEntity("std_2", "英语每日精听与口语跟读", "外语成长", 90, 180, 4, "每天晚间 25 分钟番茄钟跟读", now - 7_200_000L)
            )
        )
        dao.upsertDiaryEntries(
            listOf(
                DiaryEntryEntity("dry_1", today, "稳步推进的一天", "今天按时完成了饮食记录与户外运动，晚上早点放下手机准备开启睡眠监测，感觉整体节奏越来越顺。", "平静", "自律,健康", now - 5_400_000L),
                DiaryEntryEntity("dry_2", TimeSpec.offsetDateIso(-1, now), "复盘本周收获", "把工作和个人目标拆成明确里程碑后，焦虑感明显降低了，每天只需要专注眼前最重要的三件事。", "专注", "复盘,效率", now - 86_400_000L)
            )
        )
        dao.upsertKnowledgeNotes(
            listOf(
                KnowledgeNoteEntity("kb_1", "科学减脂三大原则", "健康知识", "1. 保持每日 300-500 kcal 温和热量缺口；\n2. 每公斤体重摄入 1.5g 左右优质蛋白；\n3. 保证 7 小时以上高质量睡眠以稳定瘦素水平。", "减脂,营养,睡眠", true, now - 10_800_000L),
                KnowledgeNoteEntity("kb_2", "番茄工作法与深度专注心法", "效率方法", "每次 25 分钟单任务沉浸 + 5 分钟起身拉伸喝水，避免久坐同时保持大脑持续高效。", "专注,时间管理", false, now - 43_200_000L)
            )
        )
        dao.upsertProjectItems(
            listOf(
                ProjectItemEntity("prj_1", "搭建个人本地知识与生活 OS", "将日常健康、财务、学习与知识笔记统一沉淀到手机本地，打造长期可演进的个人系统。", "进行中", 67, "2027-02-28", "done::梳理核心生活指标与模板||done::完成本地加密数据库与备份||todo::每周日形成自动复盘习惯", now - 7_200_000L),
                ProjectItemEntity("prj_2", "半程马拉松 12 周备赛计划", "从 5km 稳步提升至 21km，结合 GPS 配速与睡眠恢复数据防伤病。", "计划中", 25, "2027-05-01", "done::完成基础体检与跑鞋准备||todo::建立每周 25km 稳态跑量||todo::完成首次 15km 节奏拉练||todo::参加半马正式完赛", now - 28_800_000L)
            )
        )
    }

    private suspend fun seedStorageAndChannels(now: Long, today: String) {
        val assetDao = database.assetDao()
        assetDao.upsertStorageItems(
            listOf(
                StorageItemEntity("stg_1", "MacBook Pro 14\" M4", "数码电子", "书房工作台", MoneyCents.fromYuan(14999.0).cents, MoneyCents.fromYuan(11800.0).cents, "2026-03-18", "在用", "主力开发机 · AppleCare+ 在保", now - 3_600_000L),
                StorageItemEntity("stg_2", "Sony WH-1000XM5 降噪耳机", "数码电子", "随身通勤包", MoneyCents.fromYuan(2499.0).cents, MoneyCents.fromYuan(1650.0).cents, "2025-11-11", "在用", "通勤与专注学习主力耳机", now - 7_200_000L),
                StorageItemEntity("stg_3", "佳明 Forerunner 265 跑表", "运动装备", "玄关运动盒", MoneyCents.fromYuan(3280.0).cents, MoneyCents.fromYuan(2500.0).cents, "2026-05-20", "在用", "户外慢跑心率与配速追踪", now - 14_400_000L),
                StorageItemEntity("stg_4", "德龙意式半自动咖啡机", "居家家电", "厨房吧台柜", MoneyCents.fromYuan(3699.0).cents, MoneyCents.fromYuan(2400.0).cents, "2025-08-08", "在用", "每周清洗冲煮头", now - 28_800_000L),
                StorageItemEntity("stg_5", "富士 X-T5 微单套机", "收藏/其他", "书房防潮箱", MoneyCents.fromYuan(13800.0).cents, MoneyCents.fromYuan(11500.0).cents, "2025-06-18", "质保中", "含 XF 16-80mm 镜头", now - 43_200_000L)
            )
        )

        secretStore.saveSecret("secret_channel_feishu", "unconfigured-feishu-secret")
        secretStore.saveSecret("secret_channel_wechat_claw", "unconfigured-claw-token")

        database.aiAndBackupDao().upsertChannelIntegrations(
            listOf(
                ChannelIntegrationEntity(
                    id = "feishu",
                    displayName = "飞书机器人 / OpenClaw",
                    endpointUrl = "https://open.feishu.cn/open-apis/bot/v2/hook/your-webhook-id",
                    secretRef = "secret_channel_feishu",
                    enabled = false,
                    connected = false,
                    lastStatusNote = "未配置 · 填写飞书群自定义机器人 Webhook 后即可真实联通",
                    lastSyncedAtMs = 0L
                ),
                ChannelIntegrationEntity(
                    id = "wechat_claw",
                    displayName = "微信 Claw 桥接通道",
                    endpointUrl = "http://127.0.0.1:18789/api/claw/wechat/push",
                    secretRef = "secret_channel_wechat_claw",
                    enabled = false,
                    connected = false,
                    lastStatusNote = "未配置 · 支持本机/局域网 WeChat Claw 网关地址与 Bearer Token",
                    lastSyncedAtMs = 0L
                )
            )
        )

        // Ensure MOSS-Live 1.1 realtime model, device permission & AI Cabin main session exist on v3->v4 upgrade
        val aiDao = database.aiAndBackupDao()
        if (aiDao.getModelConfigOnce(ModelRole.REALTIME.name) == null) {
            secretStore.saveSecret("secret_model_realtime", "unconfigured-moss-live-key")
            aiDao.upsertModelConfig(
                AiModelConfigEntity(
                    role = ModelRole.REALTIME.name,
                    providerType = ModelProviderType.THIRD_PARTY.name,
                    baseUrl = "wss://api.mosi.cn/v1/realtime",
                    modelName = "moss-live-1.1",
                    secretKeyRef = "secret_model_realtime",
                    connected = false,
                    latencyMs = 0,
                    lastTestedNote = "未测试 · 填写 MOSS API Key 或自定义 WSS 地址即可开启全双工语音",
                    updatedAtMs = now
                )
            )
        }
        if (aiDao.getPermissionOnce("device") == null) {
            aiDao.upsertPermissions(
                listOf(AiModulePermissionEntity("device", "Android 设备操控与文件", canRead = true, canWrite = true, sortOrder = 6, updatedAtMs = now))
            )
        }
        if (aiDao.getChatSessionOnce(AiAndBackupDao.CABIN_DEFAULT_SESSION_ID) == null) {
            aiDao.upsertChatSession(
                AiChatSessionEntity(
                    id = AiAndBackupDao.CABIN_DEFAULT_SESSION_ID,
                    title = "日常随心聊 · AI 小屋",
                    previewText = "支持流式多轮对话、图片/文件/屏幕理解、MOSS-Live 全双工语音与真实设备操控。",
                    pinned = true,
                    createdAtMs = now - 600_000L,
                    updatedAtMs = now - 600_000L
                )
            )
            aiDao.insertChatMessage(
                AiChatMessageEntity(
                    id = "msg_cabin_welcome",
                    sessionId = AiAndBackupDao.CABIN_DEFAULT_SESSION_ID,
                    isUser = false,
                    text = "欢迎来到 Day OS「AI 小屋」！我与全局 AI 中枢共享同一套本地长期记忆和工具系统。你可以直接发图片、传文件、共享屏幕，或点击右上角通话按钮开启 MOSS-Live 全双工实时语音交流，也可以直接让我查询手机状态、打开应用搜索商品或管理你的个人数据。",
                    toolStepsEncoded = "AI 小屋::已同步跨会话长期记忆||设备工具链::Android 原生设备信息、SAF 文件与 MediaProjection 屏捕就绪",
                    actionId = null,
                    actionTitle = null,
                    actionSubtitle = null,
                    actionType = null,
                    actionExecuted = false,
                    createdAtMs = now - 600_000L
                )
            )
        }
    }

    companion object {
        const val CURRENT_SEED_VERSION = 4
    }
}
