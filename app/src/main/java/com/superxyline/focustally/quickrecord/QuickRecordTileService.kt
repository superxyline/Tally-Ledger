package com.superxyline.focustally.quickrecord

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.superxyline.focustally.R
import com.superxyline.focustally.util.ThemeManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.Locale

/**
 * 通知栏快捷开关「快捷记账」。
 * 点按后在当前支付/账单页面上方弹出快捷记账底部弹窗；已授权屏幕读取且页面识别成功时自动预填。
 */
class QuickRecordTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onTileAdded() {
        super.onTileAdded()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        // 截图记账开关开启且读屏无障碍在线时，走「截屏 → AI 识别 → 预填」路径；
        // 否则保持原行为：直接打开快捷记账弹窗（读屏路径的快照依然会自动预填）。
        val screenshotEnabled = runBlocking {
            runCatching { ThemeManager(applicationContext).screenshotRecordEnabled.first() }.getOrDefault(false)
        }
        if (screenshotEnabled && Build.VERSION.SDK_INT >= 30 &&
            ScreenReadAccessibilityService.captureAndRecognizeIfOnline()
        ) {
            updateTile()
            return
        }
        val intent = quickRecordLaunchIntent(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        tile.label = getString(R.string.quick_record_tile_label)
        tile.state = Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val fresh = QuickRecordStore.loadFresh(this)
            tile.subtitle = fresh?.let {
                val prefix = if (it.isIncome) "+" else "-"
                "${it.sourceLabel} $prefix¥${String.format(Locale.CHINA, "%.2f", it.amount)}"
            } ?: getString(R.string.quick_record_tile_subtitle)
        }
        tile.updateTile()
    }
}
