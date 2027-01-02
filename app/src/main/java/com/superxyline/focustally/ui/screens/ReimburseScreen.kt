package com.superxyline.focustally.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.superxyline.focustally.data.Transaction
import com.superxyline.focustally.ui.TransactionViewModel
import com.superxyline.focustally.ui.component.LiquidCard
import com.superxyline.focustally.ui.component.LiquidMaterial
import com.superxyline.focustally.ui.component.LiquidSize
import com.superxyline.focustally.ui.theme.LiquidColors
import com.superxyline.focustally.ui.theme.LiquidSpace
import com.superxyline.focustally.ui.theme.LiquidType
import com.superxyline.focustally.ui.theme.tabularNumbers
import com.superxyline.focustally.util.FormatMoney
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 首页「报销管理」入口卡：有待报销账单时显示数量。 */
@Composable
internal fun ReimburseEntryCard(onOpen: () -> Unit) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val scheme = MaterialTheme.colorScheme
    LiquidCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LiquidSpace.PagePadding),
        material = LiquidMaterial.Glass,
        size = LiquidSize.Sm,
        isDark = isDark,
        onClick = onOpen,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp).background(color = scheme.primary.copy(alpha = 0.14f), shape = CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Receipt, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("报销管理", style = LiquidType.ListTitle, color = scheme.onSurface)
                Text("标记待报销账单，批量核销并导出清单", style = LiquidType.Caption, color = scheme.onSurfaceVariant)
            }
        }
    }
}

/** 报销管理页：待报销 / 已报销两个视图，支持多选核销与复制清单。 */
@Composable
fun ReimburseScreen(
    viewModel: TransactionViewModel,
    onBack: () -> Unit,
    onUpdateTopBar: (String, (() -> Unit)?) -> Unit = { _, _ -> },
) {
    var showDone by remember { mutableStateOf(false) }
    val status = if (showDone) 2 else 1
    val reimbursements by viewModel.observeReimbursements(status).collectAsState(initial = emptyList())
    val selected = remember { mutableStateMapOf<Long, Boolean>() }
    var busy by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(showDone) { selected.clear() }
    LaunchedEffect(Unit) {
        onUpdateTopBar("报销管理") { onBack() }
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val palette = LiquidColors.of(isDark)
    val scheme = MaterialTheme.colorScheme
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    fun toggle(id: Long) {
        selected[id] = !(selected[id] ?: false)
    }

    fun buildReportText(): String {
        val rows = reimbursements.filter { selected[it.id] == true }.ifEmpty { reimbursements }
        if (rows.isEmpty()) return ""
        val sb = StringBuilder("报销清单（")
        sb.append(if (showDone) "已报销" else "待报销").append("）\n")
        var totalCny = 0.0
        rows.forEach { tx ->
            sb.append(sdf.format(Date(tx.date)))
                .append("  ").append(tx.category)
                .append("  ").append(tx.currency).append(' ').append(FormatMoney(tx.amount))
            if (tx.note.isNotBlank()) sb.append("  备注：").append(tx.note)
            sb.append('\n')
            if (tx.currency == "CNY") totalCny += tx.amount
        }
        sb.append("人民币合计：").append(FormatMoney(totalCny))
        return sb.toString()
    }

    Column(Modifier.fillMaxSize()) {
        // 状态切换
        TabRow(selectedTabIndex = if (showDone) 1 else 0) {
            Tab(selected = !showDone, onClick = { showDone = false }, text = { Text("待报销") })
            Tab(selected = showDone, onClick = { showDone = true }, text = { Text("已报销") })
        }

        if (reimbursements.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (showDone) "还没有已核销的报销" else "还没有待报销账单\n在记账或编辑账单时打开「报销」开关",
                    style = LiquidType.Body, color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(LiquidSpace.PagePadding),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().weight(1f),
                contentPadding = PaddingValues(horizontal = LiquidSpace.PagePadding, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(reimbursements.size, key = { reimbursements[it].id }) { index ->
                    val tx = reimbursements[index]
                    val checked = selected[tx.id] == true
                    Card(
                        onClick = { toggle(tx.id) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (checked) palette.brand.copy(alpha = 0.10f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        ),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked, onCheckedChange = { toggle(tx.id) })
                            Column(Modifier.weight(1f)) {
                                Text(
                                    listOf(tx.category, tx.note).filter { it.isNotBlank() }.joinToString(" · ")
                                        .ifBlank { "支出" },
                                    style = LiquidType.ListTitle, color = scheme.onSurface,
                                    maxLines = 1,
                                )
                                Text(
                                    sdf.format(Date(tx.date)),
                                    style = LiquidType.Caption, color = scheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                tx.currency + " " + FormatMoney(tx.amount),
                                style = LiquidType.ListTitle.tabularNumbers(),
                                color = palette.expense,
                            )
                        }
                    }
                }
            }

            // 底部操作栏
            Row(
                Modifier.fillMaxWidth().padding(horizontal = LiquidSpace.PagePadding, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "已选 ${selected.count { it.value }} 笔",
                    style = LiquidType.Caption, color = scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    enabled = reimbursements.isNotEmpty(),
                    onClick = {
                        val text = buildReportText()
                        if (text.isNotBlank()) clipboard.setText(AnnotatedString(text))
                    },
                ) { Text("复制清单") }
                Button(
                    enabled = !busy && selected.count { it.value } > 0,
                    onClick = {
                        val ids = selected.filter { it.value }.keys.toList()
                        val target = if (showDone) 1 else 2
                        busy = true
                        scope.launch {
                            try {
                                viewModel.setReimburseStatus(ids, target)
                                selected.clear()
                            } finally {
                                busy = false
                            }
                        }
                    },
                ) { Text(if (showDone) "撤销核销" else "核销所选") }
            }
        }
    }
}
