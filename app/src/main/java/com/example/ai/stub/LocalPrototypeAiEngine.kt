package com.example.ai.stub

import com.example.ai.contract.AiAgentEngine
import com.example.ai.contract.AssembledContext
import com.example.ai.contract.ChatTurn
import com.example.ai.contract.ContextAssembler
import com.example.ai.contract.ModelAdapter
import com.example.ai.contract.ModelConnectionCheck
import com.example.ai.contract.ToolRegistry
import com.example.ai.contract.VectorStore
import com.example.core.common.IdGenerator
import com.example.core.result.AppResult
import com.example.core.result.DayOsError
import com.example.core.security.LocalSecretStore
import com.example.data.AiActionCard
import com.example.data.AiMessage
import com.example.data.AiToolStep
import com.example.data.MemoryEntry
import com.example.data.ModelEndpointConfig
import com.example.data.ModelProviderType
import com.example.data.ModelRole
import com.example.domain.repository.AiSettingsRepository
import com.example.domain.repository.ProfileRepository
import com.example.domain.repository.TaskRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Local semantic/keyword VectorStore over persisted Room memories.
 * Ready to pair with real embedding endpoint vectors when configured.
 */
class LocalKeywordVectorStore(
    private val aiSettingsRepository: AiSettingsRepository
) : VectorStore {
    override suspend fun searchMemories(query: String, topK: Int): List<MemoryEntry> {
        val all = aiSettingsRepository.getAiSettingsOnce().memories
        if (query.isBlank()) return all.take(topK)
        val tokens = query.lowercase().split(" ", "，", "。", "、", ",", ".").filter { it.length >= 2 }
        val scored = all.sortedByDescending { mem ->
            var score = if (mem.pinned) 2 else 0
            if (query.contains("聚餐") || query.contains("计划")) {
                if (mem.category.contains("计划")) score += 5
            }
            if (query.contains("睡眠") || query.contains("身体") || query.contains("体重") || query.contains("打鼾")) {
                if (mem.category.contains("身体") || mem.category.contains("作息")) score += 5
            }
            if (query.contains("预算") || query.contains("资产") || query.contains("支出") || query.contains("负债")) {
                if (mem.category.contains("财务")) score += 5
            }
            if (mem.content.contains(query, ignoreCase = true)) score += 6
            tokens.forEach { tok ->
                if (mem.content.lowercase().contains(tok)) score += 3
                if (mem.category.lowercase().contains(tok)) score += 2
            }
            score
        }
        return scored.take(topK)
    }

    override suspend fun rebuildIndex(): AppResult<Int> = aiSettingsRepository.rebuildVectorIndex()
}

class LocalContextAssembler(
    private val vectorStore: VectorStore,
    private val aiSettingsRepository: AiSettingsRepository
) : ContextAssembler {
    override suspend fun assembleForQuery(query: String): AssembledContext {
        val settings = aiSettingsRepository.getAiSettingsOnce()
        val matched = vectorStore.searchMemories(query, topK = 4)
        val allowed = settings.permissions.filter { it.canRead }.map { it.moduleId }
        return AssembledContext(
            matchedMemories = matched,
            allowedModules = allowed,
            tokenBudget = settings.contextTokenBudget,
            transferDisclosureRequired = settings.showTransferDisclosure
        )
    }
}

/**
 * Real OkHttp ModelAdapter performing genuine network connectivity, WebSocket handshake (for MOSS-Live),
 * Embedding JSON verification, standard chat completions, SSE streaming, and multimodal vision calls.
 * Never fakes a passing result for invalid URLs, unreachable servers, placeholder domains, or missing keys.
 */
