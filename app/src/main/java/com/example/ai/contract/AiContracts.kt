package com.example.ai.contract

import com.example.core.result.AppResult
import com.example.data.AiAttachment
import com.example.data.AiMessage
import com.example.data.MemoryEntry
import com.example.data.ModelEndpointConfig
import com.example.data.ModelRole
import com.example.data.PendingSensitiveAction

enum class ToolAccessMode {
    READ,
    WRITE
}

data class ToolExecutionOutput(
    val summary: String,
    val payload: Map<String, String> = emptyMap()
)

/**
 * Standard tool contract allowing any Day OS module, Android native capability,
 * or future plugin to expose controlled capabilities to the unified AI Agent.
 */
interface AgentTool {
    val toolId: String
    val moduleId: String
    val moduleDisplayName: String
    val accessMode: ToolAccessMode
    val description: String
    val isSensitive: Boolean get() = false
    suspend fun execute(params: Map<String, String> = emptyMap()): AppResult<ToolExecutionOutput>
}

interface ToolPermissionGuard {
    suspend fun authorize(moduleId: String, mode: ToolAccessMode): AppResult<Unit>
}

interface ToolRegistry {
    fun register(tool: AgentTool)
    fun registeredTools(): List<AgentTool>
    fun findTool(toolId: String): AgentTool? = registeredTools().firstOrNull { it.toolId == toolId }
    suspend fun invokeGuarded(toolId: String, params: Map<String, String> = emptyMap()): AppResult<ToolExecutionOutput>
}

data class ModelConnectionCheck(
    val connected: Boolean,
    val latencyMs: Int,
    val message: String,
    val vectorDimension: Int = 0
)

data class ChatTurn(
    val role: String, // "user" | "assistant"
    val content: String
)

/**
 * Pluggable model adapter interface for Chat, Vision, Embedding, and Realtime Voice models.
 * Supports local endpoints (Ollama/vLLM) and any OpenAI-compatible or MOSS-Live WebSocket API.
 */
interface ModelAdapter {
    suspend fun testConnection(config: ModelEndpointConfig): AppResult<ModelConnectionCheck>

    suspend fun generateText(
        config: ModelEndpointConfig,
        systemPrompt: String,
        userPrompt: String
    ): AppResult<String>

    suspend fun streamGenerateText(
        config: ModelEndpointConfig,
        systemPrompt: String,
        history: List<ChatTurn>,
        userPrompt: String,
        imageBase64Jpeg: String? = null,
        onTokenDelta: suspend (String) -> Unit
    ): AppResult<String> = generateText(config, systemPrompt, userPrompt).also { res ->
        if (res is AppResult.Success) onTokenDelta(res.data)
    }

    suspend fun embedTexts(
        config: ModelEndpointConfig,
        texts: List<String>
    ): AppResult<List<FloatArray>> = AppResult.Failure(
        com.example.core.result.DayOsError.Validation("当前适配器未实现向量化接口")
    )
}

/**
 * Local vector store contract for semantic retrieval over user memories and module summaries.
 */
interface VectorStore {
    suspend fun searchMemories(query: String, topK: Int = 3): List<MemoryEntry>
    suspend fun rebuildIndex(): AppResult<Int>
}

data class AssembledContext(
    val matchedMemories: List<MemoryEntry>,
    val allowedModules: List<String>,
    val tokenBudget: Int,
    val transferDisclosureRequired: Boolean
)

interface ContextAssembler {
    suspend fun assembleForQuery(query: String): AssembledContext
}

data class HarnessTurnResult(
    val replyMessage: AiMessage,
    val pendingSensitiveAction: PendingSensitiveAction? = null
)

/**
 * Unified AI Agent entry contract shared by Global AI Dispatch, AI Cabin, and Lookout Background Agent.
 * Business modules NEVER depend on this interface.
 */
interface AiAgentEngine {
    suspend fun processUserMessage(userText: String): AppResult<AiMessage>

    suspend fun processSessionMessage(
        sessionId: String,
        userText: String,
        attachment: AiAttachment? = null,
        onTokenDelta: suspend (String) -> Unit = {}
    ): AppResult<HarnessTurnResult> {
        return when (val res = processUserMessage(userText)) {
            is AppResult.Success -> {
                onTokenDelta(res.data.text)
                AppResult.Success(HarnessTurnResult(res.data))
            }
            is AppResult.Failure -> res
        }
    }

    suspend fun executeConfirmedSensitiveAction(action: PendingSensitiveAction): AppResult<AiMessage> {
        return AppResult.Failure(com.example.core.result.DayOsError.Validation("当前引擎未实现敏感确认执行"))
    }

    suspend fun executeActionCard(actionType: String): AppResult<String>
    suspend fun testModelEndpoint(role: ModelRole): AppResult<ModelConnectionCheck>
}
