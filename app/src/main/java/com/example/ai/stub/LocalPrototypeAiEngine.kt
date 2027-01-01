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
import com.example.core.datastore.AppPreferencesStore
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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt

/**
 * Hybrid Local + Remote Embedding VectorStore over persisted Room memories.
 * Uses real cosine similarity via the user's configured Embedding API (e.g. bge-m3 / Qwen3-Embedding)
 * when connected, and transparently falls back to offline local keyword scoring when unconfigured/offline.
 */
class LocalKeywordVectorStore(
    private val aiSettingsRepository: AiSettingsRepository,
    private val modelAdapter: ModelAdapter? = null,
    private val preferencesStore: AppPreferencesStore? = null
) : VectorStore {

    private data class CachedEmbedding(
        val contentHash: Int,
        val modelKey: String,
        val vector: FloatArray
    )

    private val memoryVectorCache = ConcurrentHashMap<String, CachedEmbedding>()

    override suspend fun searchMemories(query: String, topK: Int): List<MemoryEntry> {
        val settings = aiSettingsRepository.getAiSettingsOnce()
        val all = settings.memories
        if (all.isEmpty()) return emptyList()
        if (query.isBlank()) return all.take(topK)

        // Attempt genuine dense-vector semantic retrieval when an Embedding model is connected
        val embCfg = settings.models.firstOrNull { it.role == ModelRole.EMBEDDING && it.connected }
        if (embCfg != null && modelAdapter != null) {
            val semanticRanked = searchByRemoteEmbeddings(embCfg, query, all, topK)
            if (semanticRanked != null) return semanticRanked
        }

        return keywordSearchFallback(query, all, topK)
    }

    override suspend fun rebuildIndex(): AppResult<Int> {
        val settings = aiSettingsRepository.getAiSettingsOnce()
        val embCfg = settings.models.firstOrNull { it.role == ModelRole.EMBEDDING && it.connected }
        val memories = settings.memories
        if (embCfg != null && modelAdapter != null && memories.isNotEmpty()) {
            val modelKey = "${embCfg.baseUrl}|${embCfg.modelName}"
            val texts = memories.map { "[${it.category}] ${it.content}" }
            when (val res = modelAdapter.embedTexts(embCfg, texts)) {
                is AppResult.Success -> {
                    val vectors = res.data
                    val dim = vectors.firstOrNull()?.size ?: 0
                    memories.forEachIndexed { idx, mem ->
                        vectors.getOrNull(idx)?.let { vec ->
                            memoryVectorCache[mem.id] = CachedEmbedding(mem.content.hashCode(), modelKey, vec)
                        }
                    }
                    if (dim > 0) {
                        preferencesStore?.updateVectorStats(dimension = dim, chunkCount = memories.size)
                    }
                }
                is AppResult.Failure -> {
                    // Still persist local metadata chunks without breaking offline mode
                }
            }
        }
        return aiSettingsRepository.rebuildVectorIndex()
    }

    private suspend fun searchByRemoteEmbeddings(
        embCfg: ModelEndpointConfig,
        query: String,
        memories: List<MemoryEntry>,
        topK: Int
    ): List<MemoryEntry>? {
        val adapter = modelAdapter ?: return null
        val modelKey = "${embCfg.baseUrl}|${embCfg.modelName}"

        // Lazily embed any memories not yet cached for the current embedding model
        val missing = memories.filter { mem ->
            val cached = memoryVectorCache[mem.id]
            cached == null || cached.contentHash != mem.content.hashCode() || cached.modelKey != modelKey
        }
        val batchTexts = mutableListOf(query)
        missing.forEach { batchTexts += "[${it.category}] ${it.content}" }

        val embedRes = adapter.embedTexts(embCfg, batchTexts)
        if (embedRes !is AppResult.Success || embedRes.data.isEmpty()) return null

        val queryVec = embedRes.data.first()
        if (queryVec.isNotEmpty()) {
            preferencesStore?.updateVectorStats(dimension = queryVec.size)
        }
        missing.forEachIndexed { idx, mem ->
            embedRes.data.getOrNull(idx + 1)?.let { vec ->
                memoryVectorCache[mem.id] = CachedEmbedding(mem.content.hashCode(), modelKey, vec)
            }
        }

        return memories.sortedByDescending { mem ->
            val vec = memoryVectorCache[mem.id]?.vector
            val sim = if (vec != null) cosineSimilarity(queryVec, vec) else 0f
            sim + if (mem.pinned) 0.08f else 0f
        }.take(topK)
    }

    private fun keywordSearchFallback(query: String, all: List<MemoryEntry>, topK: Int): List<MemoryEntry> {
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

    companion object {
        fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
            if (a.isEmpty() || a.size != b.size) return 0f
            var dot = 0.0
            var normA = 0.0
            var normB = 0.0
            for (i in a.indices) {
                val va = a[i].toDouble()
                val vb = b[i].toDouble()
                dot += va * vb
                normA += va * va
                normB += vb * vb
            }
            val denom = sqrt(normA) * sqrt(normB)
            return if (denom <= 1e-12) 0f else (dot / denom).toFloat()
        }
    }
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
 * real Chat/Vision completion verification, Embedding vector extraction, SSE streaming (null-safe for
 * reasoning_content models), and multimodal vision calls with automatic MIME detection.
 * Never fakes a passing result for invalid URLs, nonexistent models, revoked keys, or unreachable servers.
 */
class RealHttpModelAdapter(
    private val secretStore: LocalSecretStore
) : ModelAdapter {

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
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
                val expected = if (config.role == ModelRole.REALTIME) "ws(s):// 或 http(s)://" else "http(s)://"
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
            val targetUrl = if (isEmbedding) {
                normalizeOpenAiEndpoint(base, "/embeddings")
            } else {
                normalizeOpenAiEndpoint(base, "/chat/completions")
            }

            val payload = if (isEmbedding) {
                JSONObject()
                    .put("model", model)
                    .put("input", "dayos health ping")
                    .toString()
            } else {
                JSONObject()
                    .put("model", model)
                    .put(
                        "messages",
                        JSONArray().put(
                            JSONObject().put("role", "user").put("content", "ping")
                        )
                    )
                    .put("max_tokens", 8)
                    .put("stream", false)
                    .toString()
            }

            val reqBuilder = Request.Builder()
                .url(targetUrl)
                .header("Accept", "application/json")
                .post(payload.toRequestBody(jsonMediaType))
            if (rawKey.isNotBlank() && !isPlaceholderSecret(rawKey)) {
                reqBuilder.header("Authorization", "Bearer $rawKey")
            }

            val startNs = System.nanoTime()
            try {
                httpClient.newCall(reqBuilder.build()).execute().use { response ->
                    val code = response.code
                    val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
                    val responseText = response.body?.string().orEmpty()
                    when {
                        code in 200..299 -> {
                            if (isEmbedding) {
                                val parsedVecs = parseEmbeddingVectors(responseText)
                                val dim = parsedVecs?.firstOrNull()?.size ?: 0
                                if (dim <= 0) {
                                    return@withContext AppResult.Failure(
                                        DayOsError.Validation("向量接口返回 HTTP $code，但未包含有效向量数组")
                                    )
                                }
                                AppResult.Success(
                                    ModelConnectionCheck(
                                        connected = true,
                                        latencyMs = latencyMs,
                                        message = "真实连通 · HTTP $code · ${dim}维 · ${latencyMs}ms",
                                        vectorDimension = dim
                                    )
                                )
                            } else {
                                val validChoice = runCatching {
                                    val obj = JSONObject(responseText)
                                    val choices = obj.optJSONArray("choices")
                                    choices != null && choices.length() > 0
                                }.getOrDefault(false)
                                if (!validChoice) {
                                    val errDetail = extractServerErrorMessage(responseText)
                                    return@withContext AppResult.Failure(
                                        DayOsError.Validation(
                                            if (errDetail.isNotBlank()) "接口返回异常：$errDetail"
                                            else "接口返回 HTTP $code，但响应不是有效的 Chat Completions JSON"
                                        )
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
                        }
                        code == 401 || code == 403 -> {
                            val detail = extractServerErrorMessage(responseText)
                            val suffix = if (detail.isNotBlank()) "：$detail" else "：API Key 无效、无权限或上游登录已过期"
                            AppResult.Failure(DayOsError.Validation("认证失败 (HTTP $code)$suffix"))
                        }
                        code == 404 -> {
                            val detail = extractServerErrorMessage(responseText)
                            val suffix = if (detail.isNotBlank()) "：$detail" else "：请检查 Base URL 或模型名称 $model"
                            AppResult.Failure(DayOsError.Validation("模型或路径不存在 (HTTP 404)$suffix"))
                        }
                        else -> {
                            val detail = extractServerErrorMessage(responseText)
                            val suffix = if (detail.isNotBlank()) "：$detail" else ""
                            AppResult.Failure(DayOsError.Unexpected("服务端返回错误 HTTP $code$suffix"))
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
                AppResult.Failure(DayOsError.Validation("连接超时，请检查网络、代理或服务端响应速度"))
            } catch (ex: Exception) {
                AppResult.Failure(DayOsError.Unexpected("连接失败：${ex.message ?: ex.javaClass.simpleName}"))
            }
        }

    override suspend fun embedTexts(
        config: ModelEndpointConfig,
        texts: List<String>
    ): AppResult<List<FloatArray>> = withContext(Dispatchers.IO) {
        if (texts.isEmpty()) return@withContext AppResult.Success(emptyList())
        val base = config.baseUrl.trim().trimEnd('/')
        val targetUrl = normalizeOpenAiEndpoint(base, "/embeddings")
        val secretRef = "secret_model_${config.role.name.lowercase()}"
        val rawKey = secretStore.readSecret(secretRef).orEmpty().trim()

        val inputVal: Any = if (texts.size == 1) texts.first() else JSONArray().apply {
            texts.forEach { put(it) }
        }
        val payload = JSONObject()
            .put("model", config.modelName.trim())
            .put("input", inputVal)
            .toString()

        val reqBuilder = Request.Builder()
            .url(targetUrl)
            .header("Accept", "application/json")
            .post(payload.toRequestBody(jsonMediaType))
        if (rawKey.isNotBlank() && !isPlaceholderSecret(rawKey)) {
            reqBuilder.header("Authorization", "Bearer $rawKey")
        }

        try {
            httpClient.newCall(reqBuilder.build()).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val detail = extractServerErrorMessage(rawBody)
                    return@withContext AppResult.Failure(
                        DayOsError.Unexpected("向量化失败 HTTP ${response.code}${if (detail.isNotBlank()) "：$detail" else ""}")
                    )
                }
                val parsed = parseEmbeddingVectors(rawBody)
                    ?: return@withContext AppResult.Failure(DayOsError.Unexpected("无法解析 Embedding 响应向量"))
                AppResult.Success(parsed)
            }
        } catch (ex: Exception) {
            AppResult.Failure(DayOsError.Unexpected("向量化请求异常：${ex.message ?: ex.javaClass.simpleName}"))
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
        return withTimeoutOrNull(8000L) { deferred.await() } ?: run {
            ws.cancel()
            AppResult.Failure(DayOsError.Validation("WebSocket 握手超时 (>8s)，请检查地址与网络"))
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
        val targetUrl = normalizeOpenAiEndpoint(config.baseUrl, "/chat/completions")
        val secretRef = "secret_model_${config.role.name.lowercase()}"
        val rawKey = secretStore.readSecret(secretRef).orEmpty().trim()

        val messagesArray = JSONArray()
        messagesArray.put(JSONObject().put("role", "system").put("content", systemPrompt))
        history.takeLast(10).forEach { turn ->
            messagesArray.put(JSONObject().put("role", turn.role).put("content", turn.content))
        }
        if (!imageBase64Jpeg.isNullOrBlank()) {
            val mime = detectBase64ImageMime(imageBase64Jpeg)
            val parts = JSONArray()
                .put(JSONObject().put("type", "text").put("text", userPrompt))
                .put(
                    JSONObject()
                        .put("type", "image_url")
                        .put("image_url", JSONObject().put("url", "data:$mime;base64,$imageBase64Jpeg"))
                )
            messagesArray.put(JSONObject().put("role", "user").put("content", parts))
        } else {
            messagesArray.put(JSONObject().put("role", "user").put("content", userPrompt))
        }

        val payload = JSONObject()
            .put("model", config.modelName.trim())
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
                    val errText = response.body?.string().orEmpty()
                    val detail = extractServerErrorMessage(errText)
                    return@withContext AppResult.Failure(
                        DayOsError.Unexpected("模型调用失败 HTTP ${response.code}${if (detail.isNotBlank()) "：$detail" else ""}")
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
                    val rawBody = BufferedReader(InputStreamReader(bodyStream, Charsets.UTF_8)).use { it.readText() }
                    // Fallback: some proxies stream SSE lines without setting Content-Type: text/event-stream
                    if (rawBody.trimStart().startsWith("data:")) {
                        val full = StringBuilder()
                        rawBody.lineSequence().forEach { ln ->
                            val trimmed = ln.trim()
                            if (trimmed.startsWith("data:")) {
                                val data = trimmed.removePrefix("data:").trim()
                                if (data != "[DONE]") {
                                    parseSseDelta(data)?.takeIf { it.isNotEmpty() }?.let { chunk ->
                                        full.append(chunk)
                                        onTokenDelta(chunk)
                                    }
                                }
                            }
                        }
                        val finalResult = full.toString().trim()
                        if (finalResult.isBlank()) {
                            AppResult.Failure(DayOsError.Unexpected("流式响应未返回有效文本"))
                        } else {
                            AppResult.Success(finalResult)
                        }
                    } else {
                        val extracted = parseNonStreamContent(rawBody)
                        if (extracted.isNullOrBlank()) {
                            val errDetail = extractServerErrorMessage(rawBody)
                            AppResult.Failure(
                                DayOsError.Unexpected(
                                    if (errDetail.isNotBlank()) "模型返回错误：$errDetail" else "无法解析模型返回内容"
                                )
                            )
                        } else {
                            onTokenDelta(extracted)
                            AppResult.Success(extracted)
                        }
                    }
                }
            }
        } catch (ex: Exception) {
            AppResult.Failure(DayOsError.Unexpected("模型调用异常：${ex.message ?: ex.javaClass.simpleName}"))
        }
    }

    private fun isPlaceholderSecret(rawKey: String): Boolean {
        return rawKey == "local-vision-unconfigured" ||
            rawKey == "local-ollama-no-key" ||
            rawKey == "moss-live-unconfigured"
    }

    companion object {
        /**
         * Normalizes any user-pasted OpenAI-compatible URL (e.g.
         * "https://api.moark.com/v1/chat/completions", "http://host:3000/v1/", or ".../embeddings")
         * into the canonical endpoint for [targetPath] ("/chat/completions" or "/embeddings").
         */
        fun normalizeOpenAiEndpoint(baseUrl: String, targetPath: String): String {
            var cleaned = baseUrl.trim().trimEnd('/')
            val suffixesToStrip = listOf(
                "/chat/completions",
                "/completions",
                "/embeddings",
                "/models"
            )
            for (suffix in suffixesToStrip) {
                if (cleaned.endsWith(suffix, ignoreCase = true)) {
                    cleaned = cleaned.dropLast(suffix.length).trimEnd('/')
                    break
                }
            }
            val normalizedTarget = if (targetPath.startsWith("/")) targetPath else "/$targetPath"
            return "$cleaned$normalizedTarget"
        }

        fun detectBase64ImageMime(base64Data: String): String {
            val head = base64Data.trimStart().take(12)
            return when {
                head.startsWith("iVBOR") -> "image/png"
                head.startsWith("UklGR") -> "image/webp"
                head.startsWith("R0lGOD") -> "image/gif"
                else -> "image/jpeg"
            }
        }

        /**
         * Safely extracts SSE token delta.
         * Guards against Android org.json returning the literal string "null" when JSON contains {"content": null}
         * (common on reasoning models emitting reasoning_content before final answer tokens).
         */
        fun parseSseDelta(jsonStr: String): String? = runCatching {
            val obj = JSONObject(jsonStr)
            val choices = obj.optJSONArray("choices") ?: return null
            if (choices.length() == 0) return null
            val first = choices.getJSONObject(0)
            val delta = first.optJSONObject("delta")
            if (delta != null && !delta.isNull("content")) {
                val raw = delta.opt("content")
                extractTextFromContentValue(raw)
            } else {
                val msg = first.optJSONObject("message")
                if (msg != null && !msg.isNull("content")) extractTextFromContentValue(msg.opt("content")) else null
            }
        }.getOrNull()

        fun parseNonStreamContent(jsonStr: String): String? = runCatching {
            val obj = JSONObject(jsonStr)
            val choices = obj.optJSONArray("choices") ?: return null
            if (choices.length() == 0) return null
            val msg = choices.getJSONObject(0).optJSONObject("message") ?: return null
            if (msg.isNull("content")) null else extractTextFromContentValue(msg.opt("content"))
        }.getOrNull()

        private fun extractTextFromContentValue(value: Any?): String? = when (value) {
            is String -> value
            is JSONArray -> buildString {
                for (i in 0 until value.length()) {
                    val part = value.optJSONObject(i) ?: continue
                    if (!part.isNull("text")) append(part.optString("text", ""))
                }
            }.ifEmpty { null }
            else -> null
        }

        fun parseEmbeddingVectors(jsonStr: String): List<FloatArray>? = runCatching {
            val obj = JSONObject(jsonStr)
            val dataArr = obj.optJSONArray("data") ?: return null
            if (dataArr.length() == 0) return null
            val indexed = mutableListOf<Pair<Int, FloatArray>>()
            for (i in 0 until dataArr.length()) {
                val item = dataArr.optJSONObject(i) ?: continue
                val embArr = item.optJSONArray("embedding") ?: continue
                val vec = FloatArray(embArr.length()) { idx -> embArr.optDouble(idx, 0.0).toFloat() }
                val pos = item.optInt("index", i)
                indexed += pos to vec
            }
            if (indexed.isEmpty()) null else indexed.sortedBy { it.first }.map { it.second }
        }.getOrNull()

        fun extractServerErrorMessage(rawBody: String): String = runCatching {
            val trimmed = rawBody.trim()
            if (trimmed.isEmpty()) return ""
            val obj = JSONObject(trimmed)
            val errObj = obj.optJSONObject("error")
            val msg = when {
                errObj != null && !errObj.isNull("message") -> errObj.optString("message", "")
                !obj.isNull("message") -> obj.optString("message", "")
                !obj.isNull("detail") -> obj.optString("detail", "")
                else -> ""
            }
            msg.trim().take(220)
        }.getOrDefault("")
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
