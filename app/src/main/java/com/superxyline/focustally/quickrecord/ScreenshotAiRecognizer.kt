package com.superxyline.focustally.quickrecord

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.HardwareBuffer
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import com.superxyline.focustally.service.AiApiMode
import com.superxyline.focustally.service.AiApiProtocol
import com.superxyline.focustally.util.ThemeManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

/**
 * 截图 AI 记账（v26）：把无障碍截屏交给已配置的 OCR 视觉模型识别，
 * 解析出单笔账单（金额/类型/分类/备注/日期）后写入 QuickRecordStore，
 * 并打开快捷记账弹窗预填。识别失败时也打开弹窗让用户手填。
 *
 * 识别只在内存中处理截图，不留存图片原图；解析结果与读屏路径同样走
 * QuickRecordStore 的 15 分钟有效期与"离开付款页即清"语义。
 */
object ScreenshotAiRecognizer {
    private const val TAG = "QuickRecordShot"

    // lazy：纯 JVM 单测里只调 parseResponse，不应触碰 Handler / OkHttp 初始化
    private val httpClient by lazy {
        OkHttpClient.Builder()
            .callTimeout(90, TimeUnit.SECONDS)
            .readTimeout(80, TimeUnit.SECONDS)
            .build()
    }

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    /** 无障碍截屏回调拿到 HardwareBuffer 后从这里进入识别流程（须在回调返回前完成拷贝）。 */
    fun recognizeAndOpen(context: Context, buffer: HardwareBuffer) {
        val appContext = context.applicationContext
        val screen = runCatching {
            val wrapped = Bitmap.wrapHardwareBuffer(buffer, null)
            wrapped?.copy(Bitmap.Config.ARGB_8888, false)
        }.getOrNull()
        if (screen == null) {
            openQuickRecord(appContext)
            return
        }
        // 无障碍服务主线程只做位图转换，网络与编码丢给 IO 线程。
        Thread {
            try {
                val result = kotlinx.coroutines.runBlocking { recognize(appContext, screen) }
                if (result != null && result.amount > 0.0) {
                    QuickRecordStore.save(
                        appContext,
                        QuickRecordSnapshot(
                            sourcePackage = "screenshot",
                            sourceLabel = "截图识别",
                            amount = result.amount,
                            isIncome = result.type == "INCOME",
                            merchant = result.note,
                            category = result.category.ifBlank { "其他" },
                            occurredAt = result.date,
                            capturedAt = System.currentTimeMillis(),
                        )
                    )
                    Log.i(TAG, "Screenshot recognized amount=${result.amount} category=${result.category}")
                } else {
                    Log.i(TAG, "Screenshot recognized nothing, fallback to manual entry")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Screenshot recognition failed", e)
            } finally {
                screen.recycle()
                openQuickRecord(appContext)
            }
        }.start()
    }

    private fun openQuickRecord(context: Context) {
        mainHandler.post {
            runCatching {
                val intent = quickRecordLaunchIntent(context)
                context.startActivity(intent)
            }.onFailure { Log.w(TAG, "Cannot launch quick record from background", it) }
        }
    }

    /** 调 OCR 视觉模型识别单笔账单；任何失败返回 null。 */
    private suspend fun recognize(context: Context, bitmap: Bitmap): ScreenshotParseResult? = withContext(Dispatchers.IO) {
        val theme = ThemeManager(context)
        val apiKey = theme.ocrApiKey.first()
        val baseUrl = theme.ocrBaseUrl.first()
        val model = theme.ocrModel.first()
        val mode = runCatching { theme.ocrApiMode.first() }.getOrDefault(AiApiMode.OPENAI)
        if (apiKey.isBlank() || model.isBlank()) return@withContext null

        val scaled = scaleDown(bitmap, 2048) ?: return@withContext null
        val base64 = ByteArrayOutputStream().use { output ->
            if (scaled.compress(Bitmap.CompressFormat.JPEG, 85, output)) {
                Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
            } else null
        }
        if (scaled !== bitmap) scaled.recycle()
        if (base64 == null) return@withContext null

        val currentTime = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date())
        val prompt = "你是账单识别助手。当前时间：$currentTime。这是用户刚截屏的手机页面（可能是支付成功页、账单详情页或消费记录）。请识别页面中【最新的一笔交易】，只返回如下 JSON（不要包含任何说明或 markdown 块）：\n" +
            "{\"amount\": 0.0, \"type\": \"EXPENSE\"或\"INCOME\", \"category\": \"分类\", \"note\": \"备注\", \"date\": \"YYYY-MM-DD\"}\n" +
            "规则：\n" +
            "1. 只识别一笔最显眼的交易（付款金额/退款金额），不要输出数组。\n" +
            "2. 分类从：餐饮, 交通, 购物, 娱乐, 居住, 医疗, 教育, 人情, 投资, 收入, 其他 中选一个。\n" +
            "3. 备注填具体内容（如\"瑞幸咖啡\"\"美团外卖\"），页面无内容时用空字符串。\n" +
            "4. 页面没有明确日期时用当前日期 ${currentTime.substring(0, 10)}。\n" +
            "5. 金额必须是数字（不含货币符号）；页面没有有效交易时返回 {\"amount\": 0}。"

        val json = AiApiProtocol.body(mode, model, prompt, base64)
        val request = AiApiProtocol.request(baseUrl, mode, apiKey, json)
        val payload = httpClient.newCall(request).execute().use { response ->
            require(response.isSuccessful) { "AI 服务返回 ${response.code}" }
            response.body?.string() ?: throw IllegalArgumentException("AI 服务无返回内容")
        }
        parseResponse(AiApiProtocol.text(payload, mode))
    }

    /** 容忍 markdown 包裹的 JSON，解析单笔识别结果。 */
    internal fun parseResponse(text: String): ScreenshotParseResult? {
        val cleaned = text.trim()
            .removePrefix("```json").removePrefix("```")
            .removeSuffix("```").trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return runCatching {
            val json = JSONObject(cleaned.substring(start, end + 1))
            val amount = when (val a = json.opt("amount")) {
                is Number -> a.toDouble()
                is String -> a.toDoubleOrNull() ?: 0.0
                else -> 0.0
            }
            ScreenshotParseResult(
                amount = amount,
                type = json.optString("type", "EXPENSE").ifBlank { "EXPENSE" },
                category = json.optString("category", "其他"),
                note = json.optString("note", ""),
                date = json.optString("date").takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching {
                        java.time.LocalDate.parse(raw)
                            .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                    }.getOrNull()
                },
            )
        }.getOrNull()
    }

    private fun scaleDown(bitmap: Bitmap, maxEdge: Int): Bitmap? {
        val edge = maxOf(bitmap.width, bitmap.height)
        if (edge <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / edge
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }
}

internal data class ScreenshotParseResult(
    val amount: Double,
    val type: String,
    val category: String,
    val note: String,
    val date: Long?,
)
