package com.example.ai.permission

import com.example.ai.contract.ToolAccessMode
import com.example.ai.contract.ToolPermissionGuard
import com.example.core.result.AppResult
import com.example.core.result.DayOsError
import com.example.domain.repository.AiSettingsRepository

/**
 * Enforces persisted local module read/write permissions before any AI tool can access user data.
 */
class LocalToolPermissionGuard(
    private val aiSettingsRepository: AiSettingsRepository
) : ToolPermissionGuard {

    override suspend fun authorize(moduleId: String, mode: ToolAccessMode): AppResult<Unit> {
        val requireWrite = mode == ToolAccessMode.WRITE
        val allowed = aiSettingsRepository.checkPermission(moduleId, requireWrite)
        return if (allowed) {
            AppResult.Success(Unit)
        } else {
            val verb = if (requireWrite) "写入" else "读取"
            AppResult.Failure(
                DayOsError.PermissionDenied(
                    moduleId = moduleId,
                    message = "已拦截：AI 暂未获得「$moduleId」模块的${verb}权限，请在「我的 → 权限与备份」中授权。"
                )
            )
        }
    }
}