class RealHttpModelAdapter(
    private val secretStore: LocalSecretStore
) : ModelAdapter {

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    override suspend fun testConnection(config: ModelEndpointConfig): AppResult<ModelConnectionCheck> =
        withContext(Dispatchers.IO) {
            val base = config.baseUrl.trim().trimEnd('/')
            val model = config.modelName.trim()

            val parsedUri = runCatching { URI(base) }.getOrNull()
            val scheme = parsedUri?.scheme?.lowercase()
            val validScheme = if (config.role == ModelRole.REALTIME) {
                scheme == "wss" || scheme == "ws" || scheme == "https" || scheme == "http"
            } else {
                scheme == "http" || scheme == "https"
            }
            if (parsedUri == null || !validScheme || parsedUri.host.isNullOrBlank()) {
                val expected = if (config.role == ModelRole.REALTIME) "wss(s):// 或 http(s)://" else "http(s)://"
                return@withContext AppResult.Failure(DayOsError.Validation("无效的 API 地址，请填写完整的 $expected 域名或 IP"))
            }
            if (model.isBlank()) {
                return@withContext AppResult.Failure(DayOsError.Validation("模型名称不能为空"))
            }
            if (parsedUri.host.equals("api.example-llm.com", ignoreCase = true) ||
                parsedUri.host.equals("example.com", ignoreCase = true)
            ) {
                return@withContext AppResult.Failure(DayOsError.Validation("当前为示例占位地址，请替换为真实的模型服务地址"))
            }

            val secretRef = "secret_model_${config.role.name.lowercase()}"
            val rawKey = secretStore.readSecret(secretRef).orEmpty().trim()
            val isThirdParty = config.providerType == ModelProviderType.THIRD_PARTY
            if (isThirdParty && (rawKey.isBlank() || isPlaceholderSecret(rawKey))) {
                return@withContext AppResult.Failure(DayOsError.Validation("第三方接口缺少有效 API Key，请先填写后再测试"))
            }

            // WebSocket probe for MOSS-Live / Realtime endpoints
            if (config.role == ModelRole.REALTIME && (scheme == "wss" || scheme == "ws")) {
                return@withContext probeRealtimeWebSocket(base, model, rawKey)
            }

            val isEmbedding = config.role == ModelRole.EMBEDDING
            val targetUrl = when {
                isEmbedding && base.endsWith("/embeddings") -> base
                isEmbedding -> "$base/embeddings"
                base.endsWith("/models") -> base
                else -> "$base/models"
            }

            val reqBuilder = Request.Builder()
                .url(targetUrl)
                .header("Accept", "application/json")
            if (rawKey.isNotBlank() && !isPlaceholderSecret(rawKey)) {
                reqBuilder.header("Authorization", "Bearer $rawKey")
            }
            if (isEmbedding) {
                val payload = JSONObject()
                    .put("model", model)
                    .put("input", "dayos health ping")
                    .toString()
                reqBuilder.post(payload.toRequestBody(jsonMediaType))
            } else {
                reqBuilder.get()
            }

            val startNs = System.nanoTime()
            try {
                httpClient.newCall(reqBuilder.build()).execute().use { response ->
                    val code = response.code
                    val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
                    val responseText = response.body?.string()?.take(500).orEmpty()
                    when {
                        code in 200..299 -> {
                            if (isEmbedding && !responseText.contains("embedding") && !responseText.contains("data")) {
                                return@withContext AppResult.Failure(
                                    DayOsError.Validation("向量接口返回了 HTTP $code，但响应不是有效的 Embedding JSON")
                                )
                            }
                            AppResult.Success(
                                ModelConnectionCheck(
                                    connected = true,
                                    latencyMs = latencyMs,
                                    message = "真实连通 · HTTP $code · ${latencyMs}ms"
                                )
                            )
                        }
                        code == 401 || code == 403 -> {
                            AppResult.Failure(DayOsError.Validation("认证失败 (HTTP $code)：API Key 无效或无权限"))
                        }
                        code == 404 -> {
                            AppResult.Failure(DayOsError.Validation("接口路径不存在 (HTTP 404)：请检查 Base URL 是否包含 /v1"))
                        }
                        else -> {
                            AppResult.Failure(DayOsError.Unexpected("服务端返回错误 HTTP $code"))
                        }
                    }
                }
            } catch (ex: java.net.UnknownHostException) {
                AppResult.Failure(DayOsError.Validation("域名无法解析：${parsedUri.host}（请检查地址或网络）"))
            } catch (ex: java.net.ConnectException) {
                val hint = if (parsedUri.host == "127.0.0.1" || parsedUri.host == "localhost") {
                    "本机端口未启动服务（${parsedUri.host}:${parsedUri.port.takeIf { it > 0 } ?: 80} 拒绝连接）"
                } else {
                    "服务器拒绝连接：${ex.message ?: "ConnectException"}"
                }
                AppResult.Failure(DayOsError.Validation(hint))
            } catch (ex: java.net.SocketTimeoutException) {
                AppResult.Failure(DayOsError.Validation("连接超时 (>6s)，请检查地址、防火墙或代理配置"))
            } catch (ex: Exception) {
                AppResult.Failure(DayOsError.Unexpected("连接失败：${ex.message ?: ex.javaClass.simpleName}"))
            }
        }

    private suspend fun probeRealtimeWebSocket(
        baseUrl: String,
        model: String,
        rawKey: String
    ): AppResult<ModelConnectionCheck> {
        val fullUrl = if (baseUrl.contains("model=")) baseUrl else "$baseUrl?model=$model"
        val reqBuilder = Request.Builder().url(fullUrl)
        if (rawKey.isNotBlank() && !isPlaceholderSecret(rawKey)) {
            reqBuilder.header("Authorization", "Bearer $rawKey")
        }
        val deferred = CompletableDeferred<AppResult<ModelConnectionCheck>>()
        val startNs = System.nanoTime()
        val ws = httpClient.newWebSocket(reqBuilder.build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val latency = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
                deferred.complete(
                    AppResult.Success(
                        ModelConnectionCheck(
                            connected = true,
                            latencyMs = latency,
                            message = "WebSocket 握手成功 · ${latency}ms"
                        )
                    )
                )
                webSocket.close(1000, "probe_complete")
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val code = response?.code
                val msg = when {
                    code == 401 || code == 403 -> "WebSocket 认证失败 (HTTP $code)：请检查 MOSS-Live API Key"
                    code != null -> "WebSocket 握手被拒绝 (HTTP $code)：${t.message ?: ""}"
                    else -> "WebSocket 无法连接：${t.message ?: t.javaClass.simpleName}"
                }
                deferred.complete(AppResult.Failure(DayOsError.Validation(msg)))
            }
        })
        return withTimeoutOrNull(6500L) { deferred.await() } ?: run {
            ws.cancel()
            AppResult.Failure(DayOsError.Validation("WebSocket 握手超时 (>6.5s)，请检查地址与网络"))
        }
    }

    override suspend fun generateText(
        config: ModelEndpointConfig,
        systemPrompt: String,
        userPrompt: String
    ): AppResult<String> = streamGenerateText(
        config = config,
        systemPrompt = systemPrompt,
        history = emptyList(),
        userPrompt = userPrompt,
        imageBase64Jpeg = null,
        onTokenDelta = {}
    )

    override suspend fun streamGenerateText(
        config: ModelEndpointConfig,
        systemPrompt: String,
        history: List<ChatTurn>,
        userPrompt: String,
        imageBase64Jpeg: String?,
        onTokenDelta: suspend (String) -> Unit
    ): AppResult<String> = withContext(Dispatchers.IO) {
        if (!config.connected) {
            return@withContext AppResult.Failure(DayOsError.Validation("尚未通过真实模型连通测试"))
        }
        val base = config.baseUrl.trim().trimEnd('/')
        val targetUrl = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val secretRef = "secret_model_${config.role.name.lowercase()}"
        val rawKey = secretStore.readSecret(secretRef).orEmpty().trim()

        val messagesArray = JSONArray()
        messagesArray.put(JSONObject().put("role", "system").put("content", systemPrompt))
        history.takeLast(10).forEach { turn ->
            messagesArray.put(JSONObject().put("role", turn.role).put("content", turn.content))
        }
        if (!imageBase64Jpeg.isNullOrBlank()) {
            val parts = JSONArray()
                .put(JSONObject().put("type", "text").put("text", userPrompt))
                .put(
                    JSONObject()
                        .put("type", "image_url")
                        .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$imageBase64Jpeg"))
                )
            messagesArray.put(JSONObject().put("role", "user").put("content", parts))
        } else {
            messagesArray.put(JSONObject().put("role", "user").put("content", userPrompt))
        }

        val payload = JSONObject()
            .put("model", config.modelName)
            .put("messages", messagesArray)
            .put("temperature", 0.45)
            .put("stream", true)
            .toString()

        val reqBuilder = Request.Builder()
            .url(targetUrl)
            .post(payload.toRequestBody(jsonMediaType))
            .header("Accept", "text/event-stream, application/json")
        if (rawKey.isNotBlank() && !isPlaceholderSecret(rawKey)) {
            reqBuilder.header("Authorization", "Bearer $rawKey")
        }

        try {
            httpClient.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext AppResult.Failure(
                        DayOsError.Unexpected("模型调用失败 HTTP ${response.code}")
                    )
                }
                val contentType = response.header("Content-Type").orEmpty().lowercase()
                val bodyStream = response.body?.byteStream()
                    ?: return@withContext AppResult.Failure(DayOsError.Unexpected("模型响应体为空"))

                if (contentType.contains("text/event-stream")) {
                    val full = StringBuilder()
                    BufferedReader(InputStreamReader(bodyStream, Charsets.UTF_8)).use { reader ->
                        var line: String? = reader.readLine()
                        while (line != null) {
                            val trimmed = line.trim()
                            if (trimmed.startsWith("data:")) {
                                val data = trimmed.removePrefix("data:").trim()
                                if (data == "[DONE]") break
                                val delta = parseSseDelta(data)
                                if (!delta.isNullOrEmpty()) {
                                    full.append(delta)
                                    onTokenDelta(delta)
                                }
                            }
                            line = reader.readLine()
                        }
                    }
                    val finalResult = full.toString().trim()
                    if (finalResult.isBlank()) {
                        AppResult.Failure(DayOsError.Unexpected("流式响应未返回有效文本"))
                    } else {
                        AppResult.Success(finalResult)
                    }
                } else {
                    val rawJson = BufferedReader(InputStreamReader(bodyStream, Charsets.UTF_8)).use { it.readText() }
                    val extracted = parseNonStreamContent(rawJson)
                    if (extracted.isNullOrBlank()) {
                        AppResult.Failure(DayOsError.Unexpected("无法解析模型返回内容"))
                    } else {
                        onTokenDelta(extracted)
                        AppResult.Success(extracted)
                    }
                }
            }
        } catch (ex: Exception) {
            AppResult.Failure(DayOsError.Unexpected("模型调用异常：${ex.message ?: ex.javaClass.simpleName}"))
        }
    }

    private fun parseSseDelta(jsonStr: String): String? = runCatching {
        val obj = JSONObject(jsonStr)
        val choices = obj.optJSONArray("choices") ?: return null
        if (choices.length() == 0) return null
        val first = choices.getJSONObject(0)
        val delta = first.optJSONObject("delta")
        val content = delta?.optString("content", "")
        if (!content.isNullOrEmpty()) content else first.optJSONObject("message")?.optString("content", "")
    }.getOrNull()

    private fun parseNonStreamContent(jsonStr: String): String? = runCatching {
        val obj = JSONObject(jsonStr)
        val choices = obj.optJSONArray("choices") ?: return null
        if (choices.length() == 0) return null
        choices.getJSONObject(0).optJSONObject("message")?.optString("content")
    }.getOrNull()

    private fun isPlaceholderSecret(rawKey: String): Boolean {
        return rawKey == "local-vision-unconfigured" ||
            rawKey == "local-ollama-no-key" ||
            rawKey == "moss-live-unconfigured"
    }
}

