package com.example

import com.example.core.common.IdGenerator
import com.example.core.common.MoneyCents
import com.example.core.common.PlanVersion
import com.example.core.common.TimeSpec
import com.example.core.common.UnitSpec
import com.example.core.hardware.GpsPoint
import com.example.core.hardware.GpsWorkoutTracker
import com.example.core.hardware.MotionState
import com.example.core.hardware.SleepAcousticAnalyzer
import com.example.core.security.AndroidKeystoreSecretStore
import com.example.data.CalorieLookupCatalog
import com.example.domain.finance.DebtCalculationInput
import com.example.domain.finance.DebtLoanCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DayOsCoreSpecsTest {

    @Test
    fun `MoneyCents arithmetic preserves exact cent precision`() {
        val a = MoneyCents.fromYuan(19.99)
        val b = MoneyCents.fromYuan(0.01)
        val sum = a + b
        assertEquals(2000L, sum.cents)
        assertEquals("20.00", sum.formatYuan(includeDecimals = true))
    }

    @Test
    fun `UnitSpec converts weight length and BMI accurately`() {
        val weightTenth = UnitSpec.weightKgToTenthKg(74.6f)
        assertEquals(746, weightTenth)
        assertEquals(74.6f, UnitSpec.tenthKgToWeightKg(weightTenth), 0.001f)

        val waistMm = UnitSpec.cmToMm(84.0f)
        assertEquals(840, waistMm)
        assertEquals(84.0f, UnitSpec.mmToCm(waistMm), 0.001f)

        val bmi = UnitSpec.computeBmi(746, 1760)
        assertEquals(24.08f, bmi, 0.05f)
    }

    @Test
    fun `PlanVersion increments monotonically without float drift`() {
        val v12 = PlanVersion(12)
        assertEquals("v1.2", v12.format())
        assertEquals("v1.3", v12.nextMinor().format())
    }

    @Test
    fun `TimeSpec converts HHmm and durations deterministically`() {
        val mins = TimeSpec.hhMmToMinutes("23:05", 0)
        assertEquals(1385, mins)
        assertEquals("23:05", TimeSpec.minutesToHhMm(mins))
        assertEquals("7h 20m", TimeSpec.formatDurationHoursMinutes(440))
    }

    @Test
    fun `IdGenerator produces unique prefixed ids`() {
        val id1 = IdGenerator.newId("tsk")
        val id2 = IdGenerator.newId("tsk")
        assertTrue(id1.startsWith("tsk_"))
        assertNotEquals(id1, id2)
    }

    @Test
    fun `Secret masking redacts third party keys while preserving local markers`() {
        assertEquals("sk-day••••••••9a4f", AndroidKeystoreSecretStore.maskSecret("sk-dayos-secret-key-9a4f"))
        assertEquals("local-ollama-no-key", AndroidKeystoreSecretStore.maskSecret("local-ollama-no-key"))
    }

    @Test
    fun `GPS Haversine distance, motion state inference, and route codec work accurately`() {
        // ~111m for 0.001 deg latitude
        val meters = GpsWorkoutTracker.haversineMeters(31.2304, 121.4737, 31.2314, 121.4737)
        assertTrue(meters in 105.0..118.0)

        assertEquals(MotionState.IDLE, GpsWorkoutTracker.inferMotionState(0.2f, 0))
        assertEquals(MotionState.WALKING, GpsWorkoutTracker.inferMotionState(4.5f, 120))
        assertEquals(MotionState.RUNNING, GpsWorkoutTracker.inferMotionState(9.2f, 800))
        assertEquals(MotionState.CYCLING, GpsWorkoutTracker.inferMotionState(18.0f, 0))

        val points = listOf(
            GpsPoint(31.2304, 121.4737, 2.5f, 6f, 1000L),
            GpsPoint(31.2314, 121.4747, 2.8f, 5f, 2000L)
        )
        val encoded = GpsWorkoutTracker.encodeRoutePoints(points)
        val decoded = GpsWorkoutTracker.decodeRoutePoints(encoded)
        assertEquals(2, decoded.size)
        assertEquals(31.2304, decoded[0].first, 0.0001)
        assertEquals(121.4747, decoded[1].second, 0.0001)
    }

    @Test
    fun `SleepAcousticAnalyzer classifies snore, sleep talk, noise, and computes stages cleanly`() {
        assertNull(SleepAcousticAnalyzer.classifyAcousticEvent(34, 0.05f))
        assertEquals("SNORE", SleepAcousticAnalyzer.classifyAcousticEvent(55, 0.04f))
        assertEquals("SLEEP_TALK", SleepAcousticAnalyzer.classifyAcousticEvent(58, 0.16f))
        assertEquals("NOISE", SleepAcousticAnalyzer.classifyAcousticEvent(65, 0.45f))

        val summary = SleepAcousticAnalyzer.computeSessionSummary(
            startedAtMs = 1_700_000_000_000L,
            endedAtMs = 1_700_027_000_000L,
            elapsedSeconds = 27_000L, // 7.5 hours
            quietSeconds = 24_000L,
            activeSoundSeconds = 3_000L,
            snoreCount = 2,
            sleepTalkCount = 1,
            events = emptyList()
        )
        assertEquals(450, summary.durationMinutes)
        assertEquals(450, summary.deepMinutes + summary.lightMinutes + summary.remMinutes + summary.awakeMinutes)
        assertTrue(summary.score in 70..98)
        assertEquals(2, summary.snoreCount)
        assertEquals(1, summary.sleepTalkCount)
    }

    @Test
    fun `CalorieLookupCatalog searches Chinese foods and exercises offline`() {
        val chicken = CalorieLookupCatalog.search("鸡胸肉")
        assertTrue(chicken.isNotEmpty())
        assertTrue(!chicken.first().isExercise)

        val exerciseOnly = CalorieLookupCatalog.search("", category = "常见运动")
        assertTrue(exerciseOnly.isNotEmpty())
        assertTrue(exerciseOnly.all { it.isExercise })
    }

    @Test
    fun `DebtLoanCalculator computes remaining principal, unpaid interest, and unified 3 percent penalty`() {
        val summary = DebtLoanCalculator.calculate(
            DebtCalculationInput(
                principalYuan = 24_000.0,
                totalPeriods = 24,
                paidPeriods = 6,
                annualRatePercent = 12.0,
                repaymentMethod = "等额本息"
            )
        )
        assertEquals(18, summary.remainingPeriods)
        assertTrue(summary.remainingPrincipalYuan in 18_000.0..19_000.0)
        assertTrue(summary.remainingUnpaidInterestYuan > 1_500.0)
        // Unified 3% early-payoff penalty of remaining principal
        assertEquals(summary.remainingPrincipalYuan * 0.03, summary.earlyPayoffPenaltyYuan, 0.5)
        assertEquals(
            summary.remainingPrincipalYuan + summary.earlyPayoffPenaltyYuan,
            summary.totalEarlyPayoffYuan,
            0.5
        )
    }

    @Test
    fun `DebtLoanCalculator parses Chinese bank installment bill text accurately`() {
        val bill = "招商银行信用卡账单分期 本金 18000元 共12期 已还3期 年化利率 9.6% 每月15日还款"
        val parsed = DebtLoanCalculator.parseBankStatementText(bill)
        assertEquals(18000.0, parsed.principalYuan, 0.1)
        assertEquals(12, parsed.totalPeriods)
        assertEquals(3, parsed.paidPeriods)
        assertEquals(9.6, parsed.annualRatePercent, 0.05)
    }

    @Test
    fun `RealHttpModelAdapter normalizes OpenAI-compatible URLs and detects image MIME types`() {
        assertEquals(
            "https://api.moark.com/v1/embeddings",
            com.example.ai.stub.RealHttpModelAdapter.normalizeOpenAiEndpoint(
                "https://api.moark.com/v1/chat/completions",
                "/embeddings"
            )
        )
        assertEquals(
            "http://3.148.175.27:3000/v1/chat/completions",
            com.example.ai.stub.RealHttpModelAdapter.normalizeOpenAiEndpoint(
                "http://3.148.175.27:3000/v1/",
                "/chat/completions"
            )
        )
        assertEquals(
            "https://api.moark.com/v1/embeddings",
            com.example.ai.stub.RealHttpModelAdapter.normalizeOpenAiEndpoint(
                "https://api.moark.com/v1/embeddings",
                "/embeddings"
            )
        )
        assertEquals("image/png", com.example.ai.stub.RealHttpModelAdapter.detectBase64ImageMime("iVBORw0KGgoAAAANSUhEUg"))
        assertEquals("image/webp", com.example.ai.stub.RealHttpModelAdapter.detectBase64ImageMime("UklGRh4AAABXRUJQ"))
        assertEquals("image/jpeg", com.example.ai.stub.RealHttpModelAdapter.detectBase64ImageMime("/9j/4AAQSkZJRgABAQ"))
    }

    @Test
    fun `LocalKeywordVectorStore cosineSimilarity ranks parallel vectors higher than orthogonal ones`() {
        val q = floatArrayOf(1f, 0f, 0f)
        val same = floatArrayOf(0.95f, 0.05f, 0f)
        val ortho = floatArrayOf(0f, 1f, 0f)
        val simSame = com.example.ai.stub.LocalKeywordVectorStore.cosineSimilarity(q, same)
        val simOrtho = com.example.ai.stub.LocalKeywordVectorStore.cosineSimilarity(q, ortho)
        assertTrue(simSame > 0.99f)
        assertEquals(0f, simOrtho, 0.0001f)
    }
}
