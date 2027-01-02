package com.superxyline.focustally

import com.superxyline.focustally.quickrecord.ScreenshotAiRecognizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ScreenshotAiRecognizerTest {

    @Test
    fun `解析标准 JSON`() {
        val r = ScreenshotAiRecognizer.parseResponse(
            """{"amount": 25.5, "type": "EXPENSE", "category": "餐饮", "note": "瑞幸咖啡", "date": "2027-01-02"}"""
        )
        assertNotNull(r)
        assertEquals(25.5, r!!.amount, 0.001)
        assertEquals("餐饮", r.category)
        assertEquals("EXPENSE", r.type)
        assertEquals("瑞幸咖啡", r.note)
        assertNotNull(r.date)
    }

    @Test
    fun `容忍 markdown 包裹与说明文字`() {
        val r = ScreenshotAiRecognizer.parseResponse(
            "好的，识别结果如下：\n```json\n{\"amount\": \"128\", \"type\": \"INCOME\", \"category\": \"收入\", \"note\": \"工资\", \"date\": \"2027-01-01\"}\n```"
        )
        assertNotNull(r)
        assertEquals(128.0, r!!.amount, 0.001)
        assertEquals("INCOME", r.type)
    }

    @Test
    fun `无有效交易返回零金额`() {
        val r = ScreenshotAiRecognizer.parseResponse("""{"amount": 0}""")
        assertNotNull(r)
        assertEquals(0.0, r!!.amount, 0.001)
    }

    @Test
    fun `非 JSON 输入返回 null`() {
        assertNull(ScreenshotAiRecognizer.parseResponse("抱歉，我无法识别这张图片"))
    }
}
