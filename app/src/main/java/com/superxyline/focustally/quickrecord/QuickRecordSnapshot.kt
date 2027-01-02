package com.superxyline.focustally.quickrecord

/** 屏幕识别得到的最近一次付款/账单页面快照，用于预填快捷记账弹窗。 */
data class QuickRecordSnapshot(
    val sourcePackage: String,
    val sourceLabel: String,
    val amount: Double,
    val isIncome: Boolean,
    val merchant: String,
    val category: String,
    val occurredAt: Long?,
    val capturedAt: Long,
)
