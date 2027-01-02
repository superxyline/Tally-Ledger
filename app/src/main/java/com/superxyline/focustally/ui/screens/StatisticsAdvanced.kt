package com.superxyline.focustally.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.superxyline.focustally.data.Transaction
import com.superxyline.focustally.data.TransactionType
import com.superxyline.focustally.ui.component.LiquidCard
import com.superxyline.focustally.ui.component.LiquidMaterial
import com.superxyline.focustally.ui.component.LiquidSize
import com.superxyline.focustally.ui.theme.LiquidColors
import com.superxyline.focustally.ui.theme.LiquidSpace
import com.superxyline.focustally.ui.theme.LiquidType
import com.superxyline.focustally.ui.theme.tabularNumbers
import com.superxyline.focustally.util.FormatMoney
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** 月偏移转 LongRange：0 = 当前自然月，-1 = 上月（按本地时区）。 */
internal fun naturalMonthRange(monthOffset: Int): LongRange {
    val cal = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, monthOffset)
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val start = cal.timeInMillis
    cal.add(Calendar.MONTH, 1)
    return start until cal.timeInMillis
}

/** 按 key 聚合金额（仅支出，已按币种过滤后传入）。 */
internal inline fun List<Transaction>.sumExpenseBy(keyOf: (Transaction) -> String): Map<String, Double> =
    filter { it.type == TransactionType.EXPENSE }
        .groupBy(keyOf)
        .mapValues { (_, list) -> list.sumOf { it.amount } }

/**
 * 近一年支出热力图（GitHub 风格）：全账户、指定币种，按自然日聚合支出，
 * 5 档颜色深浅，点击格子显示当日金额。
 */
@Composable
internal fun YearHeatmapCard(
    allTransactions: List<Transaction>,
    currencySymbol: String,
    currencyCode: String,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val palette = LiquidColors.of(isDark)
    val scheme = MaterialTheme.colorScheme

    val (startMs, days) = remember {
        val start = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -364)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val list = (start..start + 364L * 86400000L step 86400000L).toList()
        start to list
    }
    val dayTotals = remember(allTransactions, currencyCode) {
        val cal = Calendar.getInstance()
        val map = HashMap<Long, Double>()
        allTransactions.forEach { tx ->
            if (tx.type == TransactionType.EXPENSE && tx.currency == currencyCode) {
                cal.timeInMillis = tx.date
                cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
                map[cal.timeInMillis] = (map[cal.timeInMillis] ?: 0.0) + tx.amount
            }
        }
        map
    }
    val maxTotal = remember(days, dayTotals) { days.maxOfOrNull { dayTotals[it] ?: 0.0 } ?: 0.0 }
    var pickedDay by remember { mutableStateOf<Long?>(null) }
    val daySdf = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }

    LiquidCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LiquidSpace.PagePadding),
        material = LiquidMaterial.Glass,
        size = LiquidSize.Md,
        isDark = isDark,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("近一年支出热力图", style = LiquidType.CardTitle, color = scheme.onSurface)
            Text(
                "全部账户 · $currencyCode · 格子越深当日支出越多",
                style = LiquidType.Caption, color = scheme.onSurfaceVariant,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                items(53) { col ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        repeat(7) { row ->
                            val index = col * 7 + row
                            val day = if (index < days.size) days[index] else null
                            val total = day?.let { dayTotals[it] ?: 0.0 } ?: -1.0
                            val cellColor = when {
                                day == null || total < 0 -> Color.Transparent
                                total == 0.0 -> scheme.onSurface.copy(alpha = 0.06f)
                                maxTotal <= 0 -> palette.brand.copy(alpha = 0.25f)
                                else -> {
                                    val ratio = total / maxTotal
                                    palette.brand.copy(alpha = (0.2f + 0.75f * ratio.toFloat()))
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .background(cellColor, RoundedCornerShape(2.dp))
                                    .let { m -> day?.let { d -> m.clickable { pickedDay = d } } ?: m },
                            )
                        }
                    }
                }
            }
            pickedDay?.let { day ->
                Text(
                    "${daySdf.format(Date(day))} 支出 $currencySymbol ${FormatMoney(dayTotals[day] ?: 0.0)}",
                    style = LiquidType.ListTitle.tabularNumbers(),
                    color = palette.brand,
                )
            }
        }
    }
}

/**
 * 本月 vs 上月支出 Top3 分类同期对比：显示本月 Top3 分类在上月的同分类金额与变化幅度。
 */
