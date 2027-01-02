package com.superxyline.focustally.ui.screens

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.superxyline.focustally.R
import com.superxyline.focustally.quickrecord.QuickRecordTileService
import com.superxyline.focustally.quickrecord.ScreenReadAccessibilityService
import com.superxyline.focustally.ui.theme.Space
import kotlinx.coroutines.launch

/** 设置页：通知栏快捷开关 + 屏幕读取（无障碍）授权入口。 */
@Composable
internal fun QuickRecordSettings() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var accessibilityEnabled by remember { mutableStateOf(ScreenReadAccessibilityService.isEnabled(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityEnabled = ScreenReadAccessibilityService.isEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    ListItem(
        headlineContent = {
            Text("通知栏快捷记账", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        },
        supportingContent = {
            Text(
                text = if (accessibilityEnabled) {
                    "已开启屏幕读取；在支付/账单页面点按快捷开关即可自动预填"
                } else {
                    "可添加到通知栏快捷开关；开启屏幕读取后可自动识别当前页面付款记录"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        modifier = Modifier.heightIn(min = 56.dp),
        colors = settingsListItemColors(),
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Space.PageHorizontal, end = Space.PageHorizontal, bottom = 10.dp),
    ) {
        Text(
            text = "使用方式：在支付宝/微信等支付成功或账单详情页，下拉通知栏点按「快捷记账」，弹窗会自动带入识别到的金额、商户、分类与时间，确认或稍作修改后即可保存。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = if (accessibilityEnabled) "屏幕读取权限 · 已开启" else "屏幕读取权限 · 未开启（仅能手动填写）",
            style = MaterialTheme.typography.bodySmall,
            color = if (accessibilityEnabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = 6.dp),
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }.onFailure {
                    Toast.makeText(context, "无法打开无障碍设置，请从系统设置中开启", Toast.LENGTH_LONG).show()
                }
            }) {
                Text(if (accessibilityEnabled) "管理屏幕读取权限" else "开启屏幕读取权限")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                TextButton(onClick = { requestAddQuickTile(context) }) {
                    Text("添加到通知栏")
                }
            }
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Text(
                text = "请下拉通知栏 → 编辑快捷开关 → 将「快捷记账」拖到通知栏。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ScreenshotRecordToggle(
            accessibilityEnabled = accessibilityEnabled,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/** 截图记账开关（v26）：磁贴点击 → 无障碍截屏 → OCR 视觉模型识别 → 预填记账弹窗。 */
@Composable
private fun ScreenshotRecordToggle(accessibilityEnabled: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = remember { com.superxyline.focustally.util.ThemeManager(context) }
    val screenshotEnabled by theme.screenshotRecordEnabled.collectAsState(initial = false)
    val ocrKeyConfigured by theme.ocrApiKey.collectAsState(initial = "")
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    ListItem(
        headlineContent = {
            Text("截图记账（AI 识别）", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        },
        supportingContent = {
            Text(
                text = when {
                    !accessibilityEnabled -> "需先开启屏幕读取权限"
                    ocrKeyConfigured.isBlank() -> "需先在 AI 配置中填写 OCR 模型与密钥"
                    else -> "点按磁贴自动截屏并交给 AI 识别账单内容，识别结果预填到记账弹窗；仅 Android 11+ 支持"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingContent = {
            androidx.compose.material3.Switch(
                checked = screenshotEnabled,
                onCheckedChange = { want ->
                    if (want && !accessibilityEnabled) {
                        Toast.makeText(context, "请先开启屏幕读取权限", Toast.LENGTH_SHORT).show()
                        return@Switch
                    }
                    if (want && ocrKeyConfigured.isBlank()) {
                        Toast.makeText(context, "请先在 AI 配置中填写 OCR 模型与密钥", Toast.LENGTH_SHORT).show()
                        return@Switch
                    }
                    scope.launch { theme.setScreenshotRecordEnabled(want) }
                },
            )
        },
        modifier = modifier.heightIn(min = 56.dp),
        colors = settingsListItemColors(),
    )
}

private fun requestAddQuickTile(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    runCatching {
        val statusBarManager = context.getSystemService(Context.STATUS_BAR_SERVICE) as StatusBarManager
        val component = ComponentName(context, QuickRecordTileService::class.java)
        val icon = Icon.createWithResource(context, R.drawable.ic_tile_quick_record)
        statusBarManager.requestAddTileService(
            component,
            context.getString(R.string.quick_record_tile_label),
            icon,
            context.mainExecutor,
        ) { result ->
            val message = when (result) {
                0 -> "已添加到通知栏快捷开关"
                2 -> "快捷开关已在通知栏中"
                else -> "请在通知栏编辑中手动添加「快捷记账」"
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }.onFailure {
        Toast.makeText(context, "请在通知栏编辑中手动添加「快捷记账」", Toast.LENGTH_SHORT).show()
    }
}
