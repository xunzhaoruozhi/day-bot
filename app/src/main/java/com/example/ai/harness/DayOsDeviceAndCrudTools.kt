package com.example.ai.harness

import android.content.Context
import com.example.ai.channel.ChannelBridgeClient
import com.example.ai.contract.AgentTool
import com.example.ai.contract.ToolAccessMode
import com.example.ai.contract.ToolExecutionOutput
import com.example.ai.contract.ToolRegistry
import com.example.core.common.IdGenerator
import com.example.core.common.TimeSpec
import com.example.core.device.AndroidDeviceController
import com.example.core.device.ScreenCaptureCoordinator
import com.example.core.network.XiachufangRecipeClient
import com.example.core.result.AppResult
import com.example.core.result.DayOsError
import com.example.core.security.LocalSecretStore
import com.example.data.StorageItem
import com.example.domain.finance.DebtLoanCalculator
import com.example.domain.repository.AiSettingsRepository
import com.example.domain.repository.AssetRepository
import com.example.domain.repository.BodyRepository
import com.example.domain.repository.ExtensionRepository
import com.example.domain.repository.TaskRepository
import java.util.Locale

/**
 * Registers the full suite of:
 * 1) Real Android Native Device Tools (hardware telemetry, apps, launch/search, go home,
 *    MediaProjection screen capture, clipboard, system intents, SAF file manager)
 * 2) Day OS Global CRUD Tools (tasks, habits, body/water/diet, assets/liabilities/storage,
 *    extensions, long-term memory, Feishu/WeChat Claw channels)
 */
object DayOsHarnessToolRegistrar {

