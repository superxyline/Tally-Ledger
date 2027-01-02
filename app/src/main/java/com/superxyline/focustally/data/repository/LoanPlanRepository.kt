package com.superxyline.focustally.data.repository

import androidx.room.withTransaction
import com.superxyline.focustally.data.AppDatabase
import com.superxyline.focustally.data.BankAccountType
import com.superxyline.focustally.data.LoanPlan
import com.superxyline.focustally.data.LoanPlanCalculator
import com.superxyline.focustally.data.Transaction
import com.superxyline.focustally.data.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlin.math.roundToLong

/** 贷款还款计划读写 + 一键记还贷（利息支出 + 本金转账，原子事务）。 */
class LoanPlanRepository(private val db: AppDatabase) {
    private val loanPlanDao get() = db.loanPlanDao()

    fun observeAll(): Flow<List<LoanPlan>> = loanPlanDao.observeAll()

    suspend fun find(id: Long): LoanPlan? = loanPlanDao.find(id)

    suspend fun save(plan: LoanPlan) {
        require(plan.principal > 0) { "贷款本金必须大于 0" }
        require(plan.totalPeriods > 0) { "期数必须大于 0" }
        require(plan.annualRatePct >= 0) { "年利率不能为负" }
        if (plan.mode == com.superxyline.focustally.data.RepaymentMode.FIXED) {
            require(plan.monthlyPayment > 0) { "固定月供必须大于 0" }
        }
        val account = db.bankAccountDao().find(plan.accountId)
        require(account != null && account.type == BankAccountType.LOAN) { "请关联贷款账户" }
        val existing = plan.id.takeIf { it != 0L }?.let { loanPlanDao.find(it) }
        require(existing == null || existing.accountId == plan.accountId) { "贷款计划不能更换关联账户" }
        if (existing == null) loanPlanDao.insert(plan) else loanPlanDao.update(plan)
    }

    suspend fun delete(id: Long) = loanPlanDao.delete(id)

    suspend fun deleteForAccount(accountId: Long) = loanPlanDao.deleteForAccount(accountId)

    /**
     * 记一笔还贷（第 [period] 期，1-based）：
     * - 利息 > 0 时插入 EXPENSE（分类「贷款利息」，关联资金账户）；
     * - 本金 > 0 时插入 TRANSFER（资金账户 → 贷款账户，欠款减少）；
     * - 更新计划进度（paidPeriods、finished）。
     * 全部在同一事务内完成，任一失败整体回滚。
     *
     * @param cashAccountId 出账的资金账户（储蓄卡/微信/支付宝等）
     * @param date 实际还款日
     */
    suspend fun recordRepayment(planId: Long, cashAccountId: Long, period: Int, date: Long) {
        val plan = loanPlanDao.find(planId) ?: throw IllegalArgumentException("贷款计划不存在")
        val cash = db.bankAccountDao().find(cashAccountId)
            ?: throw IllegalArgumentException("请选择出账账户")
        val loanAccount = db.bankAccountDao().find(plan.accountId)
            ?: throw IllegalArgumentException("关联的贷款账户已不存在")
        require(cash.currency == loanAccount.currency) { "出账账户与贷款账户币种不一致" }
        require(period == plan.paidPeriods + 1) { "请按顺序逐期记录（当前待还第 ${plan.paidPeriods + 1} 期）" }
        val (principal, interest) = LoanPlanCalculator.splitForPeriod(plan, period)
            ?: throw IllegalArgumentException("第 $period 期无效或已结清")

        db.withTransaction {
            val accountName = loanAccount.name
            if (interest > 0) {
                db.transactionDao().insertTransaction(
                    Transaction(
                        amount = interest,
                        category = "贷款利息",
                        note = "$accountName 第 $period 期利息",
                        date = date,
                        type = TransactionType.EXPENSE,
                        currency = loanAccount.currency,
                        uuid = java.util.UUID.randomUUID().toString(),
                        bankAccountId = cash.id,
                    )
                )
            }
            if (principal > 0) {
                db.transactionDao().insertTransaction(
                    Transaction(
                        amount = principal,
                        category = "账户转账",
                        note = "$accountName 第 $period 期还贷本金",
                        date = date,
                        type = TransactionType.TRANSFER,
                        currency = loanAccount.currency,
                        uuid = java.util.UUID.randomUUID().toString(),
                        bankAccountId = cash.id,
                        transferToAccountId = loanAccount.id,
                    )
                )
            }
            val finished = period >= plan.totalPeriods
            loanPlanDao.updateProgress(plan.id, period, finished)
        }
    }

