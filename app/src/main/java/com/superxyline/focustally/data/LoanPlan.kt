package com.superxyline.focustally.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 还款方式：
 * - EQUAL_PAYMENT 等额本息：每月固定月供，利息占比逐期递减。
 * - EQUAL_PRINCIPAL 等额本金：每月固定本金，月供逐期递减。
 * - FIXED 固定月供：用户手填月供，按剩余本金先扣利息、余下还本金（信用卡分期等）。
 */
enum class RepaymentMode { EQUAL_PAYMENT, EQUAL_PRINCIPAL, FIXED }

/**
 * 分期还贷计划（钱迹式：贷款负债账户 + 还款计划）。
 * [accountId] 必须指向 type = LOAN 的银行账户；账户负余额 ≈ 剩余欠款。
 * 每期还贷不单独建表：生成 EXPENSE（利息）+ TRANSFER 资金账户→贷款账户（本金）两笔流水，
 * 进度由 [paidPeriods] 与账户余额共同表达，备份恢复天然兼容。
 */
@Entity(
    tableName = "loan_plans",
    indices = [Index(value = ["accountId"]), Index(value = ["accountId", "finished"])],
)
data class LoanPlan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    /** 贷款机构 / 事项，仅展示用（账户名才是主标识）。 */
    val lender: String = "",
    /** 贷款本金总额（> 0）。 */
    val principal: Double,
    /** 年利率（百分点，如 4.9 表示 4.9%）。 */
    val annualRatePct: Double,
    /** 总期数（月）。 */
    val totalPeriods: Int,
    /** 已还期数。 */
    val paidPeriods: Int = 0,
    /** 首期还款日（epoch millis）。 */
    val firstPaymentDate: Long,
    /** 每月还款日（1–28）。 */
    val repaymentDay: Int,
    /** 固定月供；仅 FIXED 模式必填，其余模式 0 表示自动计算。 */
    val monthlyPayment: Double = 0.0,
    val mode: RepaymentMode = RepaymentMode.EQUAL_PAYMENT,
    val note: String = "",
    @ColumnInfo(defaultValue = "0") val finished: Boolean = false,
)
