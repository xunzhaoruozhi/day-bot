package com.example.domain.finance

import com.example.data.AssetState
import com.example.data.LiabilityItem
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

data class DebtCalculationInput(
    val principalYuan: Double,
    val totalPeriods: Int,
    val paidPeriods: Int,
    val annualRatePercent: Double, // e.g., 7.2 means 7.2% APR
    val monthlyPaymentYuan: Double = 0.0,
    val penaltyRatePercent: Double = UNIFIED_PENALTY_RATE_PERCENT,
    val repaymentMethod: String = "等额本息"
) {
    companion object {
        const val UNIFIED_PENALTY_RATE_PERCENT = 3.0
    }
}

data class DebtAmortizationSummary(
    val remainingPeriods: Int,
    val effectiveAnnualRatePercent: Double,
    val monthlyPaymentYuan: Double,
    val remainingPrincipalYuan: Double,
    val remainingUnpaidInterestYuan: Double,
    val earlyPayoffPenaltyYuan: Double, // Always calculated at unified 3% of remaining principal
    val totalEarlyPayoffYuan: Double,
    val netSavingsIfPayoffEarlyYuan: Double,
    val recommendationTag: String,
    val recommendationReason: String
)

data class ParsedBankBill(
    val title: String,
    val principalYuan: Double,
    val totalPeriods: Int,
    val paidPeriods: Int,
    val annualRatePercent: Double,
    val monthlyPaymentYuan: Double,
    val nextDueDate: String,
    val repaymentMethod: String,
    val summaryNote: String
)

data class PortfolioAssetAdvice(
    val healthScore: Int,
    val healthLevel: String,
    val debtToAssetRatioPercent: Double,
    val savingsRatePercent: Double,
    val earlyPayoffOpportunityYuan: Double,
    val highlights: List<String>,
    val actionSuggestion: String
)

/**
 * Pure-Kotlin deterministic financial calculator for liabilities, bank statement parsing,
 * unified 3% early-payoff penalty evaluation, and cross-asset health diagnostics.
 */
object DebtLoanCalculator {

    const val UNIFIED_PENALTY_RATE = 0.03

