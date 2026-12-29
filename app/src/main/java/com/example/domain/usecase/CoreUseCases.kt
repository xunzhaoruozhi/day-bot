package com.example.domain.usecase

import com.example.core.common.MoneyCents
import com.example.core.event.DomainEvent
import com.example.core.event.DomainEventBus
import com.example.core.result.AppResult
import com.example.core.result.DayOsError
import com.example.data.AiPlanAssessment
import com.example.data.PlanState
import com.example.data.TaskPriority
import com.example.domain.repository.AssetRepository
import com.example.domain.repository.BodyRepository
import com.example.domain.repository.PlanRepository
import com.example.domain.repository.TaskRepository

/**
 * Pure domain use case for recording an asset transaction in integer cents with strict validation.
 */
class RecordTransactionUseCase(
    private val assetRepository: AssetRepository,
    private val eventBus: DomainEventBus
) {
    suspend operator fun invoke(
        title: String,
        category: String,
        accountId: String,
        amountYuan: Double,
        isIncome: Boolean
    ): AppResult<String> {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) {
            return AppResult.Failure(DayOsError.Validation("请输入账单项目名称"))
        }
        val money = MoneyCents.fromYuan(amountYuan)
        if (money.cents <= 0L) {
            return AppResult.Failure(DayOsError.Validation("金额必须大于 0"))
        }
        val result = assetRepository.recordTransaction(
            title = trimmedTitle,
            category = category.ifBlank { "日常消费" },
            accountId = accountId,
            amount = money,
            isIncome = isIncome
        )
        if (result is AppResult.Success) {
            val signed = if (isIncome) money.cents else -money.cents
            eventBus.emit(DomainEvent.TransactionRecorded(result.data, signed))
        }
        return result
    }
}

/**
 * Pure domain use case for evaluating a plan maintenance request without mutating state yet.
 */
class EvaluatePlanAdjustmentUseCase {
    operator fun invoke(
        currentPlan: PlanState,
        dateLabel: String,
        reasonCategory: String,
        explanation: String
    ): AppResult<AiPlanAssessment> {
        if (dateLabel.isBlank()) {
            return AppResult.Failure(DayOsError.Validation("请选择需要调整的日期"))
        }
        val currentStability = currentPlan.stabilityPercent
        val penalty = if (reasonCategory.contains("身体不适")) 2 else 4
        val nextStability = (currentStability - penalty).coerceAtLeast(70)
        val assessment = AiPlanAssessment(
            targetDateLabel = dateLabel,
            reasonCategory = reasonCategory,
            explanation = explanation.ifBlank { "因${reasonCategory}需临时微调当日安排。" },
            verdict = if (currentPlan.weeklyAdjustmentsUsed < currentPlan.weeklyAdjustmentsLimit) {
                "可调整 · 低风险"
            } else {
                "接近本周上限 · 谨慎微调"
            },
            goalImpact = "轻微（约 +0.2 kg 短期波动）",
            stabilityBefore = currentStability,
            stabilityAfter = nextStability,
            etaBeforeDays = 48,
            etaAfterDays = 49,
            recommendations = listOf(
                "$dateLabel：调整为弹性休息日，饮食热量上限放宽至 2,050 kcal",
                "次日补偿：有氧训练延长 10 分钟（40 → 50 分钟）以平衡热量盈余",
                "本周总运动量：180 分钟 → 165 分钟，核心训练节奏不受破坏",
                "其余周计划与长期里程碑保持锁定不变"
            ),
            beforeSummary = "$dateLabel 原计划：有氧训练 40 分钟，饮食控制 1,850 kcal",
            afterSummary = "$dateLabel 调整后：弹性休息日，饮食 ≤ 2,050 kcal，次日温和补偿 10 分钟有氧"
        )
        return AppResult.Success(assessment)
    }
}

/**
 * Applies an evaluated plan adjustment atomically and notifies cross-module observers.
 */
class ApplyPlanMaintenanceUseCase(
    private val planRepository: PlanRepository,
    private val eventBus: DomainEventBus
) {
    suspend operator fun invoke(assessment: AiPlanAssessment): AppResult<String> {
        val result = planRepository.applyPlanAssessment(assessment)
        if (result is AppResult.Success) {
            val numericCode = result.data.removePrefix("v").replace(".", "").toIntOrNull() ?: 13
            eventBus.emit(DomainEvent.PlanVersionUpdated("plan_weekly_active", numericCode))
        }
        return result
    }
}

/**
 * Validates and persists body circumference updates using unified millimeter storage.
 */
class UpdateBodyMeasurementUseCase(
    private val bodyRepository: BodyRepository
) {
    suspend operator fun invoke(partKey: String, valueCm: Float): AppResult<Unit> {
        if (valueCm < 15f || valueCm > 250f) {
            return AppResult.Failure(DayOsError.Validation("围度数值超出合理范围 (15 - 250 cm)"))
        }
        return bodyRepository.updateMeasurement(partKey, valueCm)
    }
}

/**
 * Toggles a task and synchronizes weekly plan completion percent in a decoupled manner.
 */
class ToggleTaskWithPlanSyncUseCase(
    private val taskRepository: TaskRepository,
    private val planRepository: PlanRepository,
    private val eventBus: DomainEventBus
) {
    suspend operator fun invoke(taskId: String): AppResult<Unit> {
        return when (val result = taskRepository.toggleTask(taskId)) {
            is AppResult.Success -> {
                planRepository.syncCompletionPercent(result.data)
                eventBus.emit(DomainEvent.TaskCompletionChanged(taskId, true))
                AppResult.Success(Unit)
            }
            is AppResult.Failure -> result
        }
    }
}

class CreateTaskUseCase(
    private val taskRepository: TaskRepository
) {
    suspend operator fun invoke(
        title: String,
        category: String,
        timeLabel: String,
        priority: TaskPriority,
        repeatRule: String
    ): AppResult<String> {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) {
            return AppResult.Failure(DayOsError.Validation("任务标题不能为空"))
        }
        return taskRepository.addTask(
            title = trimmed,
            category = category.ifBlank { "效率" },
            timeLabel = timeLabel.ifBlank { "今天" },
            priority = priority,
            repeatRule = repeatRule.ifBlank { "仅今日" }
        )
    }
}
