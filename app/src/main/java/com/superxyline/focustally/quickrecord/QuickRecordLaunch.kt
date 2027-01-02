package com.superxyline.focustally.quickrecord

import android.content.Context
import android.content.Intent

object QuickRecordLaunch {
    const val ACTION_OPEN = "com.superxyline.focustally.action.OPEN_QUICK_RECORD"
}

/** 通知栏快捷开关/快捷入口使用的启动 Intent。 */
fun quickRecordLaunchIntent(context: Context): Intent =
    Intent(context, QuickRecordActivity::class.java).apply {
        action = QuickRecordLaunch.ACTION_OPEN
        addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        )
    }
