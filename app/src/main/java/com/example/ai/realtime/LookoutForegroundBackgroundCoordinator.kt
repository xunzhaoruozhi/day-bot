package com.example.ai.realtime

import com.example.ai.contract.AiAgentEngine
import com.example.core.common.IdGenerator
import com.example.core.result.AppResult
import com.example.data.BackgroundAgentJob
import com.example.data.PendingSensitiveAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Clean-room Foreground–Background Dual-Model Coordinator inspired by Lookout.
 *
 * Foreground (MOSS-Live) handles low-latency listening, speaking, and visual perception without blocking.
 * Background (AgentHarnessEngine) concurrently runs complex multi-step reasoning, Android device tools,
 * and local Day OS CRUD — reporting back proactively via callback when complete, while honoring
 * sensitive-action confirmation, pause, and human takeover at any moment.
 */
class LookoutForegroundBackgroundCoordinator(
    private val agentEngine: AiAgentEngine,
    private val scope: CoroutineScope,
    private val onProactiveAnnouncement: (String) -> Unit
) {
    private val _jobs = MutableStateFlow<List<BackgroundAgentJob>>(emptyList())
    val jobs: StateFlow<List<BackgroundAgentJob>> = _jobs.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _pendingSensitive = MutableStateFlow<PendingSensitiveAction?>(null)
    val pendingSensitive: StateFlow<PendingSensitiveAction?> = _pendingSensitive.asStateFlow()

    private val activeCoroutines = mutableMapOf<String, Job>()

    fun dispatchBackgroundTask(
        prompt: String,
        sessionId: String = "session_cabin_main"
    ): String {
        val jobId = IdGenerator.newId("bgjob")
        val nowLabel = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val initialJob = BackgroundAgentJob(
            id = jobId,
            title = prompt.take(28),
            status = if (_isPaused.value) "PAUSED" else "RUNNING",
            latestStep = "后台推理模型已接单，正在规划工具链...",
            createdLabel = nowLabel
        )
        _jobs.value = (listOf(initialJob) + _jobs.value).take(12)

        val coroutine = scope.launch(Dispatchers.IO) {
            while (_isPaused.value) {
                updateJob(jobId) { it.copy(status = "PAUSED", latestStep = "已暂停，等待恢复或人工接管") }
                delay(400L)
            }
            updateJob(jobId) { it.copy(status = "RUNNING", latestStep = "正在调用本机工具与记忆库...") }

            when (val result = agentEngine.processSessionMessage(sessionId, prompt, null) {}) {
                is AppResult.Success -> {
                    val sensitive = result.data.pendingSensitiveAction
                    if (sensitive != null) {
                        _pendingSensitive.value = sensitive
                        updateJob(jobId) {
                            it.copy(
                                status = "WAITING_CONFIRMATION",
                                latestStep = "触发敏感操作保护：${sensitive.title}",
                                resultSummary = sensitive.detail
                            )
                        }
                        onProactiveAnnouncement("后台任务需要你的确认：${sensitive.title}，请在界面上确认或取消。")
                    } else {
                        val summary = result.data.replyMessage.text
                        updateJob(jobId) {
                            it.copy(
                                status = "COMPLETED",
                                latestStep = "任务执行完成（调用 ${result.data.replyMessage.toolSteps.size} 个步骤）",
                                resultSummary = summary
                            )
                        }
                        onProactiveAnnouncement("后台任务「${prompt.take(16)}」已完成。${summary.take(120)}")
                    }
                }
                is AppResult.Failure -> {
                    updateJob(jobId) {
                        it.copy(
                            status = "FAILED",
                            latestStep = "执行中断：${result.error.userMessage}",
                            resultSummary = result.error.userMessage
                        )
                    }
                    onProactiveAnnouncement("后台任务未能完成：${result.error.userMessage}")
                }
            }
            activeCoroutines.remove(jobId)
        }
        activeCoroutines[jobId] = coroutine
        return jobId
    }

    fun togglePauseAll() {
        val next = !_isPaused.value
        _isPaused.value = next
        if (next) {
            _jobs.value = _jobs.value.map {
                if (it.status == "RUNNING") it.copy(status = "PAUSED", latestStep = "已被用户暂停，可随时恢复或接管") else it
            }
        }
    }

    fun humanTakeover(jobId: String) {
        activeCoroutines.remove(jobId)?.cancel()
        updateJob(jobId) {
            it.copy(
                status = "PAUSED",
                latestStep = "已交由人工接管，自动步骤已中止"
            )
        }
    }

    fun approvePendingSensitiveAction() {
        val action = _pendingSensitive.value ?: return
        _pendingSensitive.value = null
        scope.launch(Dispatchers.IO) {
            when (val res = agentEngine.executeConfirmedSensitiveAction(action)) {
                is AppResult.Success -> {
                    onProactiveAnnouncement("敏感操作已按确认执行：${res.data.text.take(100)}")
                }
                is AppResult.Failure -> {
                    onProactiveAnnouncement("敏感操作执行失败：${res.error.userMessage}")
                }
            }
        }
    }

    fun rejectPendingSensitiveAction() {
        val action = _pendingSensitive.value ?: return
        _pendingSensitive.value = null
        onProactiveAnnouncement("已取消敏感操作：${action.title}")
    }

    private fun updateJob(jobId: String, transform: (BackgroundAgentJob) -> BackgroundAgentJob) {
        _jobs.value = _jobs.value.map { if (it.id == jobId) transform(it) else it }
    }
}
