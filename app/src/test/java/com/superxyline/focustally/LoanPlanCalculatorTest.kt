package com.superxyline.focustally

import com.superxyline.focustally.data.LoanPlan
import com.superxyline.focustally.data.LoanPlanCalculator
import com.superxyline.focustally.data.RepaymentMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class LoanPlanCalculatorTest {

    private fun plan(
        principal: Double = 300_000.0,
        rate: Double = 4.9,
        periods: Int = 120,
        paid: Int = 0,
        mode: RepaymentMode = RepaymentMode.EQUAL_PAYMENT,
        monthly: Double = 0.0,
        firstPaymentDate: Long = LocalDate.of(2027, 1, 20).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        repaymentDay: Int = 20,
    ) = LoanPlan(
        accountId = 1,
        principal = principal,
        annualRatePct = rate,
        totalPeriods = periods,
        paidPeriods = paid,
        firstPaymentDate = firstPaymentDate,
        repaymentDay = repaymentDay,
        monthlyPayment = monthly,
        mode = mode,
    )

    @Test
    fun `等额本息月供与经典公式一致`() {
        // 30 万 / 4.9% / 120 期：M = P·r·(1+r)^n / ((1+r)^n − 1)，r = 4.9%/12
        val m = LoanPlanCalculator.equalPaymentMonthly(300_000.0, 4.9, 120)
        assertEquals(3167.32, m, 0.01)
    }

    @Test
    fun `零利率退化为按期均摊`() {
        val m = LoanPlanCalculator.equalPaymentMonthly(120_000.0, 0.0, 12)
        assertEquals(10_000.0, m, 0.001)
        assertEquals(10_000.0, LoanPlanCalculator.effectiveMonthlyPayment(plan(principal = 120_000.0, rate = 0.0, periods = 12)), 0.001)
    }

    @Test
    fun `等额本息末期本金清零剩余本金`() {
        val p = plan(principal = 100_000.0, rate = 4.9, periods = 12)
        val last = LoanPlanCalculator.splitForPeriod(p, 12)
        assertNotNull(last)
        val (principal, _) = last!!
        // 末期本金 ≈ 剩余本金（第 11 期后的理论剩余）
        val remainAfter11 = LoanPlanCalculator.remainingPrincipal(p.copy(paidPeriods = 11))
        assertEquals(remainAfter11, principal, 0.02)
    }

    @Test
    fun `等额本金每期本金固定`() {
        val p = plan(principal = 120_000.0, rate = 3.6, periods = 24, mode = RepaymentMode.EQUAL_PRINCIPAL)
        val (principal1, interest1) = LoanPlanCalculator.splitForPeriod(p, 1)!!
        val (principal2, interest2) = LoanPlanCalculator.splitForPeriod(p, 2)!!
        assertEquals(principal1, principal2, 0.001)
        assertEquals(5_000.0, principal1, 0.001)
        assertTrue(interest1 > interest2) // 利息逐期递减
    }

    @Test
    fun `固定月供模式按剩余本金拆分`() {
        val p = plan(principal = 50_000.0, rate = 12.0, periods = 12, mode = RepaymentMode.FIXED, monthly = 4_500.0)
        val (principal1, interest1) = LoanPlanCalculator.splitForPeriod(p, 1)!!
        // 第 1 期利息 = 50000 * 12% / 12 = 500；本金 = 4500 - 500 = 4000
        assertEquals(500.0, interest1, 0.001)
        assertEquals(4_000.0, principal1, 0.001)
    }

    @Test
    fun `已还期数不再产生拆分`() {
        val p = plan(periods = 12, paid = 6)
        assertNull(LoanPlanCalculator.splitForPeriod(p, 3))
        assertNotNull(LoanPlanCalculator.splitForPeriod(p, 7))
        assertNull(LoanPlanCalculator.splitForPeriod(p, 13))
    }

    @Test
    fun `还款日逐月推进且月末自动收敛`() {
        val p = plan(firstPaymentDate = LocalDate.of(2027, 1, 31).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(), repaymentDay = 31)
        // 2 月没有 31 日，收敛到月末
        val feb = LoanPlanCalculator.paymentDueDate(p, 2)
        assertEquals(LocalDate.of(2027, 2, 28), java.time.Instant.ofEpochMilli(feb).atZone(ZoneId.systemDefault()).toLocalDate())
    }

    @Test
    fun `剩余总利息等于各期利息之和`() {
        val p = plan(principal = 100_000.0, rate = 4.9, periods = 12)
        val sum = (1..12).sumOf { LoanPlanCalculator.splitForPeriod(p, it)!!.second }
        assertEquals(sum, LoanPlanCalculator.remainingTotalInterest(p), 0.05)
    }

    @Test
    fun `缩期反解与月供公式互逆`() {
        // 用公式算出月供，再用月供反解期数；月供按分位舍入最多引入 +1 期尾差
        val principal = 300_000.0
        val periods = 120
        val rate = 4.9
        val monthly = LoanPlanCalculator.equalPaymentMonthly(principal, rate, periods)
        val solved = LoanPlanCalculator.solvePeriodsForMonthly(principal, rate, monthly)
        assertTrue("solved=$solved", solved != null && solved in periods..periods + 1)
    }

    @Test
    fun `提前还本减月供重算正确`() {
        // 剩余本金 20 万、4.9%、240 期：M = 20w·r·(1+r)^240/((1+r)^240−1)
        val m = LoanPlanCalculator.monthlyAfterPrepay(200_000.0, 4.9, 240)
        assertEquals(1308.89, m, 0.01)
    }

    @Test
    fun `缩期反解在月供不足时返回null`() {
        // 月供低于每期利息（20万×4.9%/12 ≈ 816.67 的近 2 倍以下不足以在本金内收敛到合理期数；
        // 极端取月供 300 < 利息，无法缩期）
        assertNull(LoanPlanCalculator.solvePeriodsForMonthly(200_000.0, 4.9, 300.0))
    }
}