    fun calculate(input: DebtCalculationInput): DebtAmortizationSummary {
        val principal = input.principalYuan.coerceAtLeast(0.0)
        val totalN = input.totalPeriods.coerceAtLeast(1)
        val paidK = input.paidPeriods.coerceIn(0, totalN)
        val remN = (totalN - paidK).coerceAtLeast(0)
        val penaltyFactor = (input.penaltyRatePercent.takeIf { it > 0.0 } ?: 3.0) / 100.0

        if (principal <= 0.0 || remN == 0) {
            return DebtAmortizationSummary(
                remainingPeriods = 0,
                effectiveAnnualRatePercent = input.annualRatePercent.coerceAtLeast(0.0),
                monthlyPaymentYuan = 0.0,
                remainingPrincipalYuan = 0.0,
                remainingUnpaidInterestYuan = 0.0,
                earlyPayoffPenaltyYuan = 0.0,
                totalEarlyPayoffYuan = 0.0,
                netSavingsIfPayoffEarlyYuan = 0.0,
                recommendationTag = "已结清",
                recommendationReason = "该笔负债剩余期数为 0，无需额外还款。"
            )
        }

        // Determine effective APR: use explicit APR if provided, else infer from monthly payment + principal + totalN
        val effectiveApr = when {
            input.annualRatePercent > 0.0 -> input.annualRatePercent
            input.monthlyPaymentYuan > 0.0 && input.monthlyPaymentYuan * totalN > principal * 1.001 -> {
                inferAnnualRatePercent(principal, totalN, input.monthlyPaymentYuan)
            }
            else -> 0.0
        }
        val monthlyRate = effectiveApr / 100.0 / 12.0

        val monthlyPayment: Double
        val remainingPrincipal: Double
        val remainingInterest: Double

        when (input.repaymentMethod) {
            "等额本金" -> {
                val monthlyPrincipal = principal / totalN
                remainingPrincipal = (principal - monthlyPrincipal * paidK).coerceAtLeast(0.0)
                // Sum of remaining monthly interests for k = paidK .. totalN - 1
                var interestSum = 0.0
                for (m in paidK until totalN) {
                    val balanceAtStartOfMonth = principal - monthlyPrincipal * m
                    interestSum += balanceAtStartOfMonth * monthlyRate
                }
                remainingInterest = interestSum.coerceAtLeast(0.0)
                monthlyPayment = if (input.monthlyPaymentYuan > 0.0) {
                    input.monthlyPaymentYuan
                } else {
                    monthlyPrincipal + remainingPrincipal * monthlyRate
                }
            }

            "先息后本" -> {
                remainingPrincipal = principal
                remainingInterest = (principal * monthlyRate * remN).coerceAtLeast(0.0)
                monthlyPayment = if (input.monthlyPaymentYuan > 0.0) {
                    input.monthlyPaymentYuan
                } else {
                    principal * monthlyRate
                }
            }

            else -> { // 等额本息 (default standard bank installment)
                if (monthlyRate <= 1e-7) {
                    monthlyPayment = if (input.monthlyPaymentYuan > 0.0) input.monthlyPaymentYuan else principal / totalN
                    remainingPrincipal = (principal * remN.toDouble() / totalN.toDouble()).coerceAtLeast(0.0)
                    val totalRemainingPay = monthlyPayment * remN
                    remainingInterest = (totalRemainingPay - remainingPrincipal).coerceAtLeast(0.0)
                } else {
                    val factorAll = (1.0 + monthlyRate).pow(totalN)
                    val factorPaid = (1.0 + monthlyRate).pow(paidK)
                    val computedPmt = principal * (monthlyRate * factorAll) / (factorAll - 1.0)
                    monthlyPayment = if (input.monthlyPaymentYuan > 0.0) input.monthlyPaymentYuan else computedPmt
                    remainingPrincipal = (principal * (factorAll - factorPaid) / (factorAll - 1.0)).coerceAtLeast(0.0)
                    remainingInterest = (monthlyPayment * remN - remainingPrincipal).coerceAtLeast(0.0)
                }
            }
        }

        // Unified 3% early-payoff penalty strictly applied to remaining principal
        val penalty = round2(remainingPrincipal * penaltyFactor)
        val totalPayoff = round2(remainingPrincipal + penalty)
        val netSavings = round2(remainingInterest - penalty)

        val (tag, reason) = when {
            effectiveApr <= 0.05 && remainingInterest < 1.0 -> {
                "免息保留现金流" to "该笔负债为免息分期，提前结清反需承担 3% 违约金 ¥${formatYuan(penalty)}，建议按期还款保留流动资金。"
            }
            netSavings > 100.0 -> {
                "建议提前结清" to "剩余未还利息 ¥${formatYuan(remainingInterest)} 高于 3% 违约金 ¥${formatYuan(penalty)}，若现金充裕提前结清可净省 ¥${formatYuan(netSavings)}。"
            }
            netSavings > 0.0 -> {
                "可择机提前结清" to "提前结清仅可小幅净省 ¥${formatYuan(netSavings)}（已扣除 3% 违约金 ¥${formatYuan(penalty)}），可优先清偿更高利率负债。"
            }
            else -> {
                "建议按期还款" to "3% 提前结清违约金（¥${formatYuan(penalty)}）高于剩余利息（¥${formatYuan(remainingInterest)}），继续按期还款更划算。"
            }
        }

        return DebtAmortizationSummary(
            remainingPeriods = remN,
            effectiveAnnualRatePercent = round2(effectiveApr),
            monthlyPaymentYuan = round2(monthlyPayment),
            remainingPrincipalYuan = round2(remainingPrincipal),
            remainingUnpaidInterestYuan = round2(remainingInterest),
            earlyPayoffPenaltyYuan = penalty,
            totalEarlyPayoffYuan = totalPayoff,
            netSavingsIfPayoffEarlyYuan = netSavings,
            recommendationTag = tag,
            recommendationReason = reason
        )
    }

    fun calculateForLiability(item: LiabilityItem): DebtAmortizationSummary {
        return calculate(
            DebtCalculationInput(
                principalYuan = item.principalAmount.takeIf { it > 0.0 } ?: item.totalAmount,
                totalPeriods = item.totalPeriods.coerceAtLeast(1),
                paidPeriods = item.paidPeriods.coerceIn(0, item.totalPeriods.coerceAtLeast(1)),
                annualRatePercent = item.annualRatePercent,
                monthlyPaymentYuan = item.monthlyPayment,
                penaltyRatePercent = item.penaltyRatePercent.takeIf { it > 0.0 } ?: 3.0,
                repaymentMethod = item.repaymentMethod
            )
        )
    }

