package com.example.ai.channel

import com.example.core.result.AppResult
import com.example.core.result.DayOsError
import com.example.core.security.LocalSecretStore
import com.example.data.ChannelIntegrationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class ChannelProbeResult(
    val connected: Boolean,
    val latencyMs: Int,
    val message: String
)

/**
 * Real HTTP connector for Feishu (飞书自定义机器人 / Webhook) and WeChat Claw (微信 Claw / OpenClaw Bridge).
 * Stores tokens/signing secrets in encrypted LocalSecretStore and performs genuine HTTP requests
 * — never fakes a passing status on invalid/placeholder endpoints.
 */
class ChannelBridgeClient(
    private val secretStore: LocalSecretStore
) {

    suspend fun testConnection(config: ChannelIntegrationConfig): AppResult<ChannelProbeResult> {
        val pingText = "【Day OS 连接校验】通道「${config.displayName}」已成功连通，支持本地主动摘要推送与 Agent 跨端协同。"
        return pushMessage(config, pingText)
    }

    suspend fun pushMessage(
        config: ChannelIntegrationConfig,
        text: String
    ): AppResult<ChannelProbeResult> = withContext(Dispatchers.IO) {
        val urlStr = config.endpointUrl.trim()
        val parsed = runCatching { URI(urlStr) }.getOrNull()
        if (parsed == null || (parsed.scheme != "http" && parsed.scheme != "https") || parsed.host.isNullOrBlank()) {
            return@withContext AppResult.Failure(DayOsError.Validation("无效的 Webhook / 桥接地址，请填写完整的 http(s):// 地址"))
        }
        val lowerHost = parsed.host.lowercase()
        if (lowerHost == "example.com" || lowerHost.endsWith(".example.com") || urlStr.contains("your-webhook") || urlStr.contains("xxxxxxxx")) {
            return@withContext AppResult.Failure(DayOsError.Validation("当前为示例占位地址，请替换为真实的飞书或微信 Claw 地址"))
        }

        val rawSecret = secretStore.readSecret(secretRefFor(config.id)).orEmpty().trim()
        val startNs = System.nanoTime()
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 7000
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                if (config.id == CHANNEL_WECHAT_CLAW && rawSecret.isNotBlank() && !rawSecret.startsWith("unconfigured")) {
                    setRequestProperty("Authorization", "Bearer $rawSecret")
                    setRequestProperty("X-Claw-Token", rawSecret)
                }
            }

            val payload = when (config.id) {
                CHANNEL_FEISHU -> buildFeishuPayload(text, rawSecret)
                else -> buildWeChatClawPayload(text)
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }

            val code = conn.responseCode
            val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val responseBody = stream?.let { s ->
                BufferedReader(InputStreamReader(s, Charsets.UTF_8)).use { it.readText().take(360) }
            }.orEmpty()

            when {
                code in 200..299 -> {
                    // Feishu returns HTTP 200 even on business error with non-zero "code" or "StatusCode"
                    if (config.id == CHANNEL_FEISHU && (responseBody.contains("\"code\":19021") || responseBody.contains("\"code\":9499") || responseBody.contains("sign match fail"))) {
                        return@withContext AppResult.Failure(DayOsError.Validation("飞书签名或 Webhook 校验未通过：$responseBody"))
                    }
                    AppResult.Success(
                        ChannelProbeResult(
                            connected = true,
                            latencyMs = latencyMs,
                            message = "真实连通 · HTTP $code · ${latencyMs}ms"
                        )
                    )
                }
                code == 401 || code == 403 -> {
                    AppResult.Failure(DayOsError.Validation("鉴权失败 (HTTP $code)：请检查 Token / 签名密钥"))
                }
                code == 404 -> {
                    AppResult.Failure(DayOsError.Validation("接口路径不存在 (HTTP 404)：请核对 Webhook / Claw 路径"))
                }
                else -> {
                    AppResult.Failure(DayOsError.Unexpected("通道服务返回 HTTP $code"))
                }
            }
        } catch (ex: java.net.UnknownHostException) {
            AppResult.Failure(DayOsError.Validation("域名无法解析：${parsed.host}（请检查网络或桥接地址）"))
        } catch (ex: java.net.ConnectException) {
            AppResult.Failure(DayOsError.Validation("连接被拒绝：请确认本机/局域网 Claw 桥接服务已启动"))
        } catch (ex: java.net.SocketTimeoutException) {
            AppResult.Failure(DayOsError.Validation("请求超时 (>7s)，请检查网关或防火墙设置"))
        } catch (ex: Exception) {
            AppResult.Failure(DayOsError.Unexpected("推送异常：${ex.message ?: ex.javaClass.simpleName}"))
        } finally {
            conn?.disconnect()
        }
    }

    private fun buildFeishuPayload(text: String, signingSecret: String): String {
        val escaped = escapeJson(text)
        if (signingSecret.isBlank() || signingSecret.startsWith("unconfigured")) {
            return """{"msg_type":"text","content":{"text":"$escaped"}}"""
        }
        val timestampSec = (System.currentTimeMillis() / 1000L).toString()
        val sign = computeFeishuHmacSign(timestampSec, signingSecret)
        return """{"timestamp":"$timestampSec","sign":"$sign","msg_type":"text","content":{"text":"$escaped"}}"""
    }

    private fun buildWeChatClawPayload(text: String): String {
        val escaped = escapeJson(text)
        return """{"source":"day_os","channel":"wechat_claw","event":"assistant_digest","text":"$escaped","timestamp":${System.currentTimeMillis()}}"""
    }

    private fun computeFeishuHmacSign(timestampSec: String, secret: String): String {
        val stringToSign = "$timestampSec\n$secret"
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(stringToSign.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val bytes = mac.doFinal(ByteArray(0))
        return android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
    }

    private fun escapeJson(s: String): String =
        s.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "")

    companion object {
        const val CHANNEL_FEISHU = "feishu"
        const val CHANNEL_WECHAT_CLAW = "wechat_claw"

        fun secretRefFor(channelId: String): String = "secret_channel_${channelId.lowercase()}"
    }
}