    fun registerAll(
        context: Context,
        registry: ToolRegistry,
        deviceController: AndroidDeviceController,
        bodyRepository: BodyRepository,
        taskRepository: TaskRepository,
        assetRepository: AssetRepository,
        extensionRepository: ExtensionRepository,
        aiSettingsRepository: AiSettingsRepository,
        channelBridgeClient: ChannelBridgeClient,
        secretStore: LocalSecretStore,
        xiachufangRecipeClient: XiachufangRecipeClient? = null
    ) {
        // ==================== 1. Android Native Device Control Tools ====================
        registry.register(object : AgentTool {
            override val toolId = "device.read_info"
            override val moduleId = "device"
            override val moduleDisplayName = "Android 设备控制"
            override val accessMode = ToolAccessMode.READ
            override val description = "读取本机真实型号、Android 版本、电量、网络、存储空间与运行内存"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val info = deviceController.getDeviceInfo()
                return AppResult.Success(
                    ToolExecutionOutput(
                        summary = "${info.manufacturer} ${info.model} · Android ${info.androidVersion} · 电量 ${info.batteryPercent}% · ${info.networkType}",
                        payload = mapOf("report" to info.toReadableReport())
                    )
                )
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "device.list_apps"
            override val moduleId = "device"
            override val moduleDisplayName = "Android 设备控制"
            override val accessMode = ToolAccessMode.READ
            override val description = "查询本机已安装的可见应用列表"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val query = params["query"].orEmpty()
                val apps = deviceController.listInstalledApps(query)
                val preview = apps.take(15).joinToString("、") { "${it.label}(${it.packageName})" }
                return AppResult.Success(
                    ToolExecutionOutput(
                        summary = "查询到 ${apps.size} 个已安装应用",
                        payload = mapOf("apps" to preview, "count" to apps.size.toString())
                    )
                )
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "device.launch_app"
            override val moduleId = "device"
            override val moduleDisplayName = "Android 设备控制"
            override val accessMode = ToolAccessMode.WRITE
            override val description = "打开指定已安装应用，并支持携带搜索关键词直达检索（如拼多多/淘宝/京东/浏览器）"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val app = params["app"].orEmpty()
                val keyword = params["keyword"]?.takeIf { it.isNotBlank() }
                val res = deviceController.launchApp(app, keyword)
                return if (res.success) {
                    AppResult.Success(ToolExecutionOutput(res.message, mapOf("target" to res.data)))
                } else {
                    AppResult.Failure(DayOsError.Validation(res.message))
                }
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "device.go_home"
            override val moduleId = "device"
            override val moduleDisplayName = "Android 设备控制"
            override val accessMode = ToolAccessMode.WRITE
            override val description = "返回 Android 系统桌面"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val res = deviceController.goHome()
                return if (res.success) AppResult.Success(ToolExecutionOutput(res.message))
                else AppResult.Failure(DayOsError.Unexpected(res.message))
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "device.capture_screen"
            override val moduleId = "device"
            override val moduleDisplayName = "Android 屏幕识屏"
            override val accessMode = ToolAccessMode.READ
            override val description = "通过已授权的 MediaProjection 捕获当前真实屏幕画面，交由视觉模型理解"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                if (!ScreenCaptureCoordinator.state.value.isActive) {
                    return AppResult.Failure(
                        DayOsError.Validation("尚未开启屏幕共享授权，请先点击「开启屏幕共享」或前往「设备权限中心」授权 MediaProjection")
                    )
                }
                val file = ScreenCaptureCoordinator.captureAndSaveToCache(context)
                    ?: return AppResult.Failure(DayOsError.Unexpected("未能采集到屏幕帧，请稍候 1 秒重试"))
                return AppResult.Success(
                    ToolExecutionOutput(
                        summary = "已捕获真实屏幕截图（${file.length() / 1024} KB）",
                        payload = mapOf("filePath" to file.absolutePath)
                    )
                )
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "device.clipboard_read"
            override val moduleId = "device"
            override val moduleDisplayName = "Android 剪贴板"
            override val accessMode = ToolAccessMode.READ
            override val description = "读取当前系统剪贴板文本"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val clip = deviceController.readClipboard()
                return AppResult.Success(
                    ToolExecutionOutput(
                        summary = if (clip.isBlank()) "剪贴板当前为空" else "已读取剪贴板（${clip.length} 字）",
                        payload = mapOf("text" to clip)
                    )
                )
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "device.clipboard_write"
            override val moduleId = "device"
            override val moduleDisplayName = "Android 剪贴板"
            override val accessMode = ToolAccessMode.WRITE
            override val description = "将指定文本写入系统剪贴板"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val text = params["text"].orEmpty()
                val res = deviceController.writeClipboard("Day OS", text)
                return if (res.success) AppResult.Success(ToolExecutionOutput(res.message))
                else AppResult.Failure(DayOsError.Validation(res.message))
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "device.system_action"
            override val moduleId = "device"
            override val moduleDisplayName = "Android 系统功能"
            override val accessMode = ToolAccessMode.WRITE
            override val description = "调用 Android 官方系统功能（settings/wifi/bluetooth/web_search/open_url/dial/alarm/share_text）"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val action = params["action"].orEmpty().ifBlank { "settings" }
                val query = params["query"].orEmpty()
                val res = deviceController.openSystemAction(action, query)
                return if (res.success) AppResult.Success(ToolExecutionOutput(res.message))
                else AppResult.Failure(DayOsError.Validation(res.message))
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "device.files_list"
            override val moduleId = "device"
            override val moduleDisplayName = "已授权文件管理 (SAF)"
            override val accessMode = ToolAccessMode.READ
            override val description = "列出用户通过 SAF 授权目录下的所有真实文件与子目录"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                if (deviceController.getAuthorizedFolderUri() == null) {
                    return AppResult.Failure(DayOsError.Validation("尚未授权本地目录，请先在「设备权限中心」选择文件夹"))
                }
                val files = deviceController.listAuthorizedFiles()
                val listText = files.take(25).joinToString("\n") { f ->
                    val kind = if (f.isDirectory) "[目录]" else "[文件 ${f.sizeBytes / 1024}KB]"
                    "$kind ${f.name}"
                }
                return AppResult.Success(
                    ToolExecutionOutput(
                        summary = "授权目录共 ${files.size} 项文件/目录",
                        payload = mapOf("files" to listText)
                    )
                )
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "device.files_search"
            override val moduleId = "device"
            override val moduleDisplayName = "已授权文件管理 (SAF)"
            override val accessMode = ToolAccessMode.READ
            override val description = "在 SAF 授权目录中按关键词搜索文件"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                if (deviceController.getAuthorizedFolderUri() == null) {
                    return AppResult.Failure(DayOsError.Validation("尚未授权本地目录，请先在「设备权限中心」选择文件夹"))
                }
                val keyword = params["keyword"].orEmpty()
                val matched = deviceController.searchAuthorizedFiles(keyword)
                return AppResult.Success(
                    ToolExecutionOutput(
                        summary = "在授权目录搜索「$keyword」命中 ${matched.size} 项",
                        payload = mapOf("files" to matched.joinToString("、") { it.name })
                    )
                )
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "device.files_read"
            override val moduleId = "device"
            override val moduleDisplayName = "已授权文件管理 (SAF)"
            override val accessMode = ToolAccessMode.READ
            override val description = "读取 SAF 授权目录中指定文本文件的内容"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val res = deviceController.readAuthorizedFile(params["fileName"].orEmpty())
                return if (res.success) AppResult.Success(ToolExecutionOutput(res.message, mapOf("content" to res.data)))
                else AppResult.Failure(DayOsError.Validation(res.message))
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "device.files_create"
            override val moduleId = "device"
            override val moduleDisplayName = "已授权文件管理 (SAF)"
            override val accessMode = ToolAccessMode.WRITE
            override val description = "在 SAF 授权目录中创建新文件并写入内容"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val name = params["fileName"].orEmpty().ifBlank { "dayos_note.txt" }
                val content = params["content"].orEmpty()
                val res = deviceController.createAuthorizedFile(name, content)
                return if (res.success) AppResult.Success(ToolExecutionOutput(res.message, mapOf("uri" to res.data)))
                else AppResult.Failure(DayOsError.Validation(res.message))
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "device.files_copy"
            override val moduleId = "device"
            override val moduleDisplayName = "已授权文件管理 (SAF)"
            override val accessMode = ToolAccessMode.WRITE
            override val description = "在 SAF 授权目录中复制文件"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val res = deviceController.copyAuthorizedFile(params["source"].orEmpty(), params["target"].orEmpty())
                return if (res.success) AppResult.Success(ToolExecutionOutput(res.message))
                else AppResult.Failure(DayOsError.Validation(res.message))
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "device.files_move"
            override val moduleId = "device"
            override val moduleDisplayName = "已授权文件管理 (SAF)"
            override val accessMode = ToolAccessMode.WRITE
            override val isSensitive = true
            override val description = "在 SAF 授权目录中移动/重命名文件"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val res = deviceController.moveAuthorizedFile(params["source"].orEmpty(), params["target"].orEmpty())
                return if (res.success) AppResult.Success(ToolExecutionOutput(res.message))
                else AppResult.Failure(DayOsError.Validation(res.message))
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "device.files_delete"
            override val moduleId = "device"
            override val moduleDisplayName = "已授权文件管理 (SAF)"
            override val accessMode = ToolAccessMode.WRITE
            override val isSensitive = true
            override val description = "删除 SAF 授权目录中的指定文件（敏感操作，必须经用户确认）"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val res = deviceController.deleteAuthorizedFile(params["fileName"].orEmpty())
                return if (res.success) AppResult.Success(ToolExecutionOutput(res.message))
                else AppResult.Failure(DayOsError.Validation(res.message))
            }
        })