    /**
     * 提前还本：生成一笔 TRANSFER（资金账户 → 贷款账户，备注「提前还本」），
     * 并把提前还本金额从计划本金基数中扣减。
     * @param shortenPeriods true = 月供不变缩短期数；false = 期数不变重算月供。
     */
    suspend fun prepay(planId: Long, cashAccountId: Long, amount: Double, shortenPeriods: Boolean, date: Long) {
        require(amount > 0 && amount.isFinite()) { "提前还本金额无效" }
        val plan = loanPlanDao.find(planId) ?: throw IllegalArgumentException("贷款计划不存在")
        if (plan.finished) throw IllegalArgumentException("计划已结清")
        val cash = db.bankAccountDao().find(cashAccountId)
            ?: throw IllegalArgumentException("请选择出账账户")
        val loanAccount = db.bankAccountDao().find(plan.accountId)
            ?: throw IllegalArgumentException("关联的贷款账户已不存在")
        require(cash.currency == loanAccount.currency) { "出账账户与贷款账户币种不一致" }

        val currentRemain = LoanPlanCalculator.remainingPrincipal(plan)
        if (amount >= currentRemain) {
            // 一次性结清：还本 + 清零进度
            db.withTransaction {
                db.transactionDao().insertTransaction(
                    Transaction(
                        amount = currentRemain,
                        category = "账户转账",
                        note = "${loanAccount.name} 提前结清贷款",
                        date = date,
                        type = TransactionType.TRANSFER,
                        currency = loanAccount.currency,
                        uuid = java.util.UUID.randomUUID().toString(),
                        bankAccountId = cash.id,
                        transferToAccountId = loanAccount.id,
                    )
                )
                loanPlanDao.updateProgress(plan.id, plan.totalPeriods, finished = true)
            }
            return
        }

        val newRemain = ((currentRemain - amount) * 100).roundToLong() / 100.0
        val newPlan = when (plan.mode) {
            com.superxyline.focustally.data.RepaymentMode.EQUAL_PAYMENT -> if (shortenPeriods) {
                val remainPeriods = LoanPlanCalculator.solvePeriodsForMonthly(
                    newRemain, plan.annualRatePct, LoanPlanCalculator.effectiveMonthlyPayment(plan))
                    ?: throw IllegalArgumentException("月供不足以缩期，请选择「减少月供」")
                plan.copy(principal = newRemain, totalPeriods = plan.paidPeriods + remainPeriods)
            } else {
                val remainPeriods = plan.totalPeriods - plan.paidPeriods
                plan.copy(
                    principal = newRemain,
                    totalPeriods = plan.totalPeriods,
                    monthlyPayment = LoanPlanCalculator.monthlyAfterPrepay(newRemain, plan.annualRatePct, remainPeriods),
                )
            }
            else -> plan.copy(principal = newRemain)
        }
        db.withTransaction {
            db.transactionDao().insertTransaction(
                Transaction(
                    amount = amount,
                    category = "账户转账",
                    note = "${loanAccount.name} 提前还本",
                    date = date,
                    type = TransactionType.TRANSFER,
                    currency = loanAccount.currency,
                    uuid = java.util.UUID.randomUUID().toString(),
                    bankAccountId = cash.id,
                    transferToAccountId = loanAccount.id,
                )
            )
            loanPlanDao.update(newPlan)
        }
    }
}