/**
 * Legacy prototype engine retained for unit test compatibility.
 * Production Day OS uses [com.example.ai.harness.AgentHarnessEngine].
 */
class LocalPrototypeAiEngine(
    private val aiSettingsRepository: AiSettingsRepository,
    private val profileRepository: ProfileRepository,
    private val taskRepository: TaskRepository,
    private val toolRegistry: ToolRegistry,
    private val contextAssembler: ContextAssembler,
    private val modelAdapter: ModelAdapter
) : AiAgentEngine {

    override suspend fun processUserMessage(userText: String): AppResult<AiMessage> {
        val trimmed = userText.trim()
        if (trimmed.isEmpty()) {
            return AppResult.Failure(DayOsError.Validation("消息内容不能为空"))
        }

        val userMsg = AiMessage(
            id = IdGenerator.newId("msg"),
            isUser = true,
            text = trimmed,
            timeLabel = "刚刚"
        )
        aiSettingsRepository.saveChatMessage(userMsg)

        val ctx = contextAssembler.assembleForQuery(trimmed)
        val steps = mutableListOf<AiToolStep>()
        if (ctx.matchedMemories.isNotEmpty()) {
            steps += AiToolStep("本地记忆库", "检索到 ${ctx.matchedMemories.size} 条相关记忆：${ctx.matchedMemories.first().category}")
        }

        val chatCfg = aiSettingsRepository.getAiSettingsOnce().models.firstOrNull { it.role == ModelRole.CHAT }
        if (chatCfg != null && chatCfg.connected) {
            val profile = profileRepository.getProfileOnce()
            val pendingCount = taskRepository.getTasksOnce().count { !it.completed }
            val sysPrompt = "你是 Day OS 本地个人生活助手。用户：${profile.name}，目标：${profile.primaryGoal}，今日待办剩余 $pendingCount 项。回答简洁实用。"
            when (val llmRes = modelAdapter.generateText(chatCfg, sysPrompt, trimmed)) {
                is AppResult.Success -> {
                    steps += AiToolStep("外部/本地模型", "已由 ${chatCfg.modelName} 生成回复")
                    val aiMsg = AiMessage(
                        id = IdGenerator.newId("msg"),
                        isUser = false,
                        text = llmRes.data,
                        timeLabel = "刚刚",
                        toolSteps = steps
                    )
                    aiSettingsRepository.saveChatMessage(aiMsg)
                    return AppResult.Success(aiMsg)
                }
                is AppResult.Failure -> {
                    steps += AiToolStep("模型回退", "远程接口暂不可达，已切换本地指令引擎")
                }
            }
        }

        val reply: AiMessage = when {
            trimmed.contains("聚餐") || trimmed.contains("计划") || trimmed.contains("调整") -> {
                when (val toolRes = toolRegistry.invokeGuarded("plan.read_status")) {
                    is AppResult.Success -> {
                        steps += AiToolStep("计划维护模块", toolRes.data.summary)
                        val stability = toolRes.data.payload["stability"] ?: "92"
                        val rem = toolRes.data.payload["remainingAdjustments"] ?: "1"
                        AiMessage(
                            id = IdGenerator.newId("msg"),
                            isUser = false,
                            text = "已通过计划维护工具校验本地计划：当前稳定性 ${stability}%，本周剩余 ${rem} 次调整额度。",
                            timeLabel = "刚刚",
                            toolSteps = steps,
                            actionCard = AiActionCard(
                                id = IdGenerator.newId("act"),
                                title = "前往计划维护中心发起评估",
                                subtitle = "提交合理理由并生成局部调整方案",
                                actionType = "OPEN_MAINTENANCE"
                            )
                        )
                    }
                    is AppResult.Failure -> permissionBlockedMessage(toolRes.error.userMessage, steps)
                }
            }
            trimmed.contains("预算") || trimmed.contains("资产") || trimmed.contains("支出") || trimmed.contains("花") -> {
                when (val toolRes = toolRegistry.invokeGuarded("assets.read_summary")) {
                    is AppResult.Success -> {
                        steps += AiToolStep("资产管理模块", toolRes.data.summary)
                        val net = toolRes.data.payload["netWorthWan"] ?: "--"
                        val exp = toolRes.data.payload["monthlyExpense"] ?: "--"
                        val bud = toolRes.data.payload["monthlyBudget"] ?: "6500"
                        AiMessage(
                            id = IdGenerator.newId("msg"),
                            isUser = false,
                            text = "已读取本地持久化账本：当前净资产约 ${net} 万元，本月已支出 ¥${exp}（预算上限 ¥${bud}）。",
                            timeLabel = "刚刚",
                            toolSteps = steps,
                            actionCard = AiActionCard(
                                id = IdGenerator.newId("act"),
                                title = "快速记一笔健康午餐 ¥48",
                                subtitle = "将经权限守卫校验后写入本地账本",
                                actionType = "ADD_EXPENSE"
                            )
                        )
                    }
                    is AppResult.Failure -> permissionBlockedMessage(toolRes.error.userMessage, steps)
                }
            }
            else -> {
                val profile = profileRepository.getProfileOnce()
                val pendingCount = taskRepository.getTasksOnce().count { !it.completed }
                steps += AiToolStep("本地指令引擎", "已读取档案与 $pendingCount 项待完成任务")
                AiMessage(
                    id = IdGenerator.newId("msg"),
                    isUser = false,
                    text = "收到！你还有 $pendingCount 项今日待办未完成，已连续坚持 ${profile.streakDays} 天。",
                    timeLabel = "刚刚",
                    toolSteps = steps
                )
            }
        }
        aiSettingsRepository.saveChatMessage(reply)
        return AppResult.Success(reply)
    }

    override suspend fun executeActionCard(actionType: String): AppResult<String> = when (actionType) {
        "ADD_TASK" -> when (val res = toolRegistry.invokeGuarded("tasks.create")) {
            is AppResult.Success -> AppResult.Success(res.data.summary)
            is AppResult.Failure -> res
        }
        "ADD_EXPENSE" -> when (val res = toolRegistry.invokeGuarded("assets.record_expense")) {
            is AppResult.Success -> AppResult.Success(res.data.summary)
            is AppResult.Failure -> res
        }
        "OPEN_MAINTENANCE" -> AppResult.Success("正在前往计划维护中心")
        else -> AppResult.Failure(DayOsError.Validation("未知操作类型：$actionType"))
    }

    override suspend fun testModelEndpoint(role: ModelRole): AppResult<ModelConnectionCheck> {
        val cfg = aiSettingsRepository.getAiSettingsOnce().models.firstOrNull { it.role == role }
            ?: return AppResult.Failure(DayOsError.NotFound("未找到 ${role.title} 配置"))
        return when (val check = modelAdapter.testConnection(cfg)) {
            is AppResult.Success -> {
                aiSettingsRepository.updateModelTestResult(role, check.data.connected, check.data.latencyMs, check.data.message)
                check
            }
            is AppResult.Failure -> {
                aiSettingsRepository.updateModelTestResult(role, false, 0, "连接失败：${check.error.userMessage}")
                check
            }
        }
    }

    private fun permissionBlockedMessage(reason: String, steps: List<AiToolStep>): AiMessage = AiMessage(
        id = IdGenerator.newId("msg"),
        isUser = false,
        text = reason,
        timeLabel = "刚刚",
        toolSteps = steps + AiToolStep("权限守卫", "已拦截未授权访问")
    )
}