        // ==================== 2. Day OS Global CRUD Tools ====================
        registry.register(object : AgentTool {
            override val toolId = "tasks.list"
            override val moduleId = "tasks"
            override val moduleDisplayName = "日常任务模块"
            override val accessMode = ToolAccessMode.READ
            override val description = "查询今日全部待办任务列表与完成状态"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val tasks = taskRepository.getTasksOnce()
                val text = tasks.joinToString("\n") {
                    "${if (it.completed) "[已完成]" else "[待办]"} ${it.title} (${it.timeLabel})"
                }
                return AppResult.Success(
                    ToolExecutionOutput(
                        summary = "共 ${tasks.size} 项任务，待完成 ${tasks.count { !it.completed }} 项",
                        payload = mapOf("tasks" to text)
                    )
                )
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "tasks.toggle"
            override val moduleId = "tasks"
            override val moduleDisplayName = "日常任务模块"
            override val accessMode = ToolAccessMode.WRITE
            override val description = "按标题关键词勾选完成或取消完成某项待办任务"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val keyword = params["keyword"].orEmpty()
                val match = taskRepository.getTasksOnce().firstOrNull {
                    it.title.contains(keyword, ignoreCase = true)
                } ?: return AppResult.Failure(DayOsError.NotFound("未找到包含「$keyword」的任务"))
                return when (val r = taskRepository.toggleTask(match.id)) {
                    is AppResult.Success -> AppResult.Success(ToolExecutionOutput("已更新任务「${match.title}」状态，当前进度 ${r.data}%"))
                    is AppResult.Failure -> r
                }
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "tasks.delete"
            override val moduleId = "tasks"
            override val moduleDisplayName = "日常任务模块"
            override val accessMode = ToolAccessMode.WRITE
            override val isSensitive = true
            override val description = "删除指定的待办任务（敏感操作，需二次确认）"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val keyword = params["keyword"].orEmpty()
                val match = taskRepository.getTasksOnce().firstOrNull {
                    it.title.contains(keyword, ignoreCase = true)
                } ?: return AppResult.Failure(DayOsError.NotFound("未找到包含「$keyword」的任务"))
                return when (val r = taskRepository.deleteTask(match.id)) {
                    is AppResult.Success -> AppResult.Success(ToolExecutionOutput("已删除待办任务：${match.title}"))
                    is AppResult.Failure -> r
                }
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "body.log_water"
            override val moduleId = "body"
            override val moduleDisplayName = "身体与饮水模块"
            override val accessMode = ToolAccessMode.WRITE
            override val description = "记录一次饮水量（毫升）"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val ml = params["ml"]?.toIntOrNull()?.coerceIn(50, 2000) ?: 250
                return when (val r = bodyRepository.addWaterIntake(ml)) {
                    is AppResult.Success -> AppResult.Success(ToolExecutionOutput("已记录饮水 +${ml}ml，今日累计 ${r.data}ml"))
                    is AppResult.Failure -> r
                }
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "body.log_weight"
            override val moduleId = "body"
            override val moduleDisplayName = "身体管理模块"
            override val accessMode = ToolAccessMode.WRITE
            override val description = "记录最新体重（kg）"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val kg = params["kg"]?.toFloatOrNull()
                    ?: return AppResult.Failure(DayOsError.Validation("请提供有效体重数值"))
                return when (val r = bodyRepository.recordWeight(kg)) {
                    is AppResult.Success -> AppResult.Success(ToolExecutionOutput("已记录最新体重 ${String.format(Locale.US, "%.1f", kg)} kg"))
                    is AppResult.Failure -> r
                }
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "diet.search_recipes"
            override val moduleId = "body"
            override val moduleDisplayName = "下厨房菜谱检索"
            override val accessMode = ToolAccessMode.READ
            override val description = "实时调用下厨房公开接口搜索菜谱、评分、做过人数与食材做法"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val client = xiachufangRecipeClient
                    ?: return AppResult.Failure(DayOsError.Unexpected("下厨房菜谱客户端尚未初始化"))
                val keyword = params["keyword"].orEmpty().trim().ifBlank { "减脂鸡胸肉" }
                return when (val res = client.searchRecipes(keyword, size = 6)) {
                    is AppResult.Success -> {
                        val cards = res.data
                        if (cards.isEmpty()) {
                            AppResult.Success(ToolExecutionOutput("下厨房未检索到与「$keyword」相关的菜谱"))
                        } else {
                            val topDetail = client.fetchRecipeDetail(cards.first().id)
                            val listSummary = cards.take(5).mapIndexed { idx, c ->
                                val ingLabel = if (c.ingredientCount > 0) "${c.ingredientCount}味食材" else "家常做法"
                                "${idx + 1}. ${c.name}（$ingLabel · 作者 ${c.author.ifBlank { "下厨房厨友" }}）"
                            }.joinToString("\n")
                            val detailBlock = if (topDetail is AppResult.Success) {
                                val d = topDetail.data
                                val ings = d.ingredients.take(8).joinToString("、") {
                                    if (it.amount.isNotBlank()) "${it.name}${it.amount}" else it.name
                                }
                                val stepsPreview = d.steps.take(3).joinToString("\n") { "  ${it.index}. ${it.text}" }
                                "\n\n首推菜谱「${d.name}」估算约 ${d.estimatedKcal} kcal/份\n核心食材：$ings\n关键步骤：\n$stepsPreview"
                            } else ""
                            AppResult.Success(
                                ToolExecutionOutput(
                                    summary = "下厨房检索「$keyword」命中 ${cards.size} 道菜谱",
                                    payload = mapOf("recipes" to (listSummary + detailBlock))
                                )
                            )
                        }
                    }
                    is AppResult.Failure -> res
                }
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "assets.analyze_debts"
            override val moduleId = "assets"
            override val moduleDisplayName = "负债与资产分析"
            override val accessMode = ToolAccessMode.READ
            override val description = "基于统一 3% 提前还款违约金与剩余本息算法分析全部负债与资产结构"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val state = assetRepository.getAssetStateOnce()
                val advice = DebtLoanCalculator.buildPortfolioAssetAdvice(state)
                val formattedAdvice = buildString {
                    appendLine("财务健康评分：${advice.healthScore} 分（${advice.healthLevel}）")
                    appendLine("资产负债率：${advice.debtToAssetRatioPercent}% · 储蓄率：${advice.savingsRatePercent}%")
                    advice.highlights.forEach { appendLine("• $it") }
                    append("建议：${advice.actionSuggestion}")
                }
                return AppResult.Success(
                    ToolExecutionOutput(
                        summary = "已分析 ${state.liabilities.size} 笔负债（剩余负债 ¥${state.totalLiabilities.toInt()}）",
                        payload = mapOf("advice" to formattedAdvice)
                    )
                )
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "assets.add_storage_item"
            override val moduleId = "assets"
            override val moduleDisplayName = "储物箱资产"
            override val accessMode = ToolAccessMode.WRITE
            override val description = "向个人储物箱登记一件实物资产"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val name = params["name"].orEmpty().ifBlank { "未命名物品" }
                val price = params["price"]?.toDoubleOrNull() ?: 0.0
                val location = params["location"].orEmpty().ifBlank { "家中储物间" }
                val item = StorageItem(
                    id = IdGenerator.newId("stg"),
                    name = name,
                    category = params["category"].orEmpty().ifBlank { "个人物品" },
                    location = location,
                    purchasePrice = price,
                    estimatedValue = price * 0.85,
                    purchaseDate = TimeSpec.todayIso(),
                    status = "使用中",
                    note = "由 AI 助手登记"
                )
                return when (val r = assetRepository.upsertStorageItem(item)) {
                    is AppResult.Success -> AppResult.Success(ToolExecutionOutput("已将「$name」(¥${price.toInt()}) 存入储物箱 · $location"))
                    is AppResult.Failure -> r
                }
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "extensions.add_diary"
            override val moduleId = "tasks"
            override val moduleDisplayName = "日记模块"
            override val accessMode = ToolAccessMode.WRITE
            override val description = "新增一条本地个人日记"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val title = params["title"].orEmpty().ifBlank { "AI 记录随笔" }
                val content = params["content"].orEmpty().ifBlank { title }
                return when (val r = extensionRepository.addDiaryEntry(title, content, "平静", "AI记录")) {
                    is AppResult.Success -> AppResult.Success(ToolExecutionOutput("已保存日记：$title"))
                    is AppResult.Failure -> r
                }
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "memory.add"
            override val moduleId = "tasks"
            override val moduleDisplayName = "长期记忆库"
            override val accessMode = ToolAccessMode.WRITE
            override val description = "将用户偏好、重要事实或目标写入跨会话长期记忆库"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val content = params["content"].orEmpty().trim()
                if (content.isBlank()) return AppResult.Failure(DayOsError.Validation("记忆内容不能为空"))
                val category = params["category"].orEmpty().ifBlank { "个人偏好" }
                return when (val r = aiSettingsRepository.addMemory(category, content, "ai_cabin")) {
                    is AppResult.Success -> AppResult.Success(ToolExecutionOutput("已写入长期记忆：$content"))
                    is AppResult.Failure -> r
                }
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "channel.push_feishu"
            override val moduleId = "device"
            override val moduleDisplayName = "飞书消息桥接"
            override val accessMode = ToolAccessMode.WRITE
            override val isSensitive = true
            override val description = "向已配置的飞书群机器人发送真实消息（敏感操作，需二次确认）"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val channels = aiSettingsRepository.getChannelIntegrationsOnce()
                val cfg = channels.firstOrNull { it.id == "feishu" }
                    ?: return AppResult.Failure(DayOsError.NotFound("未找到飞书配置"))
                val title = params["title"].orEmpty().ifBlank { "Day OS 个人助手推送" }
                val body = params["body"].orEmpty().ifBlank { "来自 Day OS 的即时同步消息" }
                return when (val res = channelBridgeClient.pushMessage(cfg, "【$title】\n$body")) {
                    is AppResult.Success -> AppResult.Success(ToolExecutionOutput(res.data.message))
                    is AppResult.Failure -> res
                }
            }
        })

        registry.register(object : AgentTool {
            override val toolId = "channel.push_wechat_claw"
            override val moduleId = "device"
            override val moduleDisplayName = "微信 Claw 桥接"
            override val accessMode = ToolAccessMode.WRITE
            override val isSensitive = true
            override val description = "通过已配置的微信 Claw Bridge 发送真实消息（敏感操作，需二次确认）"
            override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
                val channels = aiSettingsRepository.getChannelIntegrationsOnce()
                val cfg = channels.firstOrNull { it.id == "wechat_claw" }
                    ?: return AppResult.Failure(DayOsError.NotFound("未找到微信 Claw 配置"))
                val title = params["title"].orEmpty().ifBlank { "Day OS 同步" }
                val body = params["body"].orEmpty().ifBlank { "来自 Day OS 的即时推送" }
                return when (val res = channelBridgeClient.pushMessage(cfg, "【$title】\n$body")) {
                    is AppResult.Success -> AppResult.Success(ToolExecutionOutput(res.data.message))
                    is AppResult.Failure -> res
                }
            }
        })
    }
}
