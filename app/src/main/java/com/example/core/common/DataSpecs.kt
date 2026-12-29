package com.example.core.common

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Unified unique identifier generator with semantic domain prefixes.
 */
object IdGenerator {
    fun newId(prefix: String): String {
        val raw = UUID.randomUUID().toString().replace("-", "").take(12)
        return "${prefix}_$raw"
    }
}

/**
 * Unified time and calendar-day specification (API 24+ compatible without desugaring dependency).
 * Canonical storage uses UTC epoch milliseconds + ISO-8601 local date ("YYYY-MM-DD").
 */
object TimeSpec {
    private const val ISO_DATE_PATTERN = "yyyy-MM-dd"
    private const val SHORT_MD_PATTERN = "MM/dd"
    private const val HM_PATTERN = "HH:mm"

    fun nowEpochMs(): Long = System.currentTimeMillis()

    fun todayIso(nowMs: Long = nowEpochMs()): String {
        val fmt = SimpleDateFormat(ISO_DATE_PATTERN, Locale.US)
        return fmt.format(Date(nowMs))
    }

    fun offsetDateIso(daysOffset: Int, baseEpochMs: Long = nowEpochMs()): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = baseEpochMs
            add(Calendar.DAY_OF_YEAR, daysOffset)
        }
        return SimpleDateFormat(ISO_DATE_PATTERN, Locale.US).format(cal.time)
    }

    fun formatShortMonthDay(isoDate: String): String {
        return try {
            val parsed = SimpleDateFormat(ISO_DATE_PATTERN, Locale.US).parse(isoDate)
            if (parsed != null) SimpleDateFormat(SHORT_MD_PATTERN, Locale.US).format(parsed) else isoDate
        } catch (_: Exception) {
            isoDate
        }
    }

    fun formatTimeOfDay(epochMs: Long): String {
        return SimpleDateFormat(HM_PATTERN, Locale.US).format(Date(epochMs))
    }

    fun formatRelativeOrClock(epochMs: Long, nowMs: Long = nowEpochMs()): String {
        val diffMs = (nowMs - epochMs).coerceAtLeast(0L)
        return when {
            diffMs < 120_000L -> "刚刚"
            diffMs < 3_600_000L -> "${diffMs / 60_000L} 分钟前"
            todayIso(epochMs) == todayIso(nowMs) -> formatTimeOfDay(epochMs)
            else -> formatShortMonthDay(todayIso(epochMs))
        }
    }

    fun hhMmToMinutes(hhMm: String, fallbackMinutes: Int): Int {
        val parts = hhMm.split(":")
        if (parts.size != 2) return fallbackMinutes
        val h = parts[0].toIntOrNull() ?: return fallbackMinutes
        val m = parts[1].toIntOrNull() ?: return fallbackMinutes
        if (h !in 0..23 || m !in 0..59) return fallbackMinutes
        return h * 60 + m
    }

    fun minutesToHhMm(totalMinutes: Int): String {
        val safe = ((totalMinutes % 1440) + 1440) % 1440
        val h = safe / 60
        val m = safe % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun formatDurationHoursMinutes(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return "${h}h ${m}m"
    }
}

/**
 * Unified physical measurement unit conversions.
 * All persisted values use deterministic integer base units to eliminate floating-point drift.
 */
object UnitSpec {
    fun weightKgToTenthKg(kg: Float): Int = (kg * 10f).roundToInt().coerceIn(200, 3000)
    fun tenthKgToWeightKg(tenthKg: Int): Float = tenthKg / 10f

    fun cmToMm(cm: Float): Int = (cm * 10f).roundToInt().coerceIn(100, 3000)
    fun mmToCm(mm: Int): Float = mm / 10f

    fun percentToPermille(percent: Float): Int = (percent * 10f).roundToInt().coerceIn(0, 1000)
    fun permilleToPercent(permille: Int): Float = permille / 10f

    fun computeBmi(weightTenthKg: Int, heightMm: Int): Float {
        val kg = tenthKgToWeightKg(weightTenthKg)
        val meters = (heightMm / 1000f).coerceAtLeast(0.5f)
        return kg / (meters * meters)
    }

    fun formatBytes(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
            else -> "$bytes B"
        }
    }
}

/**
 * Unified integer-cent currency value object to avoid IEEE-754 floating-point drift in asset accounting.
 */
@JvmInline
value class MoneyCents(val cents: Long) {
    operator fun plus(other: MoneyCents): MoneyCents = MoneyCents(cents + other.cents)
    operator fun minus(other: MoneyCents): MoneyCents = MoneyCents(cents - other.cents)
    operator fun unaryMinus(): MoneyCents = MoneyCents(-cents)

    fun toYuanDouble(): Double = cents / 100.0
    fun toWanFloat(): Float = (cents / 1_000_000.0).toFloat()

    fun formatYuan(includeDecimals: Boolean = true): String {
        val yuan = cents / 100.0
        return if (includeDecimals) {
            String.format(Locale.US, "%,.2f", yuan)
        } else {
            String.format(Locale.US, "%,.0f", yuan)
        }
    }

    fun absCents(): MoneyCents = MoneyCents(abs(cents))

    companion object {
        const val DEFAULT_CURRENCY = "CNY"
        val ZERO = MoneyCents(0L)

        fun fromYuan(yuan: Double): MoneyCents = MoneyCents((yuan * 100.0).roundToLong())
        fun fromYuanString(input: String): MoneyCents? {
            val cleaned = input.trim().replace(",", "")
            val value = cleaned.toDoubleOrNull() ?: return null
            return fromYuan(value)
        }
    }
}

/**
 * Monotonic integer plan version code (e.g. code 12 -> "v1.2").
 */
@JvmInline
value class PlanVersion(val code: Int) {
    fun nextMinor(): PlanVersion = PlanVersion(code + 1)
    fun format(): String {
        val major = (code / 10).coerceAtLeast(1)
        val minor = code % 10
        return "v$major.$minor"
    }
}
