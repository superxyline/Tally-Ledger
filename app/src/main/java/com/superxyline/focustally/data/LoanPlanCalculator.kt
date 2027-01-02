package com.superxyline.focustally.data

import java.lang.Math.pow
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * 纯 Kotlin 还贷计算引擎（无 Android 依赖，可单测）。
 * 所有金额按分取整（roundToLong / 100.0），避免浮点尾差进入流水。
 */
object LoanPlanCalculator {

    /** 月利率（小数）。 */
    fun monthlyRate(annualRatePct: Double): Double = annualRatePct / 100.0 / 12.0

    /** 等额本息月供；年利率为 0 时退化为按期均摊。 */
    fun equalPaymentMonthly(principal: Double, annualRatePct: Double, periods: Int): Double {
        require(principal > 0) { "贷款本金必须大于 0" }
        require(periods > 0) { "期数必须大于 0" }
        val r = monthlyRate(annualRatePct)
        val m = if (r == 0.0) {
            principal / periods
        } else {
            val pw = pow(1 + r, periods.toDouble())
            principal * r * pw / (pw - 1)
        }
        return (m * 100).roundToLong() / 100.0
    }

    /** 当前剩余本金：本金按已还期数递减后的理论值。 */
    fun remainingPrincipal(plan: LoanPlan): Double {
        val paid = plan.paidPeriods.coerceIn(0, plan.totalPeriods)
        return when (plan.mode) {
            RepaymentMode.EQUAL_PAYMENT -> {
                val r = monthlyRate(plan.annualRatePct)
                val pw = if (r == 0.0) 0.0 else pow(1 + r, plan.totalPeriods.toDouble())
                val remain = if (r == 0.0) {
                    plan.principal * (1 - paid.toDouble() / plan.totalPeriods)
                } else {
                    plan.principal * (pw - pow(1 + r, paid.toDouble())) / (pw - 1)
                }
                (remain * 100).roundToLong() / 100.0
            }
            RepaymentMode.EQUAL_PRINCIPAL, RepaymentMode.FIXED -> {
                val perPrincipal = if (plan.mode == RepaymentMode.EQUAL_PRINCIPAL) {
                    plan.principal / plan.totalPeriods
                } else {
                    // FIXED 模式没有理论本金表，用「理论总利息拆分」不可靠；以已还期数均摊近似，
                    // 展示层以账户真实余额为准，此值仅用于下一期利息估算。
                    val monthly = effectiveMonthlyPayment(plan)
                    val total = monthly * plan.totalPeriods
                    val principalShare = if (total > 0) plan.principal / total else 1.0
                    (monthly * principalShare)
                }
                ((plan.principal - perPrincipal * paid) * 100).roundToLong() / 100.0
            }
        }
    }

    /** 实际月供：FIXED 用手填值，其余自动计算。 */
    fun effectiveMonthlyPayment(plan: LoanPlan): Double = when (plan.mode) {
        RepaymentMode.FIXED -> plan.monthlyPayment
        else -> equalPaymentMonthly(plan.principal, plan.annualRatePct, plan.totalPeriods)
    }

    /**
     * 计算第 [period] 期（1-based）的还贷拆分。
     * @return (本金, 利息)；已结清或参数非法返回 null。
     */
    fun splitForPeriod(plan: LoanPlan, period: Int): Pair<Double, Double>? {
        if (period < 1 || period > plan.totalPeriods) return null
        if (plan.paidPeriods >= period) return null
        val r = monthlyRate(plan.annualRatePct)
        val remainBefore = if (period == 1) plan.principal else {
            val before = plan.copy(paidPeriods = period - 1)
            remainingPrincipal(before)
        }
        return when (plan.mode) {
            RepaymentMode.EQUAL_PRINCIPAL -> {
                val principal = ((plan.principal / plan.totalPeriods) * 100).roundToLong() / 100.0
                val interest = (remainBefore * r * 100).roundToLong() / 100.0
                principal to interest
            }
            else -> {
                val monthly = effectiveMonthlyPayment(plan)
                val interest = (remainBefore * r * 100).roundToLong() / 100.0
                var principal = monthly - interest
                if (period == plan.totalPeriods) {
                    // 末期：清掉全部剩余本金，吸收累计尾差。
                    principal = remainBefore
                }
                if (principal < 0) principal = 0.0
                (principal * 100).roundToLong() / 100.0 to interest
            }
        }
    }

    /** 第 [period] 期应还款日（epoch millis，按 [LoanPlan.repaymentDay] 逐月推进）。 */
    fun paymentDueDate(plan: LoanPlan, period: Int): Long {
        val base = java.time.Instant.ofEpochMilli(plan.firstPaymentDate)
            .atZone(java.time.ZoneId.systemDefault())
        val month = base.plusMonths((period - 1).toLong())
        val day = min(plan.repaymentDay, month.toLocalDate().lengthOfMonth())
        return month.toLocalDate().withDayOfMonth(day)
            .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    /** 剩余总利息（理论值）：从 paidPeriods+1 期到末期利息之和。 */
    fun remainingTotalInterest(plan: LoanPlan): Double {
        var sum = 0.0
        for (p in (plan.paidPeriods + 1)..plan.totalPeriods) {
            splitForPeriod(plan, p)?.let { sum += it.second }
        }
        return (sum * 100).roundToLong() / 100.0
    }

    /**
     * 提前还本后按「月供不变、缩短期数」反解新期数：
     * 由 M = P'·r·(1+r)^n / ((1+r)^n − 1) 解出 n = ln(M / (M − P'·r)) / ln(1+r)，向上取整。
     * r = 0 或 M ≤ P'·r/n 时无法缩期，返回 null（此时只能减月供）。
     */
    fun solvePeriodsForMonthly(remainingPrincipal: Double, annualRatePct: Double, monthlyPayment: Double): Int? {
        if (remainingPrincipal <= 0 || monthlyPayment <= 0) return null
        val r = monthlyRate(annualRatePct)
        if (r == 0.0) return kotlin.math.ceil(remainingPrincipal / monthlyPayment).toInt().takeIf { it > 0 }
        val k = monthlyPayment / (monthlyPayment - remainingPrincipal * r)
        if (k <= 1.0) return null
        val n = kotlin.math.ln(k) / kotlin.math.ln(1 + r)
        if (n.isNaN() || n.isInfinite() || n <= 0) return null
        return kotlin.math.ceil(n - 1e-9).toInt().takeIf { it > 0 }
    }

    /** 提前还本后按「期数不变、重算月供」的新月供（等额本息口径）。 */
    fun monthlyAfterPrepay(remainingPrincipal: Double, annualRatePct: Double, remainingPeriods: Int): Double =
        equalPaymentMonthly(remainingPrincipal, annualRatePct, remainingPeriods)
}
