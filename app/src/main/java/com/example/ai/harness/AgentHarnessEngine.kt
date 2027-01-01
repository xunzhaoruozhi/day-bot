package com.example.ai.harness

import android.content.Context
import android.util.Base64
import com.example.ai.contract.AiAgentEngine
import com.example.ai.contract.ChatTurn
import com.example.ai.contract.ContextAssembler
import com.example.ai.contract.HarnessTurnResult
import com.example.ai.contract.ModelAdapter
import com.example.ai.contract.ModelConnectionCheck
import com.example.ai.contract.ToolRegistry
import com.example.core.common.IdGenerator
import com.example.core.device.ScreenCaptureCoordinator
import com.example.core.result.AppResult
import com.example.core.result.DayOsError
import com.example.data.AiActionCard
import com.example.data.AiAttachment
import com.example.data.AiMessage
import com.example.data.AiToolStep
import com.example.data.ModelRole
import com.example.data.PendingSensitiveAction
import com.example.domain.repository.AiSettingsRepository
import com.example.domain.repository.ProfileRepository
import com.example.domain.repository.TaskRepository
import kotlinx.coroutines.delay
import java.io.File

/**
 * Unified Harness-style Agent Engine powering:
 * - AI Cabin (AI 小屋) multi-session streaming chat + multimodal input
 * - Global AI Dispatch Center (全局 AI 调度)
 * - Lookout Background Reasoning & Tool Execution Worker
 *
 * Implements:
 * 1) Cross-session & long-term memory retrieval + automatic memory capture ("记住...")
 * 2) Dynamic natural-language tool selection & chaining (zero hardcoded per-app scripts)
 * 3) Real SSE streaming with user-configured Chat / Vision models
 * 4) Sensitive action confirmation gate (delete files/records, send external messages, payment/order guards)
 */
