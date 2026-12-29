package com.example.core.result

/**
 * Structured error taxonomy shared across Domain, Data, AI, and UI layers.
 */
sealed class DayOsError(val userMessage: String, val cause: Throwable? = null) {
    class Validation(message: String) : DayOsError(message)
    class Storage(message: String, cause: Throwable? = null) : DayOsError(message, cause)
    class PermissionDenied(val moduleId: String, message: String) : DayOsError(message)
    class PlanLocked(message: String) : DayOsError(message)
    class NotFound(message: String) : DayOsError(message)
    class Unexpected(message: String, cause: Throwable? = null) : DayOsError(message, cause)
}

/**
 * Standardized outcome wrapper for local persistence, use cases, and AI tool calls.
 */
sealed class AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>()
    data class Failure(val error: DayOsError) : AppResult<Nothing>()

    inline fun onSuccess(block: (T) -> Unit): AppResult<T> {
        if (this is Success) block(data)
        return this
    }

    inline fun onFailure(block: (DayOsError) -> Unit): AppResult<T> {
        if (this is Failure) block(error)
        return this
    }
}

suspend inline fun <T> runStorageSafe(
    errorMessage: String = "本地数据写入失败，请稍后重试",
    crossinline block: suspend () -> T
): AppResult<T> {
    return try {
        AppResult.Success(block())
    } catch (e: IllegalArgumentException) {
        AppResult.Failure(DayOsError.Validation(e.message ?: "输入参数无效"))
    } catch (e: Exception) {
        AppResult.Failure(DayOsError.Storage(errorMessage, e))
    }
}
