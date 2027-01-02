package com.superxyline.focustally.quickrecord

import android.content.Context
import android.content.pm.PackageManager
import org.json.JSONObject

/**
 * 快捷记账识别结果的进程内缓存 + 轻量持久化（SharedPreferences）。
 * 只保存解析后的金额/商户/分类/时间，不保存页面原文。
 */
object QuickRecordStore {
    private const val PREFS = "quick_record_store"
    private const val KEY_LATEST = "latest_snapshot"
    private const val MAX_AGE_MS = 15 * 60 * 1000L

    @Volatile
    private var memory: QuickRecordSnapshot? = null

    @Synchronized
    fun save(context: Context, snapshot: QuickRecordSnapshot) {
        memory = snapshot
        runCatching {
            val json = JSONObject().apply {
                put("sourcePackage", snapshot.sourcePackage)
                put("sourceLabel", snapshot.sourceLabel)
                put("amount", snapshot.amount)
                put("isIncome", snapshot.isIncome)
                put("merchant", snapshot.merchant)
                put("category", snapshot.category)
                snapshot.occurredAt?.let { put("occurredAt", it) }
                put("capturedAt", snapshot.capturedAt)
            }
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_LATEST, json.toString()).apply()
        }
    }

    fun load(context: Context): QuickRecordSnapshot? {
        memory?.let { return it }
        val raw = runCatching {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_LATEST, null)
        }.getOrNull() ?: return null
        val parsed = runCatching {
            val json = JSONObject(raw)
            QuickRecordSnapshot(
                sourcePackage = json.optString("sourcePackage"),
                sourceLabel = json.optString("sourceLabel"),
                amount = json.optDouble("amount", 0.0),
                isIncome = json.optBoolean("isIncome", false),
                merchant = json.optString("merchant"),
                category = json.optString("category", "其他"),
                occurredAt = json.optLong("occurredAt", -1L).takeIf { it > 0 },
                capturedAt = json.optLong("capturedAt", 0L),
            )
        }.getOrNull()?.takeIf { it.amount > 0.0 && it.sourcePackage.isNotBlank() }
        memory = parsed
        return parsed
    }

    /** 仅返回最近 15 分钟内识别到的快照，避免误用很早以前的页面。 */
    fun loadFresh(context: Context, now: Long = System.currentTimeMillis()): QuickRecordSnapshot? =
        load(context)?.takeIf { it.capturedAt > 0 && now - it.capturedAt in 0..MAX_AGE_MS }

    fun clear(context: Context) {
        memory = null
        runCatching {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().remove(KEY_LATEST).apply()
        }
    }

    /** 展示用来源名称：常见支付 App 优先使用友好名称，其余读取应用名。 */
    fun sourceLabel(context: Context, packageName: String): String = when (packageName) {
        "com.tencent.mm" -> "微信"
        "com.eg.android.AlipayGphone" -> "支付宝"
        "com.unionpay" -> "云闪付"
        "com.android.shell" -> "系统页面"
        else -> runCatching {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        }.getOrDefault(packageName)
    }
}