class AgentHarnessEngine(
    private val context: Context,
    private val aiSettingsRepository: AiSettingsRepository,
    private val profileRepository: ProfileRepository,
    private val taskRepository: TaskRepository,
    private val toolRegistry: ToolRegistry,
    private val contextAssembler: ContextAssembler,
    private val modelAdapter: ModelAdapter
) : AiAgentEngine {

    override suspend fun processUserMessage(userText: String): AppResult<AiMessage> {
        return when (val r = processSessionMessage("session_default", userText, null) {}) {
            is AppResult.Success -> AppResult.Success(r.data.replyMessage)
            is AppResult.Failure -> r
        }
    }

    override suspend fun processSessionMessage(
        sessionId: String,
        userText: String,
        attachment: AiAttachment?,
        onTokenDelta: suspend (String) -> Unit
    ): AppResult<HarnessTurnResult> {
        val trimmed = userText.trim()
        if (trimmed.isEmpty() && attachment == null) {
            return AppResult.Failure(DayOsError.Validation("消息内容不能为空"))
        }
        val effectivePrompt = trimmed.ifBlank {
            when (attachment?.type) {
                "SCREEN" -> "请分析这张当前屏幕截图中的关键信息"
                "IMAGE" -> "请理解这张图片并给我实用建议"
                "FILE" -> "请总结这份已附加文件的内容"
                else -> "请帮我处理"
            }
        }

        // 1. Persist user message in the selected session
        val userMsg = AiMessage(
            id = IdGenerator.newId("msg"),
            isUser = true,
            text = effectivePrompt,
            timeLabel = "刚刚",
            attachment = attachment,
            sessionId = sessionId
        )
        aiSettingsRepository.saveChatMessage(userMsg, sessionId)

        // 2. Assemble cross-session memory + conversation history
        val ctx = contextAssembler.assembleForQuery(effectivePrompt)
        val historyMessages = aiSettingsRepository.getChatMessagesOnce(sessionId).dropLast(1)
        val steps = mutableListOf<AiToolStep>()
        if (ctx.matchedMemories.isNotEmpty()) {
            steps += AiToolStep(
                "跨会话长期记忆",
                "召回 ${ctx.matchedMemories.size} 条记忆：${ctx.matchedMemories.first().category}"
            )
        }

        // 3. Sensitive action gate (delete / send external msg / payment / ordering)
        val sensitiveGate = detectSensitiveAction(effectivePrompt, sessionId)
        if (sensitiveGate != null) {
            steps += AiToolStep("安全确认守卫", "检测到敏感操作，等待用户确认或人工接管")
            val gateText = "检测到敏感操作：**${sensitiveGate.title}**。\n${sensitiveGate.detail}\n\n请点击下方「确认执行」放行，或点击「取消/人工接管」中止。"
            emitChunked(gateText, onTokenDelta)
            val reply = AiMessage(
                id = IdGenerator.newId("msg"),
                isUser = false,
                text = gateText,
                timeLabel = "刚刚",
                toolSteps = steps,
                sessionId = sessionId
            )
            aiSettingsRepository.saveChatMessage(reply, sessionId)
            return AppResult.Success(HarnessTurnResult(reply, pendingSensitiveAction = sensitiveGate))
        }

        // 4. Execute dynamically matched native Android & Day OS tools
        val toolOutputs = mutableListOf<String>()
        var suggestedActionCard: AiActionCard? = null
        var capturedScreenPath: String? = null

        // 4a. Automatic long-term memory save ("记住...")
        if (effectivePrompt.startsWith("记住") || effectivePrompt.contains("帮我记住")) {
            val fact = effectivePrompt.removePrefix("帮我记住").removePrefix("记住").trim('：', ':', ' ', '，')
            if (fact.isNotBlank()) {
                when (val r = toolRegistry.invokeGuarded("memory.add", mapOf("content" to fact, "category" to "用户偏好"))) {
                    is AppResult.Success -> {
                        steps += AiToolStep("长期记忆库", r.data.summary)
                        toolOutputs += r.data.summary
                    }
                    is AppResult.Failure -> steps += AiToolStep("长期记忆库", r.error.userMessage, "跳过")
                }
            }
        }

        // 4b. Device info & hardware telemetry
        if (containsAny(effectivePrompt, "手机信息", "设备信息", "电量", "内存", "存储空间", "什么型号", "网络状态")) {
            when (val r = toolRegistry.invokeGuarded("device.read_info")) {
                is AppResult.Success -> {
                    steps += AiToolStep("Android 设备信息", r.data.summary)
                    toolOutputs += r.data.payload["report"].orEmpty()
                }
                is AppResult.Failure -> steps += AiToolStep("Android 设备信息", r.error.userMessage, "受限")
            }
        }

        // 4c. Installed apps discovery
        if (containsAny(effectivePrompt, "已安装应用", "有哪些应用", "装了什么软件", "应用列表")) {
            when (val r = toolRegistry.invokeGuarded("device.list_apps")) {
                is AppResult.Success -> {
                    steps += AiToolStep("已安装应用扫描", r.data.summary)
                    toolOutputs += "${r.data.summary}：\n${r.data.payload["apps"].orEmpty()}"
                }
                is AppResult.Failure -> steps += AiToolStep("已安装应用扫描", r.error.userMessage, "受限")
            }
        }

        // 4d. Launch app / deep-link search (e.g., "打开拼多多，帮我找一下100元以内的蓝牙耳机，对比价格和评价")
        val launchIntent = extractAppLaunchParams(effectivePrompt)
        if (launchIntent != null) {
            val (appName, searchKeyword) = launchIntent
            val params = buildMap {
                put("app", appName)
                if (searchKeyword.isNotBlank()) put("keyword", searchKeyword)
            }
            when (val r = toolRegistry.invokeGuarded("device.launch_app", params)) {
                is AppResult.Success -> {
                    steps += AiToolStep("Android 应用拉起", r.data.summary)
                    toolOutputs += r.data.summary
                    // If user also wants screen reading/comparison and MediaProjection is active, capture immediately
                    if (containsAny(effectivePrompt, "对比", "比价", "评价", "看看", "找一下", "筛选")) {
                        if (ScreenCaptureCoordinator.state.value.isActive) {
                            when (val cap = toolRegistry.invokeGuarded("device.capture_screen")) {
                                is AppResult.Success -> {
                                    capturedScreenPath = cap.data.payload["filePath"]
                                    steps += AiToolStep("MediaProjection 实时识屏", cap.data.summary)
                                    toolOutputs += "已实时截取当前商品页面，正在提取价格与评价要点。"
                                }
                                is AppResult.Failure -> {
                                    steps += AiToolStep("实时识屏", cap.error.userMessage, "提示")
                                }
                            }
                        } else {
                            toolOutputs += "提示：已在系统中拉起 $appName${if (searchKeyword.isNotBlank()) "并搜索「$searchKeyword」" else ""}。开启「屏幕共享」后回到浏览页，AI 即可直接截取商品画面为你做实时价格与评价对比。"
                        }
                    }
                }
                is AppResult.Failure -> {
                    steps += AiToolStep("Android 应用拉起", r.error.userMessage, "失败")
                    toolOutputs += r.error.userMessage
                }
            }
        }

        // 4e. Return to home screen
        if (containsAny(effectivePrompt, "返回桌面", "回到桌面", "回主屏幕")) {
            when (val r = toolRegistry.invokeGuarded("device.go_home")) {
                is AppResult.Success -> {
                    steps += AiToolStep("系统导航", r.data.summary)
                    toolOutputs += r.data.summary
                }
                is AppResult.Failure -> steps += AiToolStep("系统导航", r.error.userMessage, "失败")
            }
        }

        // 4f. Screen capture / reading on explicit request
        if (capturedScreenPath == null && containsAny(effectivePrompt, "截屏", "截图", "看看屏幕", "读屏", "屏幕内容", "分析当前屏幕")) {
            when (val cap = toolRegistry.invokeGuarded("device.capture_screen")) {
                is AppResult.Success -> {
                    capturedScreenPath = cap.data.payload["filePath"]
                    steps += AiToolStep("MediaProjection 截屏", cap.data.summary)
                    toolOutputs += cap.data.summary
                }
                is AppResult.Failure -> {
                    steps += AiToolStep("MediaProjection 截屏", cap.error.userMessage, "未授权")
                    toolOutputs += cap.error.userMessage
                }
            }
        }

        // 4g. Clipboard read / write
        if (containsAny(effectivePrompt, "剪贴板", "剪切板")) {
            if (effectivePrompt.contains("写入") || effectivePrompt.contains("复制")) {
                val toCopy = effectivePrompt.substringAfter("复制", effectivePrompt.substringAfter("写入", "")).trim('：', ':', ' ')
                if (toCopy.isNotBlank()) {
                    when (val r = toolRegistry.invokeGuarded("device.clipboard_write", mapOf("text" to toCopy))) {
                        is AppResult.Success -> {
                            steps += AiToolStep("系统剪贴板", r.data.summary)
                            toolOutputs += r.data.summary
                        }
                        is AppResult.Failure -> steps += AiToolStep("系统剪贴板", r.error.userMessage, "失败")
                    }
                }
            } else {
                when (val r = toolRegistry.invokeGuarded("device.clipboard_read")) {
                    is AppResult.Success -> {
                        steps += AiToolStep("系统剪贴板", r.data.summary)
                        val content = r.data.payload["text"].orEmpty()
                        toolOutputs += if (content.isBlank()) "当前剪贴板为空。" else "剪贴板内容：\n$content"
                    }
                    is AppResult.Failure -> steps += AiToolStep("系统剪贴板", r.error.userMessage, "受限")
                }
            }
        }

        // 4h. Authorized SAF file operations (list / search / read / create)
        if (containsAny(effectivePrompt, "文件", "目录", "文件夹", "新建文档", "创建文件")) {
            when {
                containsAny(effectivePrompt, "创建文件", "新建文件", "新建文档", "写一个文件") -> {
                    val fileName = Regex("""([\w\u4e00-\u9fa5\-]+\.(?:txt|md|json|csv))""")
                        .find(effectivePrompt)?.groupValues?.getOrNull(1)
                        ?: "dayos_note_${System.currentTimeMillis() % 10000}.txt"
                    val content = effectivePrompt.substringAfter("内容", "由 Day OS AI 小屋创建：$effectivePrompt").trim('：', ':', ' ')
                    when (val r = toolRegistry.invokeGuarded("device.files_create", mapOf("fileName" to fileName, "content" to content))) {
                        is AppResult.Success -> {
                            steps += AiToolStep("SAF 文件管理", r.data.summary)
                            toolOutputs += r.data.summary
                        }
                        is AppResult.Failure -> {
                            steps += AiToolStep("SAF 文件管理", r.error.userMessage, "提示")
                            toolOutputs += r.error.userMessage
                        }
                    }
                }
                containsAny(effectivePrompt, "搜索文件", "找文件", "查找文件") -> {
                    val kw = effectivePrompt.substringAfter("文件", "").trim('：', ':', ' ', '叫', '为')
                    when (val r = toolRegistry.invokeGuarded("device.files_search", mapOf("keyword" to kw))) {
                        is AppResult.Success -> {
                            steps += AiToolStep("SAF 文件检索", r.data.summary)
                            toolOutputs += "${r.data.summary}：${r.data.payload["files"].orEmpty()}"
                        }
                        is AppResult.Failure -> toolOutputs += r.error.userMessage
                    }
                }
                containsAny(effectivePrompt, "读取文件", "打开文件", "查看文件") -> {
                    val fileName = Regex("""([\w\u4e00-\u9fa5\-]+\.\w+)""").find(effectivePrompt)?.groupValues?.getOrNull(1)
                        ?: effectivePrompt.substringAfter("文件", "").trim()
                    when (val r = toolRegistry.invokeGuarded("device.files_read", mapOf("fileName" to fileName))) {
                        is AppResult.Success -> {
                            steps += AiToolStep("SAF 读取文件", r.data.summary)
                            toolOutputs += r.data.payload["content"].orEmpty()
                        }
                        is AppResult.Failure -> toolOutputs += r.error.userMessage
                    }
                }
                else -> {
                    when (val r = toolRegistry.invokeGuarded("device.files_list")) {
                        is AppResult.Success -> {
                            steps += AiToolStep("SAF 目录浏览", r.data.summary)
                            toolOutputs += "${r.data.summary}：\n${r.data.payload["files"].orEmpty()}"
                        }
                        is AppResult.Failure -> toolOutputs += r.error.userMessage
                    }
                }
            }
        }

        // 4i. System Intents (Wi-Fi / Bluetooth / Settings / Alarm / Web Search)
        if (containsAny(effectivePrompt, "打开设置", "系统设置", "wifi设置", "蓝牙设置", "闹钟")) {
            val action = when {
                effectivePrompt.contains("wifi", ignoreCase = true) -> "wifi"
                effectivePrompt.contains("蓝牙") -> "bluetooth"
                effectivePrompt.contains("闹钟") -> "alarm"
                else -> "settings"
            }
            when (val r = toolRegistry.invokeGuarded("device.system_action", mapOf("action" to action))) {
                is AppResult.Success -> {
                    steps += AiToolStep("Android 系统功能", r.data.summary)
                    toolOutputs += r.data.summary
                }
                is AppResult.Failure -> steps += AiToolStep("Android 系统功能", r.error.userMessage, "失败")
            }
        }

        // 4j. Day OS Global CRUD across Body, Tasks, Plan, Assets, Liabilities, Storage, Diary
        if (containsAny(effectivePrompt, "喝水", "饮水")) {
            val ml = Regex("""(\d{2,4})""").find(effectivePrompt)?.groupValues?.getOrNull(1) ?: "250"
            when (val r = toolRegistry.invokeGuarded("body.log_water", mapOf("ml" to ml))) {
                is AppResult.Success -> {
                    steps += AiToolStep("饮水打卡", r.data.summary)
                    toolOutputs += r.data.summary
                }
                is AppResult.Failure -> steps += AiToolStep("饮水打卡", r.error.userMessage, "受限")
            }
        }
        if (containsAny(effectivePrompt, "添加待办", "新建任务", "提醒我", "创建任务")) {
            val taskTitle = effectivePrompt
                .replace(Regex("^(帮我|请)?(添加待办|新建任务|提醒我|创建任务)[：: ]*"), "")
                .ifBlank { "晚间 15 分钟复盘与整理" }
            when (val r = toolRegistry.invokeGuarded("tasks.create", mapOf("title" to taskTitle))) {
                is AppResult.Success -> {
                    steps += AiToolStep("日常任务写入", r.data.summary)
                    toolOutputs += r.data.summary
                }
                is AppResult.Failure -> steps += AiToolStep("日常任务写入", r.error.userMessage, "受限")
            }
        }
        if (containsAny(effectivePrompt, "负债", "贷款", "违约金", "还款", "利息", "账单分析")) {
            when (val r = toolRegistry.invokeGuarded("assets.analyze_debts")) {
                is AppResult.Success -> {
                    steps += AiToolStep("负债与 3% 违约金引擎", r.data.summary)
                    toolOutputs += r.data.payload["advice"].orEmpty()
                }
                is AppResult.Failure -> steps += AiToolStep("负债分析", r.error.userMessage, "受限")
            }
        } else if (containsAny(effectivePrompt, "资产", "预算", "支出", "花销", "记一笔")) {
            val amountMatch = Regex("""(\d+(?:\.\d{1,2})?)\s*(?:元|块|¥)""").find(effectivePrompt)
                ?: if (!containsAny(effectivePrompt, "ml", "毫升", "喝水", "饮水")) {
                    Regex("""(\d+(?:\.\d{1,2})?)""").find(effectivePrompt)
                } else null
            if (effectivePrompt.contains("记一笔") && amountMatch != null) {
                val yuan = amountMatch.groupValues[1]
                when (val r = toolRegistry.invokeGuarded("assets.record_expense", mapOf("title" to effectivePrompt.take(18), "amountYuan" to yuan))) {
                    is AppResult.Success -> {
                        steps += AiToolStep("本地账本记账", r.data.summary)
                        toolOutputs += r.data.summary
                    }
                    is AppResult.Failure -> steps += AiToolStep("本地账本记账", r.error.userMessage, "受限")
                }
            } else if (containsAny(effectivePrompt, "资产", "预算", "支出", "花销")) {
                when (val r = toolRegistry.invokeGuarded("assets.read_summary")) {
                    is AppResult.Success -> {
                        steps += AiToolStep("资产管理模块", r.data.summary)
                        toolOutputs += r.data.summary
                        suggestedActionCard = AiActionCard(
                            id = IdGenerator.newId("act"),
                            title = "快速记一笔健康午餐 ¥48",
                            subtitle = "经权限守卫校验后原子写入本地账本",
                            actionType = "ADD_EXPENSE"
                        )
                    }
                    is AppResult.Failure -> steps += AiToolStep("资产管理模块", r.error.userMessage, "受限")
                }
            }
        }
        if (containsAny(effectivePrompt, "储物箱", "存一件", "登记物品")) {
            val price = Regex("""(\d+(?:\.\d{1,2})?)""").find(effectivePrompt)?.groupValues?.getOrNull(1) ?: "0"
            val itemName = effectivePrompt.replace(Regex("^(帮我|请)?(在储物箱|储物箱|存一件|登记物品)[：: ]*"), "").take(20)
            when (val r = toolRegistry.invokeGuarded("assets.add_storage_item", mapOf("name" to itemName, "price" to price))) {
                is AppResult.Success -> {
                    steps += AiToolStep("储物箱登记", r.data.summary)
                    toolOutputs += r.data.summary
                }
                is AppResult.Failure -> steps += AiToolStep("储物箱登记", r.error.userMessage, "受限")
            }
        }
        if (containsAny(effectivePrompt, "计划", "聚餐", "调整计划")) {
            when (val r = toolRegistry.invokeGuarded("plan.read_status")) {
                is AppResult.Success -> {
                    steps += AiToolStep("计划维护模块", r.data.summary)
                    toolOutputs += r.data.summary
                    suggestedActionCard = AiActionCard(
                        id = IdGenerator.newId("act"),
                        title = "前往计划维护中心发起评估",
                        subtitle = "提交合理理由并生成局部调整方案",
                        actionType = "OPEN_MAINTENANCE"
                    )
                }
                is AppResult.Failure -> steps += AiToolStep("计划维护模块", r.error.userMessage, "受限")
            }
        }
        if (containsAny(effectivePrompt, "体重", "睡眠", "身体", "打鼾") && !containsAny(effectivePrompt, "喝水")) {
            when (val r = toolRegistry.invokeGuarded("body.read_summary")) {
                is AppResult.Success -> {
                    steps += AiToolStep("身体与睡眠模块", r.data.summary)
                    toolOutputs += r.data.summary
                }
                is AppResult.Failure -> steps += AiToolStep("身体与睡眠模块", r.error.userMessage, "受限")
            }
        }
        if (containsAny(effectivePrompt, "菜谱", "食谱", "下厨房", "怎么做", "做法", "晚餐吃什么", "午餐吃什么", "早餐吃什么")) {
            val recipeKeyword = effectivePrompt
                .replace(Regex("(帮我|请|在下厨房|下厨房|搜一下|搜索|查一下|找一下|推荐|菜谱|食谱|怎么做|的做法|做法|怎么烧|怎么炒)"), "")
                .trim('？', '?', '。', '，', ' ', '：', ':')
                .ifBlank {
                    when {
                        effectivePrompt.contains("早餐") -> "快手早餐"
                        effectivePrompt.contains("减脂") -> "减脂鸡胸肉"
                        effectivePrompt.contains("汤") -> "低脂汤"
                        else -> "家常菜"
                    }
                }
            when (val r = toolRegistry.invokeGuarded("diet.search_recipes", mapOf("keyword" to recipeKeyword))) {
                is AppResult.Success -> {
                    steps += AiToolStep("下厨房实时菜谱", r.data.summary)
                    toolOutputs += r.data.payload["recipes"].orEmpty().ifBlank { r.data.summary }
                }
                is AppResult.Failure -> steps += AiToolStep("下厨房实时菜谱", r.error.userMessage, "受限")
            }
        }

        // 5. Read attached file or encode image / screen capture for multimodal understanding
        var imageBase64: String? = null
        var fileSnippet = ""
        val effectiveImagePath = capturedScreenPath ?: attachment?.takeIf { it.type == "IMAGE" || it.type == "SCREEN" }?.path
        if (!effectiveImagePath.isNullOrBlank()) {
            imageBase64 = encodeImageFileBase64(effectiveImagePath)
            if (imageBase64 != null) {
                steps += AiToolStep("多模态视觉输入", "已加载图像/屏幕帧用于理解")
            }
        }
        if (attachment?.type == "FILE" && attachment.path.isNotBlank()) {
            fileSnippet = readLocalFileSnippet(attachment.path)
            if (fileSnippet.isNotBlank()) {
                steps += AiToolStep("文档内容解析", "已读取附加文件 ${attachment.label}（${fileSnippet.length} 字）")
            }
        }

        // 6. Invoke real connected Chat / Vision model with SSE streaming if available
        val settings = aiSettingsRepository.getAiSettingsOnce()
        val targetRole = if (imageBase64 != null) ModelRole.VISION else ModelRole.CHAT
        val activeModel = settings.models.firstOrNull { it.role == targetRole && it.connected }
            ?: settings.models.firstOrNull { it.role == ModelRole.CHAT && it.connected }

        var finalReplyText: String? = null
        var remoteFailureReason: String? = null
        if (activeModel != null) {
            val profile = profileRepository.getProfileOnce()
            val pendingCount = taskRepository.getTasksOnce().count { !it.completed }
            val memoryBlock = ctx.matchedMemories.joinToString("\n") { "- [${it.category}] ${it.content}" }
            val toolBlock = toolOutputs.joinToString("\n")
            val systemPrompt = buildString {
                appendLine("你是 Day OS 个人 AI 操作系统（AI 小屋统一智能体）。")
                appendLine("用户：${profile.name}，目标：${profile.primaryGoal}，今日待办剩余 $pendingCount 项。")
                if (memoryBlock.isNotBlank()) {
                    appendLine("跨会话长期记忆：\n$memoryBlock")
                }
                if (toolBlock.isNotBlank()) {
                    appendLine("刚刚在真实设备上执行的工具结果：\n$toolBlock")
                }
                if (fileSnippet.isNotBlank()) {
                    appendLine("用户附加文件内容摘要：\n$fileSnippet")
                }
                append("请基于上述真实工具结果与记忆，用简洁、结构化、可直接执行的中文回复用户。")
            }
            val turns = historyMessages.takeLast(8).map {
                ChatTurn(role = if (it.isUser) "user" else "assistant", content = it.text)
            }
            when (val llmRes = modelAdapter.streamGenerateText(
                config = activeModel,
                systemPrompt = systemPrompt,
                history = turns,
                userPrompt = effectivePrompt,
                imageBase64Jpeg = imageBase64,
                onTokenDelta = onTokenDelta
            )) {
                is AppResult.Success -> {
                    steps += AiToolStep("流式大模型 (${activeModel.role.title})", "已由 ${activeModel.modelName} 实时流式生成")
                    finalReplyText = llmRes.data
                }
                is AppResult.Failure -> {
                    remoteFailureReason = llmRes.error.userMessage
                    steps += AiToolStep("模型回退", "远程模型暂不可达（${llmRes.error.userMessage}），已使用本地 Harness 结果")
                }
            }
        }

        // 7. Transparent Local Harness synthesis if no remote model is connected
        val replyText = finalReplyText ?: buildLocalHarnessReply(
            prompt = effectivePrompt,
            toolOutputs = toolOutputs,
            fileSnippet = fileSnippet,
            hasImage = imageBase64 != null,
            matchedMemoriesCount = ctx.matchedMemories.size,
            remoteFailureReason = remoteFailureReason
        ).also { localText ->
            emitChunked(localText, onTokenDelta)
        }

        val replyMsg = AiMessage(
            id = IdGenerator.newId("msg"),
            isUser = false,
            text = replyText,
            timeLabel = "刚刚",
            toolSteps = steps,
            actionCard = suggestedActionCard,
            sessionId = sessionId
        )
        aiSettingsRepository.saveChatMessage(replyMsg, sessionId)
        return AppResult.Success(HarnessTurnResult(replyMsg))
    }

    override suspend fun executeConfirmedSensitiveAction(action: PendingSensitiveAction): AppResult<AiMessage> {
        val res = toolRegistry.invokeGuarded(action.toolId, action.params)
        val (text, status) = when (res) {
            is AppResult.Success -> "已按你的确认执行 **${action.title}**：\n${res.data.summary}" to "已确认执行"
            is AppResult.Failure -> "执行 **${action.title}** 未成功：${res.error.userMessage}" to "失败"
        }
        val msg = AiMessage(
            id = IdGenerator.newId("msg"),
            isUser = false,
            text = text,
            timeLabel = "刚刚",
            toolSteps = listOf(AiToolStep("安全确认执行", "${action.toolId} · $status", status)),
            sessionId = action.sessionId
        )
        aiSettingsRepository.saveChatMessage(msg, action.sessionId)
        return AppResult.Success(msg)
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

    private fun detectSensitiveAction(prompt: String, sessionId: String): PendingSensitiveAction? {
        return when {
            containsAny(prompt, "删除文件", "删掉文件") -> {
                val fileName = Regex("""([\w\u4e00-\u9fa5\-]+\.\w+)""").find(prompt)?.groupValues?.getOrNull(1)
                    ?: prompt.substringAfter("文件", "").trim()
                PendingSensitiveAction(
                    id = IdGenerator.newId("sens"),
                    toolId = "device.files_delete",
                    title = "删除已授权目录中的文件",
                    detail = "将从 SAF 授权文件夹中永久删除文件「${fileName.ifBlank { "指定文件" }}」。",
                    params = mapOf("fileName" to fileName),
                    sessionId = sessionId
                )
            }
            containsAny(prompt, "删除任务", "删掉待办") -> {
                val kw = prompt.replace(Regex("^(帮我|请)?(删除任务|删掉待办)[：: ]*"), "").trim()
                PendingSensitiveAction(
                    id = IdGenerator.newId("sens"),
                    toolId = "tasks.delete",
                    title = "删除本地待办任务",
                    detail = "将从本地数据库中删除匹配「$kw」的待办任务。",
                    params = mapOf("keyword" to kw),
                    sessionId = sessionId
                )
            }
            containsAny(prompt, "发送到飞书", "发飞书", "推送飞书") -> {
                val body = prompt.substringAfter("飞书", "").trim('：', ':', ' ', '给', '说')
                PendingSensitiveAction(
                    id = IdGenerator.newId("sens"),
                    toolId = "channel.push_feishu",
                    title = "向外部飞书群发送消息",
                    detail = "即将通过飞书 Webhook 发送消息：「${body.ifBlank { prompt }}」",
                    params = mapOf("title" to "Day OS AI 小屋推送", "body" to body.ifBlank { prompt }),
                    sessionId = sessionId
                )
            }
            containsAny(prompt, "发送到微信", "发微信claw", "推送微信") -> {
                val body = prompt.substringAfter("微信", "").trim('：', ':', ' ', '给', '说')
                PendingSensitiveAction(
                    id = IdGenerator.newId("sens"),
                    toolId = "channel.push_wechat_claw",
                    title = "通过微信 Claw 发送外部消息",
                    detail = "即将通过微信 Claw 网关推送消息：「${body.ifBlank { prompt }}」",
                    params = mapOf("title" to "Day OS AI 小屋推送", "body" to body.ifBlank { prompt }),
                    sessionId = sessionId
                )
            }
            containsAny(prompt, "立即下单", "确认付款", "帮我支付", "直接购买") -> {
                PendingSensitiveAction(
                    id = IdGenerator.newId("sens"),
                    toolId = "device.clipboard_write",
                    title = "支付 / 下单安全拦截",
                    detail = "Day OS 严禁自动完成付款或提交订单。确认后仅会复制商品信息供你人工核对下单。",
                    params = mapOf("text" to prompt),
                    sessionId = sessionId
                )
            }
            else -> null
        }
    }

    private fun extractAppLaunchParams(prompt: String): Pair<String, String>? {
        val openPattern = Regex("""(?:打开|启动|去|进入)\s*(拼多多|淘宝|京东|微信|支付宝|飞书|美团|哔哩哔哩|B站|高德地图|高德|百度地图|Chrome|浏览器|[\w\u4e00-\u9fa5]{2,12})""")
        val match = openPattern.find(prompt) ?: return null
        val appName = match.groupValues[1].trim()
        if (containsAny(appName, "设置", "文件", "目录", "屏幕")) return null
        val searchRegex = Regex("""(?:找一下|搜索|查一下|买|看下|搜|找)\s*([^，。！？\n]{2,28})""")
        val keyword = searchRegex.find(prompt)?.groupValues?.getOrNull(1)
            ?.replace(Regex("(对比价格和评价|对比价格|看看评价)$"), "")
            ?.trim()
            .orEmpty()
        return appName to keyword
    }

    private suspend fun buildLocalHarnessReply(
        prompt: String,
        toolOutputs: List<String>,
        fileSnippet: String,
        hasImage: Boolean,
        matchedMemoriesCount: Int,
        remoteFailureReason: String? = null
    ): String = buildString {
        if (!remoteFailureReason.isNullOrBlank()) {
            appendLine("⚠️ 远程模型调用失败：$remoteFailureReason")
            appendLine("已自动回退至本地 Harness 结果：")
        }
        if (toolOutputs.isNotEmpty()) {
            appendLine("已完成本机工具调度与执行：")
            toolOutputs.forEach { appendLine("• $it") }
        }
        if (fileSnippet.isNotBlank()) {
            appendLine("\n已读取附加文件摘要（前 260 字）：")
            appendLine(fileSnippet.take(260))
        }
        if (hasImage && remoteFailureReason.isNullOrBlank()) {
            appendLine("\n已捕获图片/屏幕画面。当前视觉大模型尚未配置连通，请在「AI 引擎中心」填入真实视觉模型 API Key（如 Qwen-VL / GPT-4o / Gemini）后即可深度识别屏幕商品价格、评价与图表细节。")
        }
        if (toolOutputs.isEmpty() && fileSnippet.isBlank() && !hasImage && remoteFailureReason.isNullOrBlank()) {
            val profile = profileRepository.getProfileOnce()
            val pendingCount = taskRepository.getTasksOnce().count { !it.completed }
            appendLine("收到！已为你同步本地上下文（累计连续打卡 ${profile.streakDays} 天，今日剩余 $pendingCount 项待办，召回 $matchedMemoriesCount 条长期记忆）。")
            appendLine("你可以直接对我说：")
            appendLine("• 「查看手机型号、电量和内存」")
            appendLine("• 「打开拼多多，帮我找一下100元以内的蓝牙耳机，对比价格和评价」")
            appendLine("• 「列出授权目录里的文件」或「帮我分析一下负债和 3% 违约金」")
            append("如需开放式深度长对话，请在右上角「AI 引擎中心」配置并连通任意对话/视觉/MOSS-Live 模型。")
        }
    }.trim()

    private suspend fun emitChunked(fullText: String, onTokenDelta: suspend (String) -> Unit) {
        val chunkSize = 14
        var idx = 0
        while (idx < fullText.length) {
            val end = (idx + chunkSize).coerceAtMost(fullText.length)
            onTokenDelta(fullText.substring(idx, end))
            idx = end
            delay(18)
        }
    }

    private fun encodeImageFileBase64(path: String): String? = runCatching {
        val bytes = if (path.startsWith("content://")) {
            context.contentResolver.openInputStream(android.net.Uri.parse(path))?.use { it.readBytes() }
        } else {
            File(path).takeIf { it.exists() }?.readBytes()
        } ?: return null
        if (bytes.size > 4 * 1024 * 1024) return null
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    }.getOrNull()

    private fun readLocalFileSnippet(path: String): String = runCatching {
        val text = if (path.startsWith("content://")) {
            context.contentResolver.openInputStream(android.net.Uri.parse(path))?.bufferedReader()?.use { it.readText() }
        } else {
            File(path).takeIf { it.exists() }?.readText()
        }.orEmpty()
        text.take(2500)
    }.getOrDefault("")

    private fun containsAny(text: String, vararg keywords: String): Boolean =
        keywords.any { text.contains(it, ignoreCase = true) }
}
