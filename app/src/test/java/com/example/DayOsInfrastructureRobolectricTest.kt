package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.di.AppContainer
import com.example.core.hardware.GpsPoint
import com.example.core.hardware.LiveSleepAudioEvent
import com.example.core.hardware.LiveWorkoutTelemetry
import com.example.core.hardware.MotionState
import com.example.core.hardware.SleepAcousticAnalyzer
import com.example.core.result.AppResult
import com.example.core.result.DayOsError
import com.example.data.HomeModuleKeys
import com.example.data.LiabilityItem
import com.example.data.ModelProviderType
import com.example.data.ModelRole
import com.example.data.StorageItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DayOsInfrastructureRobolectricTest {

    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        container = AppContainer(context = context, inMemoryDb = true)
    }

    @After
    fun tearDown() {
        container.database.close()
    }

    @Test
    fun `initial seed is idempotent and populates all local repositories`() = runTest {
        container.initialSeed.ensureSeeded()
        container.initialSeed.ensureSeeded()

        val profile = container.profileRepository.getProfileOnce()
        val tasks = container.taskRepository.getTasksOnce()
        val assets = container.assetRepository.getAssetStateOnce()
        val plan = container.planRepository.getPlanStateOnce()

        assertEquals("林知远", profile.name)
        assertEquals(5, tasks.size)
        assertEquals(4, assets.accounts.size)
        assertEquals("v1.2", plan.currentVersion)
    }

    @Test
    fun `atomic asset transaction updates account balance and rejects invalid amount`() = runTest {
        container.initialSeed.ensureSeeded()
        val initialAssets = container.assetRepository.getAssetStateOnce()
        val wechatBefore = initialAssets.accounts.first { it.id == "acc_wechat" }.balance

        val invalidRes = container.recordTransactionUseCase("无效消费", "餐饮", "acc_wechat", -10.0, false)
        assertTrue(invalidRes is AppResult.Failure)

        val validRes = container.recordTransactionUseCase("健康轻食", "餐饮", "acc_wechat", 52.50, false)
        assertTrue(validRes is AppResult.Success)

        val updatedAssets = container.assetRepository.getAssetStateOnce()
        val wechatAfter = updatedAssets.accounts.first { it.id == "acc_wechat" }.balance
        assertEquals(wechatBefore - 52.50, wechatAfter, 0.001)
    }

    @Test
    fun `plan maintenance application increments version and writes record atomically`() = runTest {
        container.initialSeed.ensureSeeded()
        val planBefore = container.planRepository.getPlanStateOnce()
        val eval = container.evaluatePlanAdjustmentUseCase(
            currentPlan = planBefore,
            dateLabel = "12月26日 (周四)",
            reasonCategory = "外出/聚餐",
            explanation = "朋友聚会"
        )
        assertTrue(eval is AppResult.Success)

        val applyRes = container.applyPlanMaintenanceUseCase((eval as AppResult.Success).data)
        assertTrue(applyRes is AppResult.Success)
        assertEquals("v1.3", (applyRes as AppResult.Success).data)

        val planAfter = container.planRepository.getPlanStateOnce()
        assertEquals("v1.3", planAfter.currentVersion)
        assertEquals(planBefore.maintenanceRecords.size + 1, planAfter.maintenanceRecords.size)
    }

    @Test
    fun `AI tool registry strictly enforces persisted module permissions`() = runTest {
        container.initialSeed.ensureSeeded()

        // Default seed sets assets.canWrite = false
        val blocked = container.toolRegistry.invokeGuarded("assets.record_expense", mapOf("amountYuan" to "48"))
        assertTrue(blocked is AppResult.Failure)
        assertTrue((blocked as AppResult.Failure).error is DayOsError.PermissionDenied)

        // Grant write permission and verify tool now succeeds
        container.aiSettingsRepository.updateModulePermission("assets", canWrite = true)
        val allowed = container.toolRegistry.invokeGuarded("assets.record_expense", mapOf("amountYuan" to "48"))
        assertTrue(allowed is AppResult.Success)
    }

    @Test
    fun `model API keys are stored via LocalSecretStore and never plaintext in Room`() = runTest {
        container.initialSeed.ensureSeeded()
        val rawKey = "sk-test-super-secret-9988"

        val saveRes = container.aiSettingsRepository.updateModelConfig(
            role = ModelRole.CHAT,
            providerType = ModelProviderType.THIRD_PARTY,
            baseUrl = "https://api.example.com/v1",
            apiKey = rawKey,
            modelName = "custom-model"
        )
        assertTrue(saveRes is AppResult.Success)

        val dbRow = container.database.aiAndBackupDao().getModelConfigOnce(ModelRole.CHAT.name)!!
        assertFalse(dbRow.secretKeyRef.contains("super-secret"))
        assertEquals(rawKey, container.secretStore.readSecret(dbRow.secretKeyRef))
    }

    @Test
    fun `saving GPS workout session persists route in Room and syncs daily exercise calories`() = runTest {
        container.initialSeed.ensureSeeded()
        val bodyBefore = container.bodyRepository.getBodyStateOnce()

        val telemetry = LiveWorkoutTelemetry(
            isTracking = false,
            activityType = "户外慢跑",
            motionState = MotionState.RUNNING,
            elapsedSeconds = 1200L,
            distanceMeters = 2450.0,
            steps = 2800,
            estimatedKcal = 180,
            routePoints = listOf(
                GpsPoint(31.2304, 121.4737, 2.4f, 6f, 1000L),
                GpsPoint(31.2344, 121.4767, 2.7f, 5f, 2000L)
            )
        )
        val res = container.bodyRepository.saveWorkoutSession(telemetry)
        assertTrue(res is AppResult.Success)

        val sessions = container.bodyRepository.observeWorkoutSessions().first()
        assertEquals(1, sessions.size)
        assertEquals("户外慢跑", sessions.first().activityType)
        assertEquals(2450.0, sessions.first().distanceMeters, 0.1)

        val bodyAfter = container.bodyRepository.getBodyStateOnce()
        assertEquals(bodyBefore.burnedCalorieKcal + 180, bodyAfter.burnedCalorieKcal)
    }

    @Test
    fun `health reminder preferences persist hydration goal and sedentary standup reset`() = runTest {
        container.preferencesStore.updateHealthReminderSettings(
            waterGoalMl = 2600,
            waterIntervalMinutes = 60,
            sedentaryThresholdMinutes = 45
        )
        container.preferencesStore.recordStandUpReset(1_700_000_000_000L)

        val prefs = container.preferencesStore.getSnapshot()
        assertEquals(2600, prefs.waterGoalMl)
        assertEquals(60, prefs.waterIntervalMinutes)
        assertEquals(45, prefs.sedentaryThresholdMinutes)
        assertEquals(1_700_000_000_000L, prefs.lastStandUpEpochMs)
    }

    @Test
    fun `RealHttpModelAdapter rejects placeholder domains, invalid URLs, and missing third party keys`() = runTest {
        container.initialSeed.ensureSeeded()

        // Placeholder domain must fail honestly
        container.aiSettingsRepository.updateModelConfig(
            role = ModelRole.VISION,
            providerType = ModelProviderType.THIRD_PARTY,
            baseUrl = "https://api.example-llm.com/v1",
            apiKey = "sk-fake-1234",
            modelName = "fake-vision"
        )
        val placeholderRes = container.aiAgentEngine.testModelEndpoint(ModelRole.VISION)
        assertTrue(placeholderRes is AppResult.Failure)

        // Missing API key for third-party embedding must fail honestly
        container.aiSettingsRepository.updateModelConfig(
            role = ModelRole.EMBEDDING,
            providerType = ModelProviderType.THIRD_PARTY,
            baseUrl = "https://real-looking.invalid/v1",
            apiKey = "",
            modelName = "bge-m3"
        )
        val missingKeyRes = container.aiAgentEngine.testModelEndpoint(ModelRole.EMBEDDING)
        assertTrue(missingKeyRes is AppResult.Failure)

        val settings = container.aiSettingsRepository.getAiSettingsOnce()
        val visionCfg = settings.models.first { it.role == ModelRole.VISION }
        assertFalse(visionCfg.connected)
        assertEquals(0, visionCfg.latencyMs)
    }

    @Test
    fun `sleep monitor session saves stages, score, and snoring audio events in Room`() = runTest {
        container.initialSeed.ensureSeeded()
        val endMs = System.currentTimeMillis()
        val startMs = endMs - 25_200_000L
        val evt = LiveSleepAudioEvent(
            id = "evt_snore_1",
            eventType = "SNORE",
            timestampMs = startMs + 5_000_000L,
            durationSec = 3,
            peakDb = 58,
            clipPath = ""
        )
        val summary = SleepAcousticAnalyzer.computeSessionSummary(
            startedAtMs = startMs,
            endedAtMs = endMs,
            elapsedSeconds = 25_200L,
            quietSeconds = 22_000L,
            activeSoundSeconds = 3_200L,
            snoreCount = 4,
            sleepTalkCount = 1,
            events = listOf(evt)
        )
        val res = container.bodyRepository.saveSleepMonitorSession(summary)
        assertTrue(res is AppResult.Success)

        val body = container.bodyRepository.getBodyStateOnce()
        assertEquals(summary.score, body.sleep.score)
        assertEquals(4, body.sleep.snoreCount)
        assertEquals(1, body.sleep.sleepTalkCount)

        val events = container.bodyRepository.observeSleepAudioEvents().first()
        assertTrue(events.any { it.id == "evt_snore_1" && it.eventType == "SNORE" })
    }

    @Test
    fun `home module visibility toggle persists in DataStore`() = runTest {
        assertFalse(HomeModuleKeys.PLAN_ASSETS in container.preferencesStore.getSnapshot().homeHiddenModules)
        container.preferencesStore.toggleHomeModuleVisibility(HomeModuleKeys.PLAN_ASSETS)
        assertTrue(HomeModuleKeys.PLAN_ASSETS in container.preferencesStore.getSnapshot().homeHiddenModules)
        container.preferencesStore.toggleHomeModuleVisibility(HomeModuleKeys.PLAN_ASSETS)
        assertFalse(HomeModuleKeys.PLAN_ASSETS in container.preferencesStore.getSnapshot().homeHiddenModules)
    }

    @Test
    fun `all 4 Phase-2 extension modules support full Room persistence and project milestone progress`() = runTest {
        container.initialSeed.ensureSeeded()
        val extBefore = container.extensionRepository.observeExtensions().first()
        assertTrue(extBefore.studyItems.isNotEmpty())
        assertTrue(extBefore.diaryEntries.isNotEmpty())
        assertTrue(extBefore.knowledgeNotes.isNotEmpty())
        assertTrue(extBefore.projectItems.isNotEmpty())

        // Study pomodoro
        val studyId = (container.extensionRepository.addStudyItem("算法复盘", "计算机", 100, "重点动态规划") as AppResult.Success).data
        container.extensionRepository.logStudyPomodoro(studyId, 25)

        // Diary & Knowledge
        container.extensionRepository.addDiaryEntry("晚间反思", "今天效率很高", "开心", "复盘")
        container.extensionRepository.addKnowledgeNote("睡眠节律", "健康", "90 分钟周期", "睡眠")

        // Project milestone auto-progress
        val projId = (container.extensionRepository.addProjectItem("测试项目", "验证里程碑", "2027-06-01", listOf("步骤一", "步骤二")) as AppResult.Success).data
        container.extensionRepository.toggleProjectMilestone(projId, 0)

        val extAfter = container.extensionRepository.observeExtensions().first()
        val study = extAfter.studyItems.first { it.id == studyId }
        assertEquals(25, study.completedMinutes)
        assertEquals(1, study.pomodoroCount)

        val proj = extAfter.projectItems.first { it.id == projId }
        assertEquals(50, proj.progressPercent)
        assertEquals("进行中", proj.status)

        container.extensionRepository.toggleProjectMilestone(projId, 1)
        val projDone = container.extensionRepository.observeExtensions().first().projectItems.first { it.id == projId }
        assertEquals(100, projDone.progressPercent)
        assertEquals("已完成", projDone.status)
    }

    @Test
    fun `Room v4 persists custom payment accounts, liabilities, storage box items, and multi-session AI Cabin history`() = runTest {
        container.initialSeed.ensureSeeded()

        // Custom payment account
        val addAcc = container.assetRepository.addAccount("招行储蓄卡", "银行卡", 8800.0, "工资卡")
        assertTrue(addAcc is AppResult.Success)

        // Liability with 3% unified penalty
        val debt = LiabilityItem(
            id = "debt_test_1",
            title = "设备分期",
            totalAmount = 12000.0,
            remainingAmount = 9000.0,
            nextDueDate = "每月18日",
            monthlyPayment = 1050.0,
            totalPeriods = 12,
            paidPeriods = 3,
            principalAmount = 12000.0,
            annualRatePercent = 8.4,
            penaltyRatePercent = 3.0,
            repaymentMethod = "等额本息",
            bankBillNote = "测试账单"
        )
        assertTrue(container.assetRepository.upsertLiability(debt) is AppResult.Success)

        // Physical storage box item
        val boxItem = StorageItem(
            id = "box_test_1",
            name = "Sony WH-1000XM5",
            category = "数码设备",
            location = "书房收纳箱",
            purchasePrice = 2499.0,
            estimatedValue = 1650.0,
            purchaseDate = "2026-05-01",
            status = "在用",
            note = "降噪耳机"
        )
        assertTrue(container.assetRepository.upsertStorageItem(boxItem) is AppResult.Success)

        val assets = container.assetRepository.getAssetStateOnce()
        assertTrue(assets.accounts.any { it.name == "招行储蓄卡" && it.balance == 8800.0 })
        assertTrue(assets.liabilities.any { it.id == "debt_test_1" && it.penaltyRatePercent == 3.0 })
        assertTrue(assets.storageItems.any { it.id == "box_test_1" && it.estimatedValue == 1650.0 })

        // AI Cabin multi-session CRUD
        val createdSid = (container.aiSettingsRepository.createChatSession("每日复盘") as AppResult.Success).data
        container.aiSettingsRepository.renameChatSession(createdSid, "健身与财务复盘")
        val sessions = container.aiSettingsRepository.observeChatSessions().first()
        assertTrue(sessions.any { it.id == createdSid && it.title == "健身与财务复盘" })
    }

    @Test
    fun `ChannelBridgeClient and MOSS-Live realtime probe reject unconfigured or placeholder endpoints honestly`() = runTest {
        container.initialSeed.ensureSeeded()

        // Feishu empty URL must fail
        val channels = container.aiSettingsRepository.getChannelIntegrationsOnce()
        val feishu = channels.first { it.id == "feishu" }
        val feishuProbe = container.channelBridgeClient.testConnection(feishu)
        assertTrue(feishuProbe is AppResult.Failure)

        // Realtime MOSS-Live missing API key must fail honestly
        container.aiSettingsRepository.updateModelConfig(
            role = ModelRole.REALTIME,
            providerType = ModelProviderType.THIRD_PARTY,
            baseUrl = "wss://api.mosi.cn/v1/realtime",
            apiKey = "",
            modelName = "moss-live-1.1"
        )
        val realtimeProbe = container.aiAgentEngine.testModelEndpoint(ModelRole.REALTIME)
        assertTrue(realtimeProbe is AppResult.Failure)
    }

    @Test
    fun `AgentHarnessEngine registers native device tools, streams replies, and gates sensitive actions`() = runTest {
        container.initialSeed.ensureSeeded()
        val tools = container.toolRegistry.registeredTools()
        assertTrue(tools.size >= 20)
        assertTrue(tools.any { it.toolId == "device.read_info" })
        assertTrue(tools.any { it.toolId == "device.launch_app" })
        assertTrue(tools.any { it.toolId == "channel.push_feishu" && it.isSensitive })
        assertTrue(tools.any { it.toolId == "channel.push_wechat_claw" && it.isSensitive })

        // Test device telemetry & permission audit
        val info = container.deviceController.getDeviceInfo()
        assertTrue(info.androidVersion.isNotBlank())
        val perms = container.deviceController.auditPermissions()
        assertTrue(perms.size >= 5)

        // Test streaming turn in AI Cabin session
        val streamedChunks = mutableListOf<String>()
        val turn = container.aiAgentEngine.processSessionMessage(
            sessionId = "session_cabin_main",
            userText = "查看手机电量和设备状态",
            attachment = null,
            onTokenDelta = { streamedChunks += it }
        )
        assertTrue(turn is AppResult.Success)
        assertTrue(streamedChunks.isNotEmpty())
        assertTrue((turn as AppResult.Success).data.replyMessage.toolSteps.isNotEmpty())
    }
}
