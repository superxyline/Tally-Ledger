package com.superxyline.focustally.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 账户类型：
 * - DEBIT/CREDIT：普通资金账户。
 * - LOAN（贷款负债）：房贷/车贷等分期贷款，配套 [LoanPlan] 还款计划。
 *   负余额表示尚未偿还的欠款。借出/借入不走账户，直接在记一笔里选择类型记录。
 */
enum class BankAccountType { DEBIT, CREDIT, LOAN }

/** 负债类账户：余额 ≤ 0，展示为「欠款」。 */
val BankAccountType.isDebt: Boolean get() = this == BankAccountType.LOAN

@Entity(tableName = "bank_accounts", indices = [androidx.room.Index(value = ["exportKey"], unique = true)])
data class BankAccount(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val bankName: String,
    val lastFour: String = "",
    val currency: String = "CNY",
    val openingBalance: Double,
    @ColumnInfo(defaultValue = "''") val exportKey: String = java.util.UUID.randomUUID().toString(),
    @ColumnInfo(defaultValue = "'DEBIT'") val type: BankAccountType = BankAccountType.DEBIT,
    /** 信用卡年费金额（v26）；0 = 未设置。 */
    @ColumnInfo(defaultValue = "0.0") val annualFeeAmount: Double = 0.0,
    /** 年费收取月份（1–12，v26）；0 = 未设置。 */
    @ColumnInfo(defaultValue = "0") val annualFeeMonth: Int = 0,
    /** 年费收取日（1–28，v26）。 */
    @ColumnInfo(defaultValue = "1") val annualFeeDay: Int = 1,
)

data class BankAccountBalance(
    @androidx.room.Embedded val account: BankAccount,
    val balance: Double,
)

@Entity(tableName = "notification_account_routes")
data class NotificationAccountRoute(@PrimaryKey val source: String, val accountId: Long)

internal fun seedDefaultWallets(db: androidx.sqlite.db.SupportSQLiteDatabase) {
    listOf(Triple("微信余额", "微信", "wallet-wechat-v1"), Triple("支付宝余额", "支付宝", "wallet-alipay-v1")).forEach { (name, bank, key) ->
        db.execSQL("INSERT INTO bank_accounts(name, bankName, lastFour, currency, openingBalance, exportKey) SELECT ?, ?, '', 'CNY', 0, ? WHERE NOT EXISTS (SELECT 1 FROM bank_accounts WHERE name = ? AND currency = 'CNY')", arrayOf(name, bank, key, name))
    }
}
