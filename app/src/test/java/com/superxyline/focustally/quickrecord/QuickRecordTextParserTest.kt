package com.superxyline.focustally.quickrecord

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class QuickRecordTextParserTest {

    @Test
    fun actualPaidAmountWinsOverOrderAmountAndDiscounts() {
        val draft = QuickRecordTextParser.parse(
            listOf(
                "账单详情", "支付成功", "收款方", "星巴克咖啡",
                "付款金额", "¥38.00", "优惠", "-¥5.00", "实付金额", "¥33.00",
            )
        )
        assertNotNull(draft)
        assertEquals(33.0, draft!!.amount, 0.0)
        assertEquals("星巴克咖啡", draft.merchant)
        assertEquals("餐饮", draft.category)
        assertFalse(draft.isIncome)
    }

    @Test
    fun labeledPlainNumberWithoutCurrencySymbolIsParsed() {
        val draft = QuickRecordTextParser.parse(
            listOf("支付成功", "付款金额 45.80", "商户 全家便利店")
        )
        assertNotNull(draft)
        assertEquals(45.80, draft!!.amount, 0.0)
        assertEquals("全家便利店", draft.merchant)
    }

    @Test
    fun inlineLabelAndMerchantAreExtracted() {
        val draft = QuickRecordTextParser.parse(
            listOf("支付成功", "付款金额：25.50元", "商户：美团外卖")
        )
        assertNotNull(draft)
        assertEquals(25.50, draft!!.amount, 0.0)
        assertEquals("美团外卖", draft.merchant)
        assertEquals("餐饮", draft.category)
    }

    @Test
    fun balanceAndDiscountAmountsAreIgnored() {
        val draft = QuickRecordTextParser.parse(
            listOf("支付成功", "¥12.80", "钱包余额 ¥100.00", "优惠 ¥3.00")
        )
        assertNotNull(draft)
        assertEquals(12.80, draft!!.amount, 0.0)
    }

    @Test
    fun onlyExcludedAmountsReturnsNull() {
        assertNull(QuickRecordTextParser.parse(listOf("支付成功", "钱包余额 ¥100.00", "优惠 ¥3.00")))
    }

    @Test
    fun incomeReceiptIsDetected() {
        val draft = QuickRecordTextParser.parse(
            listOf("微信支付", "收款到账通知", "收款金额￥88.00", "收款方：张三")
        )
        assertNotNull(draft)
        assertTrue(draft!!.isIncome)
        assertEquals(88.0, draft.amount, 0.0)
        assertEquals("张三", draft.merchant)
    }

    @Test
    fun labelAndValueOnSeparateLinesWorks() {
        val draft = QuickRecordTextParser.parse(
            listOf("交易成功", "订单金额", "128.00", "收款方", "海底捞火锅")
        )
        assertNotNull(draft)
        assertEquals(128.0, draft!!.amount, 0.0)
        assertEquals("海底捞火锅", draft.merchant)
        assertEquals("餐饮", draft.category)
    }

    @Test
    fun nonPaymentPageIsRejected() {
        assertNull(QuickRecordTextParser.parse(listOf("聊天", "你好", "在吗", "今天吃什么")))
    }

    @Test
    fun failedPaymentPageIsRejected() {
        assertNull(
            QuickRecordTextParser.parse(
                listOf("支付失败", "付款金额 ¥20.00", "重新支付")
            )
        )
    }

    @Test
    fun ambiguousSamePriorityAmountsAreRejected() {
        assertNull(QuickRecordTextParser.parse(listOf("支付成功", "¥10.00", "¥20.00")))
    }

    @Test
    fun paymentTimeIsParsed() {
        val draft = QuickRecordTextParser.parse(
            listOf("支付成功", "付款金额", "¥66.00", "支付时间", "2027-01-01 22:30:15")
        )
        assertNotNull(draft)
        val cal = Calendar.getInstance().apply { timeInMillis = draft!!.occurredAt!! }
        assertEquals(2027, cal.get(Calendar.YEAR))
        assertEquals(Calendar.JANUARY, cal.get(Calendar.MONTH))
        assertEquals(1, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(22, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, cal.get(Calendar.MINUTE))
    }

    @Test
    fun categoryInferenceCoversCommonTypes() {
        assertEquals("交通", QuickRecordTextParser.inferCategory("滴滴出行"))
        assertEquals("通讯", QuickRecordTextParser.inferCategory("中国移动话费"))
        assertEquals("医疗", QuickRecordTextParser.inferCategory("老百姓大药房"))
        assertEquals("会员订阅", QuickRecordTextParser.inferCategory("视频会员续费"))
        assertEquals("其他", QuickRecordTextParser.inferCategory("未知商户"))
    }
}
