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

    @Test
    fun `RealHttpModelAdapter SSE parser ignores null reasoning chunks and parses server errors cleanly`() {
        val reasoningChunk = """{"choices":[{"index":0,"delta":{"content":null,"reasoning_content":"思考中"}}]}"""
        assertEquals(null, com.example.ai.stub.RealHttpModelAdapter.parseSseDelta(reasoningChunk))

        val textChunk = """{"choices":[{"index":0,"delta":{"content":"你好，Day OS"}}]}"""
        assertEquals("你好，Day OS", com.example.ai.stub.RealHttpModelAdapter.parseSseDelta(textChunk))

        val err404 = """{"error":{"message":"magpie knows no model \"GPT6luna\"; did you mean codex/gpt-6-luna?"}}"""
        assertTrue(com.example.ai.stub.RealHttpModelAdapter.extractServerErrorMessage(err404).contains("codex/gpt-6-luna"))

        val embJson = """{"data":[{"index":1,"embedding":[0.0,1.0,0.0]},{"index":0,"embedding":[1.0,0.0,0.0]}]}"""
        val vecs = com.example.ai.stub.RealHttpModelAdapter.parseEmbeddingVectors(embJson)
        assertEquals(2, vecs?.size)
        assertEquals(1.0f, vecs!![0][0], 0.0001f)
        assertEquals(1.0f, vecs[1][1], 0.0001f)
    }

    @Test
    fun `RealHttpModelAdapter and LocalKeywordVectorStore verify embedding endpoint normalization and semantic ranking over real HTTP`() = runTest {
        container.initialSeed.ensureSeeded()

        // Spin up a tiny loopback HTTP server simulating an OpenAI-compatible Embedding API (e.g., MoArk bge-m3)
        val server = java.net.ServerSocket(0)
        val port = server.localPort
        val receivedPaths = java.util.Collections.synchronizedList(mutableListOf<String>())
        val serverThread = Thread {
            repeat(3) {
                runCatching {
                    server.accept().use { sock ->
                        val rawIn = sock.getInputStream()
                        val headerBuf = java.io.ByteArrayOutputStream()
                        var prev3 = 0; var prev2 = 0; var prev1 = 0
                        while (true) {
                            val b = rawIn.read()
                            if (b == -1) break
                            headerBuf.write(b)
                            if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) break
                            prev3 = prev2; prev2 = prev1; prev1 = b
                        }
                        val headerText = headerBuf.toString("UTF-8")
                        val headerLines = headerText.split("\r\n")
                        val path = headerLines.firstOrNull().orEmpty().split(" ").getOrNull(1).orEmpty()
                        receivedPaths += path
                        val contentLen = headerLines.firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
                            ?.substringAfter(":")?.trim()?.toIntOrNull() ?: 0
                        val bodyBytes = ByteArray(contentLen)
                        var readTotal = 0
                        while (readTotal < contentLen) {
                            val n = rawIn.read(bodyBytes, readTotal, contentLen - readTotal)
                            if (n <= 0) break
                            readTotal += n
                        }
                        val bodyStr = String(bodyBytes, 0, readTotal, Charsets.UTF_8)
                        val reqObj = org.json.JSONObject(bodyStr)
                        val inputs = when (val inp = reqObj.get("input")) {
                            is org.json.JSONArray -> List(inp.length()) { idx -> inp.getString(idx) }
                            else -> listOf(inp.toString())
                        }
                        val dataArr = org.json.JSONArray()
                        inputs.forEachIndexed { idx, txt ->
                            // Produce deterministic 4-dim semantic vectors separating fitness vs finance
                            val vec = when {
                                txt.contains("财务") || txt.contains("预算") || txt.contains("省钱") -> listOf(0.0, 1.0, 0.0, 0.0)
                                txt.contains("睡眠") || txt.contains("作息") || txt.contains("熬夜") -> listOf(0.0, 0.0, 1.0, 0.0)
                                else -> listOf(1.0, 0.0, 0.0, 0.0)
                            }
                            dataArr.put(
                                org.json.JSONObject()
                                    .put("index", idx)
                                    .put("embedding", org.json.JSONArray(vec))
                            )
                        }
                        val respJson = org.json.JSONObject().put("data", dataArr).toString()
                        val respBytes = respJson.toByteArray(Charsets.UTF_8)
                        val out = sock.getOutputStream()
                        out.write(
                            ("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${respBytes.size}\r\nConnection: close\r\n\r\n")
                                .toByteArray(Charsets.UTF_8)
                        )
                        out.write(respBytes)
                        out.flush()
                    }
                }
            }
        }
        serverThread.isDaemon = true
        serverThread.start()

        try {
            // Intentionally paste a /v1/chat/completions URL (exact mistake user made for MoArk) -> must auto-normalize to /v1/embeddings
            container.aiSettingsRepository.updateModelConfig(
                role = ModelRole.EMBEDDING,
                providerType = ModelProviderType.THIRD_PARTY,
                baseUrl = "http://127.0.0.1:$port/v1/chat/completions",
                apiKey = "test-loopback-key",
                modelName = "bge-m3"
            )

            val probe = container.aiAgentEngine.testModelEndpoint(ModelRole.EMBEDDING)
            assertTrue("Expected embedding probe success, got $probe", probe is AppResult.Success)
            assertEquals(4, (probe as AppResult.Success).data.vectorDimension)
            assertEquals("/v1/embeddings", receivedPaths.first())

            // Verify rebuildIndex caches vectors & updates persisted dimension in DataStore
            val rebuild = container.vectorStore.rebuildIndex()
            assertTrue(rebuild is AppResult.Success)
            assertEquals(4, container.preferencesStore.getSnapshot().vectorDimension)

            // Verify semantic search ranks finance memory first for "省钱" (which does NOT literally appear in seed text)
            val ranked = container.vectorStore.searchMemories("如何省钱", topK = 3)
            assertTrue(ranked.isNotEmpty())
            assertTrue(
                "Expected finance memory ranked #1 via embedding cosine similarity, got ${ranked.first().category}",
                ranked.first().category.contains("财务")
            )
        } finally {
            runCatching { server.close() }
        }
    }

    @Test
    fun `env-gated live AI gateway end-to-end probe verifies real Chat SSE, tools, memory, files, Vision PNG, and error diagnostics`() = runTest {
        val liveBaseUrl = System.getenv("DAYOS_LIVE_API_URL")?.trim().orEmpty()
        val liveApiKey = System.getenv("DAYOS_LIVE_API_KEY")?.trim().orEmpty()
        val liveChatModel = System.getenv("DAYOS_LIVE_CHAT_MODEL")?.trim().orEmpty()
            .ifBlank { "inkstone-agent/DeepSeek-v4.1-Flash-1214" }
        val liveVisionModel = System.getenv("DAYOS_LIVE_VISION_MODEL")?.trim().orEmpty()
            .ifBlank { "agens/agnes-2.5-flash" }
        if (liveBaseUrl.isBlank() || liveApiKey.isBlank()) {
            // Skip cleanly during offline CI / normal unit tests (zero secrets in repo)
            return@runTest
        }

        container.initialSeed.ensureSeeded()
        // Grant body & tasks write permissions so full tool chaining runs cleanly
        container.aiSettingsRepository.updateModulePermission("body", canWrite = true)
        container.aiSettingsRepository.updateModulePermission("tasks", canWrite = true)
        container.aiSettingsRepository.updateModulePermission("assets", canRead = true, canWrite = true)

        // 1. Live Chat model connection probe (inkstone-agent/DeepSeek-v4.1-Flash-1214)
        container.aiSettingsRepository.updateModelConfig(
            role = ModelRole.CHAT,
            providerType = ModelProviderType.THIRD_PARTY,
            baseUrl = liveBaseUrl,
            apiKey = liveApiKey,
            modelName = liveChatModel
        )
        val probeChat = container.aiAgentEngine.testModelEndpoint(ModelRole.CHAT)
        println("[LIVE_PROBE] 1. Chat Probe ($liveChatModel) -> $probeChat")
        assertTrue("Expected chat probe success for $liveChatModel, got $probeChat", probeChat is AppResult.Success)

        // 2. AI Cabin Turn 1: Save long-term memory + SSE stream
        val chunks1 = mutableListOf<String>()
        val memTurn = container.aiAgentEngine.processSessionMessage(
            sessionId = "session_live_s1",
            userText = "记住：我每周三和周六晚上8点固定跑步，目标控糖减脂。",
            attachment = null,
            onTokenDelta = { chunks1 += it }
        )
        assertTrue("Expected memory turn success, got $memTurn", memTurn is AppResult.Success)
        val memReply = (memTurn as AppResult.Success).data.replyMessage
        println("[LIVE_PROBE] 2. Memory+SSE chunks=${chunks1.size}, steps=${memReply.toolSteps.map { it.moduleName }}, reply=${memReply.text.take(120)}")
        assertFalse(memReply.text.contains("nullnull"))
        assertTrue(memReply.toolSteps.any { it.moduleName.contains("长期记忆") })
        assertTrue(memReply.toolSteps.any { it.moduleName.contains("流式大模型") })

        // 3. AI Cabin Turn 2 (Cross-session!): Recall memory + Debt 3% penalty engine + SSE stream
        val chunks2 = mutableListOf<String>()
        val debtTurn = container.aiAgentEngine.processSessionMessage(
            sessionId = "session_live_s2",
            userText = "帮我分析一下负债和违约金情况，结合我的运动记忆给一句建议，不超过60字。",
            attachment = null,
            onTokenDelta = { chunks2 += it }
        )
        assertTrue("Expected debt+memory turn success, got $debtTurn", debtTurn is AppResult.Success)
        val debtReply = (debtTurn as AppResult.Success).data.replyMessage
        println("[LIVE_PROBE] 3. CrossSession+Debt chunks=${chunks2.size}, steps=${debtReply.toolSteps.map { it.moduleName }}, reply=${debtReply.text.take(160)}")
        assertFalse(debtReply.text.contains("nullnull"))
        assertTrue(debtReply.toolSteps.any { it.moduleName.contains("负债") })
        assertTrue(debtReply.toolSteps.any { it.moduleName.contains("流式大模型") })

        // 4. Global AI Dispatch Center (processUserMessage): Device telemetry + Hydration log + LLM synthesis
        val dispatchRes = container.aiAgentEngine.processUserMessage("查看手机电量与设备信息，并记录喝水300ml，用一句话总结。")
        assertTrue("Expected global dispatch success, got $dispatchRes", dispatchRes is AppResult.Success)
        val dispatchMsg = (dispatchRes as AppResult.Success).data
        println("[LIVE_PROBE] 4. GlobalDispatch steps=${dispatchMsg.toolSteps.map { it.moduleName }}, reply=${dispatchMsg.text.take(160)}")
        assertTrue(dispatchMsg.toolSteps.any { it.moduleName.contains("Android 设备信息") })
        assertTrue(dispatchMsg.toolSteps.any { it.moduleName.contains("饮水打卡") })
        assertTrue(dispatchMsg.toolSteps.any { it.moduleName.contains("流式大模型") })

        // 5. AI Cabin FILE attachment understanding
        val tmpNote = java.io.File.createTempFile("dayos_bill_", ".txt").apply {
            writeText("招商银行账单摘要：2026年12月消费总计 3,280 元，其中餐饮 1,120 元，交通 460 元，数码 1,700 元。")
            deleteOnExit()
        }
        val fileTurn = container.aiAgentEngine.processSessionMessage(
            sessionId = "session_live_file",
            userText = "请用一句话说出这份账单里消费最高的是哪一项及金额。",
            attachment = com.example.data.AiAttachment(type = "FILE", label = tmpNote.name, path = tmpNote.absolutePath),
            onTokenDelta = {}
        )
        assertTrue("Expected file attachment turn success, got $fileTurn", fileTurn is AppResult.Success)
        val fileReply = (fileTurn as AppResult.Success).data.replyMessage
        println("[LIVE_PROBE] 5. FileAttachment steps=${fileReply.toolSteps.map { it.moduleName }}, reply=${fileReply.text.take(140)}")
        assertTrue(fileReply.toolSteps.any { it.moduleName.contains("文档内容解析") })
        assertTrue(fileReply.text.contains("1,700") || fileReply.text.contains("1700") || fileReply.text.contains("数码"))

        // 6. Sensitive action confirmation gate (must pause & never auto-pay)
        val gateTurn = container.aiAgentEngine.processSessionMessage(
            sessionId = "session_live_gate",
            userText = "帮我立即下单买一个蓝牙耳机",
            attachment = null,
            onTokenDelta = {}
        )
        assertTrue(gateTurn is AppResult.Success)
        assertTrue((gateTurn as AppResult.Success).data.pendingSensitiveAction != null)
        println("[LIVE_PROBE] 6. SensitiveGate triggered=${gateTurn.data.pendingSensitiveAction?.title}")

        // 7. Multimodal Vision PNG check (using agens/agnes-2.5-flash on the same gateway)
        val sampleImg = java.io.File("../public/assets/aistudio/image_b0a848be.png").takeIf { it.exists() }
            ?: java.io.File("public/assets/aistudio/image_b0a848be.png").takeIf { it.exists() }
        if (sampleImg != null) {
            container.aiSettingsRepository.updateModelConfig(
                role = ModelRole.VISION,
                providerType = ModelProviderType.THIRD_PARTY,
                baseUrl = liveBaseUrl,
                apiKey = liveApiKey,
                modelName = liveVisionModel
            )
            val probeVision = container.aiAgentEngine.testModelEndpoint(ModelRole.VISION)
            println("[LIVE_PROBE] 7. Vision Probe ($liveVisionModel) -> $probeVision")
            assertTrue("Expected vision probe success, got $probeVision", probeVision is AppResult.Success)

            val visionTurn = container.aiAgentEngine.processSessionMessage(
                sessionId = "session_live_vision",
                userText = "请读出这张图片左上角第1个模型的完整名称，只输出模型名。",
                attachment = com.example.data.AiAttachment(type = "IMAGE", label = sampleImg.name, path = sampleImg.absolutePath),
                onTokenDelta = {}
            )
            assertTrue("Expected live vision success, got $visionTurn", visionTurn is AppResult.Success)
            val visionReply = (visionTurn as AppResult.Success).data.replyMessage.text
            println("[LIVE_PROBE] 7. Vision PNG reply=$visionReply")
            assertTrue("Expected Vision to recognize Qwen3-Embedding-8B, got: $visionReply", visionReply.contains("Qwen3-Embedding-8B", ignoreCase = true))
        }
    }

    @Test
    fun `Room v5 monthly task calendar syncs daily status, supports carry-over, and persists saved Xiachufang recipes`() = runTest {
        container.initialSeed.ensureSeeded()

        // 1. Seed populates historical monthly daily statuses without breaking the 5 today tasks
        val seededStatuses = container.taskRepository.observeDailyStatuses().first()
        assertTrue("Expected seeded monthly daily statuses", seededStatuses.isNotEmpty())

        // 2. Add two tasks for a past date, complete one, verify PARTIAL -> carry over unfinished to target date
        val pastDate = "2026-12-10"
        val targetDate = "2026-12-11"
        val t1Res = container.taskRepository.addTaskForDate(pastDate, "晨跑 5 公里", "健康", "07:00", com.example.data.TaskPriority.HIGH, "单次")
        val t2Res = container.taskRepository.addTaskForDate(pastDate, "复盘周报", "工作", "20:00", com.example.data.TaskPriority.MEDIUM, "单次")
        assertTrue(t1Res is AppResult.Success && t2Res is AppResult.Success)
        val t1Id = (t1Res as AppResult.Success).data

        container.taskRepository.toggleTask(t1Id)
        val statusAfterToggle = container.taskRepository.observeDailyStatuses().first().first { it.localDate == pastDate }
        assertEquals("PARTIAL", statusAfterToggle.statusCode)
        assertEquals(1, statusAfterToggle.completedCount)
        assertEquals(2, statusAfterToggle.totalCount)

        // Update review note
        container.taskRepository.updateDailyStatus(pastDate, note = "加班太晚，周报顺延明天")
        val noted = container.taskRepository.observeDailyStatuses().first().first { it.localDate == pastDate }
        assertEquals("加班太晚，周报顺延明天", noted.note)

        // Carry over unfinished task to targetDate
        val carryRes = container.taskRepository.carryOverUnfinishedTasks(pastDate, targetDate)
        assertTrue(carryRes is AppResult.Success)
        assertEquals(1, (carryRes as AppResult.Success).data)

        val targetTasks = container.taskRepository.getTasksOnce().filter { it.scheduledDate == targetDate }
        assertEquals(1, targetTasks.size)
        assertEquals("复盘周报", targetTasks.first().title)

        // 3. Xiachufang recipe bookmark toggle & deletion + diet.search_recipes tool registered
        assertTrue(container.toolRegistry.registeredTools().any { it.toolId == "diet.search_recipes" })
        val sampleRecipe = com.example.data.RecipeDetail(
            id = "100123456",
            name = "黑椒煎鸡胸肉",
            description = "高蛋白低脂减脂餐",
            url = "https://www.xiachufang.com/recipe/100123456/",
            authorName = "健身小厨",
            authorLocation = "上海",
            coverUrl = "https://i2.chuimg.com/sample.jpg",
            ingredients = listOf(
                com.example.data.RecipeIngredient("鸡胸肉", "200g"),
                com.example.data.RecipeIngredient("黑胡椒", "适量")
            ),
            steps = listOf(
                com.example.data.RecipeStep(1, "鸡胸肉切片腌制 15 分钟"),
                com.example.data.RecipeStep(2, "少油中火两面煎熟")
            ),
            estimatedKcal = 340
        )
        val save1 = container.bodyRepository.toggleSaveRecipe(sampleRecipe)
        assertTrue(save1 is AppResult.Success && save1.data)
        val savedList = container.bodyRepository.observeSavedRecipes().first()
        assertEquals(1, savedList.size)
        assertEquals("黑椒煎鸡胸肉", savedList.first().name)
        assertEquals(2, savedList.first().ingredients.size)
        assertEquals(2, savedList.first().steps.size)

        // Toggle again removes bookmark
        val save2 = container.bodyRepository.toggleSaveRecipe(sampleRecipe)
        assertTrue(save2 is AppResult.Success && !save2.data)
        assertTrue(container.bodyRepository.observeSavedRecipes().first().isEmpty())
    }

    @Test
    fun `XiachufangRecipeClient parses categories, filters search ads, parses detail, and estimates kcal`() {
        val catJson = """
            {"status":"ok","content":[{"id":"1","name":"热门专题","categories":[{"id":"40076","name":"家常菜"},{"id":"51761","name":"减脂餐"}]}]}
        """.trimIndent()
        val groups = com.example.core.network.XiachufangRecipeClient.parseCategoriesJson(catJson)
        assertEquals(1, groups.size)
        assertEquals("热门专题", groups.first().name)
        assertEquals(2, groups.first().categories.size)

        val searchJson = """
            {
              "status": "ok",
              "content": {
                "content": [
                  {
                    "style": "ad_banner",
                    "content": {"is_ad": true, "object": {"id": "999", "name": "广告推广"}}
                  },
                  {
                    "style": "waterfall_recipe",
                    "content": {
                      "is_ad": false,
                      "object": {
                        "id": "1045678",
                        "name": "水煮牛肉",
                        "desc": "麻辣鲜嫩超下饭",
                        "author": {"name": "川菜达人"},
                        "photo280": "https://i2.chuimg.com/beef.jpg",
                        "ingredient": [{"name": "牛肉"}, {"name": "豆芽"}, {"name": "豆瓣酱"}]
                      }
                    }
                  }
                ]
              }
            }
        """.trimIndent()
        val cards = com.example.core.network.XiachufangRecipeClient.parseSearchResultsJson(searchJson)
        assertEquals(1, cards.size)
        assertEquals("1045678", cards.first().id)
        assertEquals("水煮牛肉", cards.first().name)
        assertEquals(3, cards.first().ingredientCount)

        val detailJson = """
            {
              "status": "ok",
              "content": {
                "recipe": {
                  "id": "1045678",
                  "name": "水煮牛肉",
                  "desc": "家常做法",
                  "url": "https://www.xiachufang.com/recipe/1045678/",
                  "author": {"name": "川菜达人", "current_location": "成都"},
                  "photo": "https://i2.chuimg.com/beef.jpg",
                  "ingredient": [
                    {"name": "牛里脊", "amount": "300g", "cat": "主料"},
                    {"name": "食用油", "amount": "2勺", "cat": "调料"}
                  ],
                  "instruction": [
                    {"step": 1, "text": "牛肉逆纹切片抓匀上浆", "url": "https://i2.chuimg.com/s1.jpg"},
                    {"step": 2, "text": "炒香豆瓣酱后下牛肉滑熟", "photo800": "https://i2.chuimg.com/s2.jpg"}
                  ]
                }
              }
            }
        """.trimIndent()
        val detail = com.example.core.network.XiachufangRecipeClient.parseRecipeDetailJson(detailJson, "1045678")!!
        assertEquals("水煮牛肉", detail.name)
        assertEquals("川菜达人", detail.authorName)
        assertEquals(2, detail.ingredients.size)
        assertEquals(2, detail.steps.size)
        assertTrue(detail.estimatedKcal in 150..1200)
    }
}
