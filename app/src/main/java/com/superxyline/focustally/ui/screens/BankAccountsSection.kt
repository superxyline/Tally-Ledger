package com.superxyline.focustally.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.superxyline.focustally.data.BankAccount
import com.superxyline.focustally.data.BankAccountBalance
import com.superxyline.focustally.data.BankAccountType
import com.superxyline.focustally.data.CurrencyAsset
import com.superxyline.focustally.ui.TransactionViewModel
import com.superxyline.focustally.ui.component.LiquidCard
import com.superxyline.focustally.ui.component.LiquidMaterial
import com.superxyline.focustally.ui.component.LiquidSize
import com.superxyline.focustally.ui.theme.LiquidColors
import com.superxyline.focustally.ui.theme.LiquidSpace
import com.superxyline.focustally.ui.theme.LiquidType
import com.superxyline.focustally.ui.theme.tabularNumbers
import com.superxyline.focustally.util.FormatMoney

/** 单个币种的银行卡净余额；信用卡欠款按带符号的负数计入。 */
internal data class BankBalanceCurrencyTotal(
    val currency: String,
    val balance: Double,
    val accountCount: Int,
    val creditCount: Int,
)

/**
 * 按币种分别汇总银行卡余额，不跨币种相加。
 * 余额沿用账户带符号的净额（openingBalance + 收入 - 支出），信用卡欠款为负，直接参与同币种相减。
 */
internal fun bankBalanceTotals(rows: List<BankAccountBalance>): List<BankBalanceCurrencyTotal> =
    rows.groupBy { it.account.currency }
        .map { (currency, currencyRows) ->
            BankBalanceCurrencyTotal(
                currency = currency,
                balance = currencyRows.sumOf { it.balance },
                accountCount = currencyRows.size,
                creditCount = currencyRows.count { it.account.type == BankAccountType.CREDIT },
            )
        }
        .sortedWith(compareByDescending<BankBalanceCurrencyTotal> { it.balance }.thenBy { it.currency })

/** 汇总卡副标题：账户数量固定展示，有信用卡时补充张数提示。 */
internal fun bankBalanceCaption(accountCount: Int, creditCount: Int): String =
    if (creditCount > 0) "共 $accountCount 张卡 · 含 $creditCount 张信用卡" else "共 $accountCount 张卡"

/** 主卡币种选择：默认人民币 CNY 优先；本机没有 CNY 账户时才回退到余额最高的币种。 */
internal fun pickMainCurrencyTotal(totals: List<BankBalanceCurrencyTotal>): BankBalanceCurrencyTotal? =
    totals.firstOrNull { it.currency == "CNY" } ?: totals.firstOrNull()

@Composable
internal fun BankAccountsSection(
    viewModel: TransactionViewModel,
    onEdit: (Long?) -> Unit,
    currencies: List<CurrencyAsset> = emptyList(),
) {
    val accounts by viewModel.bankAccounts.collectAsState()
    val totals = remember(accounts) { bankBalanceTotals(accounts) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("银行卡", style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = { onEdit(null) }) { Text("添加银行卡") }
        }
        BankBalanceSummaryCard(
            accounts = accounts,
            totals = totals,
            currencies = currencies,
            modifier = Modifier.fillMaxWidth().padding(horizontal = LiquidSpace.PagePadding),
        )
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (accounts.isEmpty()) Text("设置当前余额后，记账时就能选择这张卡。仅在本机记录，不会发起银行扣款。")
            accounts.forEach { row ->
                OutlinedCard(onClick = { onEdit(row.account.id) }, modifier = Modifier.fillMaxWidth()) {
                    ListItem(
                        headlineContent = { Text(row.account.name) },
                        leadingContent = { BankBrandIcon(bankBrandFor(row.account), Modifier.size(32.dp)) },
                        supportingContent = { Text(bankAccountSubtitle(row.account)) },
                        trailingContent = { Text(row.account.currency + " " + FormatMoney(row.balance)) },
                    )
                }
            }
        }
    }
}

/**
 * 银行卡余额 Hero 卡：与「非余额资产」卡同款 Liquid Hero 视觉，只汇总银行卡 / 钱包账户，
 * 主金额取金额最高的币种档位；多币种时在卡内逐币种列出，绝不跨币种相加。
 */
@Composable
private fun BankBalanceSummaryCard(
    accounts: List<BankAccountBalance>,
    totals: List<BankBalanceCurrencyTotal>,
    currencies: List<CurrencyAsset>,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val palette = LiquidColors.of(isDark)
    val scheme = MaterialTheme.colorScheme
    val symbolOf: (String) -> String = { code -> currencySymbolOf(code, currencies) }
    // 主金额默认人民币 CNY：即便美元等外币余额更高，也不抢占主卡位（多币种仍在下方逐行列出）
    val main = pickMainCurrencyTotal(totals)
    val mainBalance = main?.balance ?: 0.0
    val creditCount = totals.sumOf { it.creditCount }

    LiquidCard(
        modifier = modifier,
        material = LiquidMaterial.Hero,
        size = LiquidSize.Lg,
        isDark = isDark,
    ) {
        Text(
            text = if (totals.size > 1) "银行卡余额 · 分币种" else "银行卡余额",
            style = LiquidType.Caption,
            color = scheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        // 欠款为负时用支出语义色，避免把负余额误读成可支配余额
        Text(
            text = "${symbolOf(main?.currency ?: "CNY")} ${amountFormat.format(mainBalance)}",
            style = LiquidType.DisplayL.tabularNumbers(),
            color = if (mainBalance < 0.0) palette.expense else scheme.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = bankBalanceCaption(accounts.size, creditCount),
            style = LiquidType.Caption,
            color = scheme.onSurfaceVariant,
        )
        if (totals.size > 1) {
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(scheme.onSurface.copy(alpha = 0.08f))
            )
            Spacer(Modifier.height(12.dp))
            totals.chunked(2).forEachIndexed { rowIndex, rowCurrencies ->
                if (rowIndex > 0) Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    rowCurrencies.forEach { total ->
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = total.currency,
                                style = LiquidType.Caption,
                                color = scheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${symbolOf(total.currency)} ${amountFormat.format(total.balance)}",
                                style = LiquidType.ListTitle.tabularNumbers(),
                                color = if (total.balance < 0.0) palette.expense else scheme.onSurface,
                            )
                        }
                    }
                    if (rowCurrencies.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

internal fun bankAccountSubtitle(account: BankAccount): String =
    listOfNotNull(
        when (account.type) {
            BankAccountType.CREDIT -> "信用卡"
            BankAccountType.LOAN -> "贷款负债"
            else -> null
        },
        account.bankName.ifBlank { null },
        account.lastFour.takeIf { it.isNotBlank() }?.let { "尾号 " + it },
        account.takeIf { it.type == BankAccountType.CREDIT && it.annualFeeAmount > 0 && it.annualFeeMonth in 1..12 }
            ?.let { "年费 ${it.annualFeeMonth}月${it.annualFeeDay}日 ¥${FormatMoney(it.annualFeeAmount)}" },
    ).joinToString(" · ").ifBlank { "银行卡" }
