package com.superxyline.focustally.quickrecord

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 快捷记账的可选屏幕读取服务。
 *
 * 仅在系统设置中由用户手动开启后工作：监听窗口内容变化，提取当前页面可见文本并尝试解析
 * 支付成功页/账单详情页。只有解析出有效金额且具备支付语义的页面才会更新缓存；
 * 页面原文不落盘，也不上传。
 */
class ScreenReadAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private val pendingInspect = AtomicBoolean(false)
    private var pendingPackage: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        runCatching {
            serviceInfo = serviceInfo.apply {
                eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                    AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
                flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                    AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                    AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
                notificationTimeout = 180
            }
        }
        Log.i(TAG, "Screen read service connected")
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString().orEmpty()
        if (pkg.isBlank()) return
        if (pkg == packageName ||
            pkg == "com.android.systemui" ||
            pkg.contains("launcher", ignoreCase = true)
        ) return
        pendingPackage = pkg
        if (pendingInspect.compareAndSet(false, true)) {
            handler.postDelayed({
                pendingInspect.set(false)
                val target = pendingPackage ?: return@postDelayed
                inspect(target)
            }, 180L)
        }
    }

    override fun onInterrupt() = Unit

    /**
     * 截图记账（v26）：磁贴点击后由这里截屏并交给 AI 识别。
     * 要求 Android 11+（API 30）且服务配置 canTakeScreenshot；失败时直接打开手填弹窗。
     */
    fun captureAndRecognize() {
        if (android.os.Build.VERSION.SDK_INT < 30) {
            launchQuickRecordFallback()
            return
        }
        runCatching {
            takeScreenshot(
                android.view.Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : AccessibilityService.TakeScreenshotCallback {
                    override fun onSuccess(screenshot: AccessibilityService.ScreenshotResult) {
                        ScreenshotAiRecognizer.recognizeAndOpen(
                            this@ScreenReadAccessibilityService,
                            screenshot.hardwareBuffer,
                        )
                    }

                    override fun onFailure(errorCode: Int) {
                        Log.w(TAG, "takeScreenshot failed code=$errorCode")
                        launchQuickRecordFallback()
                    }
                },
            )
        }.onFailure {
            Log.w(TAG, "takeScreenshot error", it)
            launchQuickRecordFallback()
        }
    }

    private fun launchQuickRecordFallback() {
        handler.post {
            runCatching { startActivity(quickRecordLaunchIntent(this)) }
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun inspect(pkg: String) {
        runCatching {
            val texts = ArrayList<String>()
            val root = rootInActiveWindow
            if (root != null && root.packageName?.toString() == pkg) {
                collectTexts(root, texts, 0)
            }
            if (texts.isEmpty()) {
                for (window in windows) {
                    val windowRoot = window.root ?: continue
                    if (windowRoot.packageName?.toString() == pkg) {
                        collectTexts(windowRoot, texts, 0)
                    }
                }
            }
            if (texts.isEmpty()) return
            val draft = QuickRecordTextParser.parse(texts)
            if (draft == null) {
                // 当前前台页面不再是付款/账单页：清掉旧快照，避免快捷记账误用之前的页面。
                if (QuickRecordStore.load(this) != null) QuickRecordStore.clear(this)
                return
            }
            QuickRecordStore.save(
                this,
                QuickRecordSnapshot(
                    sourcePackage = pkg,
                    sourceLabel = QuickRecordStore.sourceLabel(this, pkg),
                    amount = draft.amount,
                    isIncome = draft.isIncome,
                    merchant = draft.merchant,
                    category = draft.category,
                    occurredAt = draft.occurredAt,
                    capturedAt = System.currentTimeMillis(),
                )
            )
            Log.d(TAG, "Payment page parsed pkg=$pkg amount=${draft.amount} source=${draft.merchant.isNotEmpty()}")
        }.onFailure { Log.w(TAG, "Inspect failed", it) }
    }

    private fun collectTexts(node: AccessibilityNodeInfo?, out: MutableList<String>, depth: Int) {
        if (node == null || depth > 60 || out.size >= 300) return
        val text = node.text?.toString()?.trim()
        if (!text.isNullOrEmpty()) out += text
        else {
            val desc = node.contentDescription?.toString()?.trim()
            if (!desc.isNullOrEmpty()) out += desc
        }
        val childCount = node.childCount
        for (i in 0 until childCount) {
            collectTexts(node.getChild(i), out, depth + 1)
        }
    }

    companion object {
        private const val TAG = "QuickRecordScreen"

        @Volatile
        private var instance: ScreenReadAccessibilityService? = null

        /** 磁贴入口：服务在线时触发截屏识别；服务未开启返回 false。 */
        fun captureAndRecognizeIfOnline(): Boolean {
            val service = instance ?: return false
            service.captureAndRecognize()
            return true
        }

        fun isEnabled(context: Context): Boolean = runCatching {
            val expected = ComponentName(context, ScreenReadAccessibilityService::class.java)
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            enabled.split(':').any { ComponentName.unflattenFromString(it) == expected }
        }.getOrDefault(false)
    }
}