    /**
     * Infers effective annual percentage rate (APR %) using binary search on equal-installment annuity formula.
     */
    fun inferAnnualRatePercent(principal: Double, totalPeriods: Int, monthlyPayment: Double): Double {
        if (principal <= 0.0 || totalPeriods <= 0 || monthlyPayment * totalPeriods <= principal) return 0.0
        var low = 0.00001
        var high = 0.10 // up to 120% APR monthly
        repeat(45) {
            val mid = (low + high) / 2.0
            val factor = (1.0 + mid).pow(totalPeriods)
            val estPmt = principal * (mid * factor) / (factor - 1.0)
            if (estPmt < monthlyPayment) low = mid else high = mid
        }
        val monthlyRate = (low + high) / 2.0
        return round2(monthlyRate * 12.0 * 100.0)
    }

    /**
     * Parses pasted bank statement text (SMS / bank bill copy) into structured debt parameters.
     */
    fun parseBankStatementText(rawText: String): ParsedBankBill {
        val cleaned = rawText.trim()
        val title = when {
            cleaned.contains("招行") || cleaned.contains("招商") -> "招商银行分期账单"
            cleaned.contains("工行") || cleaned.contains("工商") -> "工商银行分期账单"
            cleaned.contains("建行") || cleaned.contains("建设") -> "建设银行分期账单"
            cleaned.contains("中行") || cleaned.contains("中国银行") -> "中国银行分期账单"
            cleaned.contains("花呗") || cleaned.contains("借呗") -> "支付宝分期/借呗账单"
            cleaned.contains("微粒贷") -> "微粒贷分期账单"
            cleaned.contains("房贷") -> "个人住房按揭贷款"
            cleaned.contains("车贷") -> "汽车金融分期贷款"
            else -> "银行分期账单"
        }

        val principalRegex = Regex("""(?:本金|借款|总额|贷款|金额|分期金额)[^\d]{0,6}(\d+(?:,\d{3})*(?:\.\d+)?)(\s*万)?""")
        val principalMatch = principalRegex.find(cleaned)
        val principal = principalMatch?.let { m ->
            val rawNum = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: 0.0
            if (m.groupValues[2].isNotBlank()) rawNum * 10_000.0 else rawNum
        } ?: Regex("""(\d{4,7}(?:\.\d+)?)\s*元""").find(cleaned)?.groupValues?.get(1)?.toDoubleOrNull() ?: 20_000.0

        val totalPeriods = Regex("""(?:分|共|总计?)\s*(\d{1,3})\s*期""").find(cleaned)?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("""(\d{1,3})\s*/\s*(\d{1,3})\s*期?""").find(cleaned)?.groupValues?.get(2)?.toIntOrNull()
            ?: 12

        val paidPeriods = Regex("""已还\s*(\d{1,3})\s*期""").find(cleaned)?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("""(\d{1,3})\s*/\s*(\d{1,3})\s*期?""").find(cleaned)?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("""剩余\s*(\d{1,3})\s*期""").find(cleaned)?.groupValues?.get(1)?.toIntOrNull()?.let { rem ->
                (totalPeriods - rem).coerceAtLeast(0)
            }
            ?: 0

        val monthlyPay = Regex("""(?:月供|每期应还|每期|月还|本期应还)[^\d]{0,6}(\d+(?:,\d{3})*(?:\.\d+)?)""")
            .find(cleaned)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull() ?: 0.0

        val aprExplicit = Regex("""(?:年化|年利率|利率|APR)[^\d]{0,6}(\d+(?:\.\d+)?)\s*%""")
            .find(cleaned)?.groupValues?.get(1)?.toDoubleOrNull()
            ?: Regex("""月利率[^\d]{0,4}(\d+(?:\.\d+)?)\s*%""").find(cleaned)?.groupValues?.get(1)?.toDoubleOrNull()?.let { it * 12.0 }
            ?: 0.0

        val method = when {
            cleaned.contains("等额本金") -> "等额本金"
            cleaned.contains("先息后本") -> "先息后本"
            else -> "等额本息"
        }

        val dueDate = Regex("""(\d{1,2})\s*月\s*(\d{1,2})\s*日""").find(cleaned)?.let {
            "${it.groupValues[1].padStart(2, '0')}月${it.groupValues[2].padStart(2, '0')}日"
        } ?: Regex("""每月\s*(\d{1,2})\s*[日号]""").find(cleaned)?.let {
            "每月${it.groupValues[1]}日"
        } ?: "每月15日"

        val preview = calculate(
            DebtCalculationInput(
                principalYuan = principal,
                totalPeriods = totalPeriods,
                paidPeriods = paidPeriods,
                annualRatePercent = aprExplicit,
                monthlyPaymentYuan = monthlyPay,
                penaltyRatePercent = 3.0,
                repaymentMethod = method
            )
        )

        return ParsedBankBill(
            title = title,
            principalYuan = round2(principal),
            totalPeriods = totalPeriods,
            paidPeriods = paidPeriods.coerceIn(0, totalPeriods),
            annualRatePercent = preview.effectiveAnnualRatePercent,
            monthlyPaymentYuan = preview.monthlyPaymentYuan,
            nextDueDate = dueDate,
            repaymentMethod = method,
            summaryNote = "已解析：本金 ¥${formatYuan(principal)} · ${paidPeriods}/${totalPeriods} 期 · 年化 ${preview.effectiveAnnualRatePercent}% · 3% 违约金 ¥${formatYuan(preview.earlyPayoffPenaltyYuan)}"
        )
    }

