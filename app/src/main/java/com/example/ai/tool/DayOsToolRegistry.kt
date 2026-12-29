package com.example.ai.tool

import com.example.ai.contract.AgentTool
import com.example.ai.contract.ToolAccessMode
import com.example.ai.contract.ToolExecutionOutput
import com.example.ai.contract.ToolPermissionGuard
import com.example.ai.contract.ToolRegistry
import com.example.core.result.AppResult
import com.example.core.result.DayOsError
import com.example.data.TaskPriority
import com.example.domain.repository.AssetRepository
import com.example.domain.repository.BodyRepository
import com.example.domain.repository.PlanRepository
import com.example.domain.repository.ProfileRepository
import com.example.domain.usecase.CreateTaskUseCase
import com.example.domain.usecase.RecordTransactionUseCase
import java.util.Locale

class DefaultToolRegistry(
    private val permissionGuard: ToolPermissionGuard
) : ToolRegistry {

    private val tools = linkedMapOf<String, AgentTool>()

    override fun register(tool: AgentTool) {
        tools[tool.toolId] = tool
    }

    override fun registeredTools(): List<AgentTool> = tools.values.toList()

    override suspend fun invokeGuarded(toolId: String, params: Map<String, String>): AppResult<ToolExecutionOutput> {
        val tool = tools[toolId]
            ?: return AppResult.Failure(DayOsError.NotFound("未注册工具：$toolId"))
        return when (val auth = permissionGuard.authorize(tool.moduleId, tool.accessMode)) {
            is AppResult.Failure -> auth
            is AppResult.Success -> tool.execute(params)
        }
    }
}

class ReadBodySummaryTool(
    private val profileRepository: ProfileRepository,
    private val bodyRepository: BodyRepository
) : AgentTool {
    override val toolId = "body.read_summary"
    override val moduleId = "body"
    override val moduleDisplayName = "身体与睡眠模块"
    override val accessMode = ToolAccessMode.READ
    override val description = "读取当前体重、BMI、体脂率及昨晚睡眠质量摘要"

    override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
        val profile = profileRepository.getProfileOnce()
        val body = bodyRepository.getBodyStateOnce()
        val summary = "体重 ${profile.currentWeightKg}kg (BMI ${String.format(Locale.US, "%.1f", profile.bmi)})，昨晚睡眠 ${body.sleep.score} 分"
        return AppResult.Success(
            ToolExecutionOutput(
                summary = summary,
                payload = mapOf(
                    "weightKg" to profile.currentWeightKg.toString(),
                    "weightLostKg" to String.format(Locale.US, "%.1f", profile.weightLostKg),
                    "sleepScore" to body.sleep.score.toString(),
                    "deepSleepPercent" to body.sleep.deepSleepPercent.toString(),
                    "recoveryStatus" to body.sleep.recoveryStatus
                )
            )
        )
    }
}

class ReadPlanStatusTool(
    private val planRepository: PlanRepository
) : AgentTool {
    override val toolId = "plan.read_status"
    override val moduleId = "plan"
    override val moduleDisplayName = "计划维护模块"
    override val accessMode = ToolAccessMode.READ
    override val description = "读取当前周计划版本、锁定状态、稳定性及剩余调整额度"

    override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
        val plan = planRepository.getPlanStateOnce()
        val remaining = (plan.weeklyAdjustmentsLimit - plan.weeklyAdjustmentsUsed).coerceAtLeast(0)
        return AppResult.Success(
            ToolExecutionOutput(
                summary = "版本 ${plan.currentVersion} · 稳定性 ${plan.stabilityPercent}% · 剩余调整 $remaining 次",
                payload = mapOf(
                    "version" to plan.currentVersion,
                    "locked" to plan.isPlanLocked.toString(),
                    "stability" to plan.stabilityPercent.toString(),
                    "remainingAdjustments" to remaining.toString()
                )
            )
        )
    }
}

class ReadAssetSummaryTool(
    private val assetRepository: AssetRepository
) : AgentTool {
    override val toolId = "assets.read_summary"
    override val moduleId = "assets"
    override val moduleDisplayName = "资产管理模块"
    override val accessMode = ToolAccessMode.READ
    override val description = "读取本地净资产、本月支出与预算执行情况"

    override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
        val assets = assetRepository.getAssetStateOnce()
        val netWan = String.format(Locale.US, "%.1f", assets.netWorth / 10000.0)
        val expense = String.format(Locale.US, "%.0f", assets.monthlyExpense)
        return AppResult.Success(
            ToolExecutionOutput(
                summary = "净资产约 ${netWan} 万元 · 本月支出 ¥${expense}",
                payload = mapOf(
                    "netWorthWan" to netWan,
                    "monthlyExpense" to expense,
                    "monthlyBudget" to assets.monthlyBudget.toInt().toString()
                )
            )
        )
    }
}

class CreateTaskTool(
    private val createTaskUseCase: CreateTaskUseCase
) : AgentTool {
    override val toolId = "tasks.create"
    override val moduleId = "tasks"
    override val moduleDisplayName = "日常任务模块"
    override val accessMode = ToolAccessMode.WRITE
    override val description = "向本地任务库新增一条待办事项"

    override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
        val title = params["title"].orEmpty().ifBlank { "晚间核心拉伸与 15 分钟复盘" }
        val time = params["time"].orEmpty().ifBlank { "21:00" }
        return when (val res = createTaskUseCase(title, "AI 推荐", time, TaskPriority.MEDIUM, "仅今日")) {
            is AppResult.Success -> AppResult.Success(ToolExecutionOutput(summary = "已创建待办：$title"))
            is AppResult.Failure -> res
        }
    }
}

class RecordExpenseTool(
    private val recordTransactionUseCase: RecordTransactionUseCase,
    private val assetRepository: AssetRepository
) : AgentTool {
    override val toolId = "assets.record_expense"
    override val moduleId = "assets"
    override val moduleDisplayName = "资产管理模块"
    override val accessMode = ToolAccessMode.WRITE
    override val description = "记录一笔本地支出并原子更新对应账户余额"

    override suspend fun execute(params: Map<String, String>): AppResult<ToolExecutionOutput> {
        val title = params["title"].orEmpty().ifBlank { "健康轻食午餐" }
        val amount = params["amountYuan"]?.toDoubleOrNull() ?: 48.0
        val accounts = assetRepository.getAssetStateOnce().accounts
        val targetAcc = accounts.firstOrNull { it.channel == "微信" } ?: accounts.firstOrNull()
            ?: return AppResult.Failure(DayOsError.NotFound("未找到可用资金账户"))
        return when (val res = recordTransactionUseCase(title, "餐饮饮食", targetAcc.id, amount, isIncome = false)) {
            is AppResult.Success -> AppResult.Success(ToolExecutionOutput(summary = "已记入支出 ¥${amount.toInt()}"))
            is AppResult.Failure -> res
        }
    }
}