@Composable
internal fun MonthTopCompareCard(
    allTransactions: List<Transaction>,
    currencySymbol: String,
    expenseColor: Color,
    incomeColor: Color,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val scheme = MaterialTheme.colorScheme

    val data = remember(allTransactions) {
        val thisMonth = allTransactions.filter { it.date in naturalMonthRange(0) }
        val lastMonth = allTransactions.filter { it.date in naturalMonthRange(-1) }
        val cur = thisMonth.sumExpenseBy { it.category }
            .toList().sortedByDescending { it.second }.take(3)
        val prev = lastMonth.sumExpenseBy { it.category }
        Triple(cur, prev, cur.sumOf { it.second })
    }
    val (top3, prevMap, curSum) = data

    LiquidCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LiquidSpace.PagePadding),
        material = LiquidMaterial.Glass,
        size = LiquidSize.Md,
        isDark = isDark,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("本月 Top3 分类对比", style = LiquidType.CardTitle, color = scheme.onSurface)
            Text(
                "与上月同期分类支出对比 · 本月合计 $currencySymbol ${FormatMoney(curSum)}",
                style = LiquidType.Caption.tabularNumbers(), color = scheme.onSurfaceVariant,
            )
            if (top3.isEmpty()) {
                Text("本月还没有支出记录", style = LiquidType.Body, color = scheme.onSurfaceVariant)
            } else {
                top3.forEach { (category, curAmount) ->
                    val prevAmount = prevMap[category] ?: 0.0
                    val delta = when {
                        prevAmount <= 0.0 -> null
                        else -> (curAmount - prevAmount) / prevAmount * 100.0
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(category, style = LiquidType.ListTitle, color = scheme.onSurface, maxLines = 1)
                            Text(
                                "上月 $currencySymbol ${FormatMoney(prevAmount)}",
                                style = LiquidType.Caption.tabularNumbers(),
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "$currencySymbol ${FormatMoney(curAmount)}",
                                style = LiquidType.ListTitle.tabularNumbers(),
                                color = scheme.onSurface,
                            )
                            Text(
                                text = when {
                                    delta == null -> "上月无此分类"
                                    else -> String.format(Locale.getDefault(), "%+.0f%%", delta)
                                },
                                style = LiquidType.Caption.tabularNumbers(),
                                color = when {
                                    delta == null -> scheme.onSurfaceVariant
                                    delta > 0.5 -> expenseColor
                                    delta < -0.5 -> incomeColor
                                    else -> scheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 标签支出统计：对当前筛选后的支出账单按标签聚合 Top5，附占比条。 */
@Composable
internal fun TagStatsCard(
    filteredTransactions: List<Transaction>,
    currencySymbol: String,
    expenseColor: Color,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val scheme = MaterialTheme.colorScheme

    val tagTotals = remember(filteredTransactions) {
        val byTag = HashMap<String, Double>()
        var total = 0.0
        filteredTransactions.forEach { tx ->
            if (tx.type != TransactionType.EXPENSE || tx.tags.isBlank()) return@forEach
            tx.tags.split(',').map { it.trim() }.filter { it.isNotEmpty() }.forEach { tag ->
                byTag[tag] = (byTag[tag] ?: 0.0) + tx.amount
            }
            total += tx.amount
        }
        byTag.toList().sortedByDescending { it.second }.take(5) to total
    }
    val (top5, tagTotal) = tagTotals

    if (top5.isEmpty()) return

    LiquidCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LiquidSpace.PagePadding),
        material = LiquidMaterial.Glass,
        size = LiquidSize.Md,
        isDark = isDark,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("标签支出 Top5", style = LiquidType.CardTitle, color = scheme.onSurface)
            Text(
                "按当前筛选范围统计 · 标签合计 $currencySymbol ${FormatMoney(tagTotal)}",
                style = LiquidType.Caption.tabularNumbers(), color = scheme.onSurfaceVariant,
            )
            top5.forEach { (tag, amount) ->
                val ratio = if (tagTotal > 0) (amount / tagTotal).toFloat() else 0f
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(tag, style = LiquidType.ListTitle, color = scheme.onSurface, maxLines = 1)
                        Text(
                            "$currencySymbol ${FormatMoney(amount)}",
                            style = LiquidType.ListTitle.tabularNumbers(),
                            color = scheme.onSurface,
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth(ratio.coerceIn(0.02f, 1f))
                            .height(5.dp)
                            .background(expenseColor, CircleShape),
                    )
                }
            }
        }
    }
}
