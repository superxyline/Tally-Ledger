package com.superxyline.focustally.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TransactionType {
    EXPENSE, INCOME, REPAYMENT, TRANSFER,
    /** 借出：把钱借给别人，仅记录在案，不计入支出统计；关联账户时余额相应减少。 */
    LEND,
    /** 借入：向别人借钱，仅记录在案，不计入收入统计；关联账户时余额相应增加。 */
    BORROW,
}

/** 报销状态：不涉及（默认）/ 待报销 / 已报销。 */
enum class ReimburseStatus { NONE, PENDING, DONE }

@Entity(
    tableName = "transactions",
    indices = [
        Index("date"),
        Index("type"),
        Index("category"),
        Index("currency"),
        Index("uuid"),
        Index("cycleBillId"),
        Index("bankAccountId"),
        Index("transferToAccountId"),
    ]
)
data class Transaction(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val amount: Double,
    val category: String,
    val note: String,
    val date: Long,
    val type: TransactionType,
    val currency: String = "CNY",
    val uuid: String? = null,
    val cycleBillId: Long? = null,
    val bankAccountId: Long? = null,
    @androidx.room.ColumnInfo(defaultValue = "NULL") val transferToAccountId: Long? = null,
    /** 报销标记（v25）：0 不涉及 / 1 待报销 / 2 已报销。 */
    @androidx.room.ColumnInfo(defaultValue = "0") val reimburseStatus: Int = 0,
    /** 关联的原支出 id（v25）：退款记 INCOME 时指向被退款的支出账单。 */
    @androidx.room.ColumnInfo(defaultValue = "NULL") val refundOfId: Long? = null,
    /** 自由标签（v25）：逗号分隔，如 "出差,北京"。 */
    @androidx.room.ColumnInfo(defaultValue = "''") val tags: String = "",
)