    fun buildPortfolioAssetAdvice(assets: AssetState): PortfolioAssetAdvice {
        val totalGrossAssets = (assets.totalAssets + assets.totalStorageValue).coerceAtLeast(1.0)
        val debtRatio = (assets.totalLiabilities / totalGrossAssets) * 100.0
        val savingsRate = if (assets.monthlyIncome > 0.0) {
            ((assets.monthlyIncome - assets.monthlyExpense) / assets.monthlyIncome * 100.0).coerceIn(-100.0, 100.0)
        } else 0.0

        val summaries = assets.liabilities.map { it to calculateForLiability(it) }
        val worthEarlyPayoff = summaries.filter { it.second.netSavingsIfPayoffEarlyYuan > 100.0 }
        val totalSavingsOpportunity = worthEarlyPayoff.sumOf { it.second.netSavingsIfPayoffEarlyYuan }
        val totalMonthlyDebtService = assets.liabilities.sumOf { it.monthlyPayment }

        var score = 88
        if (debtRatio > 40.0) score -= 18 else if (debtRatio > 20.0) score -= 8
        if (savingsRate >= 40.0) score += 6 else if (savingsRate < 15.0) score -= 10
        if (assets.monthlyExpense > assets.monthlyBudget) score -= 8
        score = score.coerceIn(45, 98)

        val level = when {
            score >= 88 -> "财务极稳健"
            score >= 76 -> "健康可控"
            score >= 64 -> "需关注负债"
            else -> "现金流承压"
        }

        val highlights = mutableListOf<String>()
        highlights += "综合资产负债率 ${String.format(Locale.US, "%.1f", debtRatio)}%（含流动资金与储物箱实物估值 ¥${formatYuan(assets.totalStorageValue)}）。"
        if (worthEarlyPayoff.isNotEmpty()) {
            val topDebt = worthEarlyPayoff.maxByOrNull { it.second.netSavingsIfPayoffEarlyYuan }!!
            highlights += "「${topDebt.first.title}」年化 ${topDebt.second.effectiveAnnualRatePercent}%，按 3% 违约金测算提前结清可净省利息 ¥${formatYuan(topDebt.second.netSavingsIfPayoffEarlyYuan)}。"
        } else if (assets.liabilities.isNotEmpty()) {
            highlights += "当前各笔分期剩余利息均低于 3% 提前结清违约金，按期还款保留流动资金更优。"
        }
        highlights += "月均储蓄率 ${String.format(Locale.US, "%.0f", savingsRate)}%，月供支出约 ¥${formatYuan(totalMonthlyDebtService)}。"

        val actionSuggestion = when {
            worthEarlyPayoff.isNotEmpty() && assets.totalAssets > worthEarlyPayoff.first().second.totalEarlyPayoffYuan * 2 -> {
                "流动资金充裕，优先考虑提前结清高息项「${worthEarlyPayoff.first().first.title}」，净省 ¥${formatYuan(worthEarlyPayoff.first().second.netSavingsIfPayoffEarlyYuan)}。"
            }
            assets.monthlyExpense > assets.monthlyBudget * 0.85 -> {
                "本月预算使用率已超 85%，建议收紧餐饮与弹性开销，确保月末储蓄率高于 35%。"
            }
            else -> {
                "资产结构均衡，建议维持 6 个月生活应急备用金，将多余结余定期转入稳健储蓄账户。"
            }
        }

        return PortfolioAssetAdvice(
            healthScore = score,
            healthLevel = level,
            debtToAssetRatioPercent = round2(debtRatio),
            savingsRatePercent = round2(savingsRate),
            earlyPayoffOpportunityYuan = round2(totalSavingsOpportunity),
            highlights = highlights,
            actionSuggestion = actionSuggestion
        )
    }

    private fun round2(v: Double): Double = (v * 100.0).roundToLong() / 100.0

    private fun formatYuan(v: Double): String = String.format(Locale.US, "%,.0f", abs(v))
}
