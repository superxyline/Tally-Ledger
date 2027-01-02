package com.superxyline.focustally.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.superxyline.focustally.data.BankAccountBalance
import com.superxyline.focustally.data.BankAccountType
import com.superxyline.focustally.data.LoanPlan
import com.superxyline.focustally.data.LoanPlanCalculator
import com.superxyline.focustally.data.RepaymentMode
import com.superxyline.focustally.data.CurrencyAsset
import com.superxyline.focustally.ui.TransactionViewModel
import com.superxyline.focustally.ui.component.LiquidCard
import com.superxyline.focustally.ui.component.LiquidMaterial
import com.superxyline.focustally.ui.component.LiquidSize
import com.superxyline.focustally.ui.theme.LiquidColors
import com.superxyline.focustally.ui.theme.LiquidRadius
import com.superxyline.focustally.ui.theme.LiquidSpace
import com.superxyline.focustally.ui.theme.LiquidType
import com.superxyline.focustally.ui.theme.tabularNumbers
import com.superxyline.focustally.util.FormatMoney
import kotlin.math.roundToLong
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Calendar

/** 资产管理页里的「借出 / 借入与贷款计划」入口卡。 */
@Composable
internal fun LoanPlansEntryCard(onOpen: () -> Unit) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val scheme = MaterialTheme.colorScheme
    OutlinedCard(onClick = onOpen, modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = LiquidSpace.PagePadding)) {
        ListItem(
            headlineContent = { Text("借出 / 借入与贷款计划") },
            supportingContent = { Text("借出借入用账户转账记录，房贷车贷建还款计划逐期记还贷") },
            leadingContent = {
                Box(
                    Modifier.size(38.dp).background(color = scheme.primary.copy(alpha = 0.14f), shape = CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.AccountBalance, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(20.dp))
                }
            },
        )
    }
}

/** 贷款还款计划（分期还贷）管理页：列表 + 新建/编辑 + 一键记还贷。 */
@Composable
fun LoanPlansScreen(
    viewModel: TransactionViewModel,
    onUpdateTopBar: (String, (() -> Unit)?) -> Unit,
    onExit: () -> Unit,
) {
    val plans by viewModel.loanPlanList.collectAsState()
    val accounts by viewModel.bankAccounts.collectAsState()
    val currencies by viewModel.allAssets.collectAsState()
    val scope = rememberCoroutineScope()
    var editingPlan by remember { mutableStateOf<LoanPlan?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var repayPlan by remember { mutableStateOf<LoanPlan?>(null) }
    var prepayPlan by remember { mutableStateOf<LoanPlan?>(null) }
    var deletingPlan by remember { mutableStateOf<LoanPlan?>(null) }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(showEditor, editingPlan) {
        if (showEditor) {
            onUpdateTopBar(if (editingPlan == null) "新建贷款计划" else "编辑贷款计划") { onExit() }
        } else {
            onUpdateTopBar("贷款计划") { onExit() }
        }
    }

    suspend fun save(plan: LoanPlan) {
        busy = true; errorMsg = null
        try {
            viewModel.saveLoanPlan(plan)
            showEditor = false
        } catch (e: Exception) {
            errorMsg = e.message ?: "保存失败，请重试"
        } finally {
            busy = false
        }
    }

    if (showEditor) {
        LoanPlanEditor(
            original = editingPlan,
            accounts = accounts.filter { it.account.type == BankAccountType.LOAN },
            currencies = currencies,
            busy = busy,
            error = errorMsg,
            onSave = ::save,
        )
        return
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val palette = LiquidColors.of(isDark)
    val scheme = MaterialTheme.colorScheme

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = LiquidSpace.PagePadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (plans.isEmpty()) {
                item {
                    LiquidCard(Modifier.fillMaxWidth(), material = LiquidMaterial.Glass, size = LiquidSize.Md, isDark = isDark) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("还没有贷款计划", style = LiquidType.CardTitle, color = scheme.onSurface)
                            Text(
                                "先在「银行卡」里添加一个类型为「贷款」的账户（欠款余额填负数），再在这里创建还款计划。\n\n之后每月可一键记还贷：本金走账户转账减少欠款，利息自动记为支出。",
                                style = LiquidType.Body, color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            items(plans.size, key = { plans[it].id }) { index ->
                val plan = plans[index]
                val loanRow = accounts.firstOrNull { it.account.id == plan.accountId }
                LoanPlanCard(
                    plan = plan,
                    loanBalance = loanRow?.balance,
                    currency = loanRow?.account?.currency ?: "CNY",
                    currencies = currencies,
                    onEdit = { editingPlan = plan; showEditor = true },
                    onRepay = { repayPlan = plan },
                    onPrepay = { prepayPlan = plan },
                    onDelete = { deletingPlan = plan },
                )
            }
        }

        if (repayPlan != null) {
            LoanRepayDialog(
                plan = checkNotNull(repayPlan),
                accounts = accounts,
                busy = busy,
                error = errorMsg,
                onDismiss = {
                    repayPlan = null
                    errorMsg = null
                },
                onConfirm = { cashAccountId, period ->
                    val plan = checkNotNull(repayPlan)
                    busy = true; errorMsg = null
                    scope.launch {
                        try {
                            viewModel.recordLoanRepayment(plan.id, cashAccountId, period, System.currentTimeMillis())
                            repayPlan = null
                        } catch (e: Exception) {
                            errorMsg = e.message ?: "记还贷失败，请重试"
                        } finally {
                            busy = false
                        }
                    }
                },
            )
        }

        if (prepayPlan != null) {
            LoanPrepayDialog(
                plan = checkNotNull(prepayPlan),
                accounts = accounts,
                busy = busy,
                error = errorMsg,
                onDismiss = { prepayPlan = null; errorMsg = null },
                onConfirm = { cashAccountId, amount, shortenPeriods ->
                    val plan = checkNotNull(prepayPlan)
                    busy = true; errorMsg = null
                    scope.launch {
                        try {
                            viewModel.prepayLoan(plan.id, cashAccountId, amount, shortenPeriods, System.currentTimeMillis())
                            prepayPlan = null
                        } catch (e: Exception) {
                            errorMsg = e.message ?: "提前还款失败，请重试"
                        } finally {
                            busy = false
                        }
                    }
                },
            )
        }

        deletingPlan?.let { plan ->
            AlertDialog(
                onDismissRequest = { if (!busy) deletingPlan = null },
                title = { Text("删除贷款计划？") },
                text = { Text("只删除还款计划本身，账户与已记的流水都会保留。") },
                dismissButton = { TextButton(onClick = { deletingPlan = null }) { Text("取消") } },
                confirmButton = {
                    TextButton(onClick = {
                        busy = true
                        scope.launch {
                            try {
                                viewModel.deleteLoanPlan(plan.id)
                                deletingPlan = null
                            } catch (_: Exception) {
                            } finally { busy = false }
                        }
                    }) { Text("删除") }
                },
            )
        }
    }
}

@Composable
private fun LoanPlanCard(
    plan: LoanPlan,
    loanBalance: Double?,
    currency: String,
    currencies: List<CurrencyAsset>,
    onEdit: () -> Unit,
    onRepay: () -> Unit,
    onPrepay: () -> Unit,
    onDelete: () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val palette = LiquidColors.of(isDark)
    val scheme = MaterialTheme.colorScheme
    val symbol = currencySymbolOf(currency, currencies)
    val remain = LoanPlanCalculator.remainingPrincipal(plan)
    val nextPeriod = plan.paidPeriods + 1
    val nextSplit = LoanPlanCalculator.splitForPeriod(plan, nextPeriod)
    val modeLabel = when (plan.mode) {
        RepaymentMode.EQUAL_PAYMENT -> "等额本息"
        RepaymentMode.EQUAL_PRINCIPAL -> "等额本金"
        RepaymentMode.FIXED -> "固定月供"
    }

    LiquidCard(Modifier.fillMaxWidth(), material = LiquidMaterial.Glass, size = LiquidSize.Md, isDark = isDark) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(38.dp).background(color = scheme.error.copy(alpha = 0.14f), shape = CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.AccountBalance, contentDescription = null, tint = scheme.error, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(plan.lender.ifBlank { "贷款计划" }, style = LiquidType.CardTitle, color = scheme.onSurface)
                    Text(
                        "$modeLabel · 年利率 ${plan.annualRatePct}% · ${plan.totalPeriods} 期" +
                            if (plan.finished) " · 已结清" else "",
                        style = LiquidType.Caption, color = scheme.onSurfaceVariant,
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(if (plan.finished) "已结清" else "剩余本金", style = LiquidType.Caption, color = scheme.onSurfaceVariant)
                    Text(
                        "$symbol ${FormatMoney(remain)}",
                        style = LiquidType.DisplayM.tabularNumbers(),
                        color = palette.expense,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("月供", style = LiquidType.Caption, color = scheme.onSurfaceVariant)
                    Text(
                        "$symbol ${FormatMoney(LoanPlanCalculator.effectiveMonthlyPayment(plan))}",
                        style = LiquidType.ListTitle.tabularNumbers(),
                        color = scheme.onSurface,
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "进度 ${plan.paidPeriods}/${plan.totalPeriods} 期",
                    style = LiquidType.Caption, color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(10.dp))
                LinearProgressIndicator(
                    progress = { plan.paidPeriods.toFloat() / plan.totalPeriods.toFloat() },
                    modifier = Modifier.weight(1f).height(6.dp),
                    color = palette.brand,
                    trackColor = scheme.onSurface.copy(alpha = 0.08f),
                )
            }

            if (!plan.finished && nextSplit != null) {
                val dueDate = LoanPlanCalculator.paymentDueDate(plan, nextPeriod)
                Text(
                    "下期（第 $nextPeriod 期）· ${SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(dueDate))}：本金 ${FormatMoney(nextSplit.first)} + 利息 ${FormatMoney(nextSplit.second)}",
                    style = LiquidType.Caption.tabularNumbers(), color = scheme.onSurfaceVariant,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onRepay, enabled = !plan.finished) { Text("记一笔还贷") }
                TextButton(onClick = onPrepay, enabled = !plan.finished) { Text("提前还款") }
                TextButton(onClick = onEdit) { Text("编辑") }
                TextButton(onClick = onDelete, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Text("删除", color = scheme.error)
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun LoanPlanEditor(
    original: LoanPlan?,
    accounts: List<BankAccountBalance>,
    currencies: List<CurrencyAsset>,
    busy: Boolean,
    error: String?,
    onSave: suspend (LoanPlan) -> Unit,
) {
    var accountId by rememberSaveable { mutableStateOf(original?.accountId ?: accounts.firstOrNull()?.account?.id ?: 0L) }
    var lender by rememberSaveable { mutableStateOf(original?.lender.orEmpty()) }
    var mode by rememberSaveable { mutableStateOf(original?.mode ?: RepaymentMode.EQUAL_PAYMENT) }
    var principalText by rememberSaveable { mutableStateOf(original?.principal?.takeIf { it > 0 }?.let { FormatMoney(it) } ?: "") }
    var rateText by rememberSaveable { mutableStateOf(original?.annualRatePct?.takeIf { it > 0 }?.let { it.toString() } ?: "") }
    var periodsText by rememberSaveable { mutableStateOf(original?.totalPeriods?.takeIf { it > 0 }?.toString() ?: "") }
    var monthlyText by rememberSaveable { mutableStateOf(original?.monthlyPayment?.takeIf { it > 0 }?.let { FormatMoney(it) } ?: "") }
    var repaymentDayText by rememberSaveable { mutableStateOf(original?.repaymentDay?.takeIf { it > 0 }?.toString() ?: "20") }
    var firstDate by rememberSaveable { mutableStateOf(original?.firstPaymentDate ?: System.currentTimeMillis()) }
    var note by rememberSaveable { mutableStateOf(original?.note.orEmpty()) }
    var accountMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val principal = principalText.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
    val rate = rateText.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: 0.0
    val periods = periodsText.toIntOrNull()?.takeIf { it in 1..600 }
    val monthly = monthlyText.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
    val repaymentDay = repaymentDayText.toIntOrNull()?.takeIf { it in 1..28 }
    val canSave = !busy && accountId != 0L && principal != null && periods != null &&
        (mode != RepaymentMode.FIXED || monthly != null) && repaymentDay != null

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val palette = LiquidColors.of(isDark)
    val scheme = MaterialTheme.colorScheme
    val fieldShape = remember { RoundedCornerShape(LiquidRadius.Xs) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        focusedBorderColor = palette.brand,
        unfocusedBorderColor = scheme.outlineVariant,
        cursorColor = palette.brand,
    )
    val selectedAccount = accounts.firstOrNull { it.account.id == accountId }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding()
            .padding(horizontal = LiquidSpace.PagePadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LiquidCard(Modifier.fillMaxWidth(), material = LiquidMaterial.Glass, size = LiquidSize.Md, isDark = isDark) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (accounts.isEmpty()) {
                    Text(
                        "还没有「贷款」类型的账户。请先到「银行卡」添加一个类型为「贷款」的账户（欠款余额填负数，如 -800000 表示还欠 80 万）。",
                        style = LiquidType.Body, color = scheme.error,
                    )
                } else {
                    Box {
                        OutlinedButton(onClick = { accountMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("关联账户：" + (selectedAccount?.account?.name ?: "请选择"))
                        }
                        DropdownMenu(accountMenu, { accountMenu = false }) {
                            accounts.forEach { row ->
                                DropdownMenuItem(
                                    text = { Text(row.account.name + "（" + row.account.currency + "）") },
                                    onClick = { accountId = row.account.id; accountMenu = false },
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(lender, { lender = it.take(32) }, Modifier.fillMaxWidth(),
                    label = { Text("贷款机构 / 事项（选填）") }, singleLine = true,
                    shape = fieldShape, colors = fieldColors, textStyle = LiquidType.Body)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("还款方式", style = LiquidType.Caption, color = scheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            RepaymentMode.EQUAL_PAYMENT to "等额本息",
                            RepaymentMode.EQUAL_PRINCIPAL to "等额本金",
                            RepaymentMode.FIXED to "固定月供",
                        ).forEach { (value, label) ->
                            FilterChip(
                                selected = mode == value,
                                onClick = { mode = value },
                                label = { Text(label, style = LiquidType.Caption) },
                            )
                        }
                    }
                }
                OutlinedTextField(principalText, { principalText = it },
                    label = { Text("贷款本金") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    shape = fieldShape, colors = fieldColors, textStyle = LiquidType.ListTitle.tabularNumbers())
                OutlinedTextField(rateText, { rateText = it },
                    label = { Text("年利率（%，如 4.9）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    shape = fieldShape, colors = fieldColors, textStyle = LiquidType.ListTitle.tabularNumbers())
                // LPR 参考（2026-12-21 中国人民银行发布，每月 20 日更新、节假日顺延）：
                // 点击一键填入后仍可手动修改——实际利率以贷款合同为准。
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "参考基准 · 2026年12月 LPR（每月20日更新）：",
                        style = LiquidType.Caption, color = scheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "1年期 3.0%" to "3.0",
                            "5年期以上 3.5%" to "3.5",
                        ).forEach { (label, value) ->
                            FilterChip(
                                selected = rateText == value,
                                onClick = { rateText = value },
                                label = { Text(label, style = LiquidType.Caption) },
                            )
                        }
                    }
                    Text(
                        "点击填入后可手动修改；实际执行利率以贷款合同 / 银行 App 为准。",
                        style = LiquidType.Caption, color = scheme.onSurfaceVariant.copy(alpha = 0.8f),
                    )
                }
                OutlinedTextField(periodsText, { periodsText = it.filter { c -> c in '0'..'9' }.take(3) },
                    label = { Text("总期数（月）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    shape = fieldShape, colors = fieldColors, textStyle = LiquidType.ListTitle.tabularNumbers())
                if (mode == RepaymentMode.FIXED) {
                    OutlinedTextField(monthlyText, { monthlyText = it },
                        label = { Text("每期月供") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                        shape = fieldShape, colors = fieldColors, textStyle = LiquidType.ListTitle.tabularNumbers())
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(firstDate)),
                        onValueChange = {}, readOnly = true,
                        label = { Text("首期还款日") },
                        modifier = Modifier.weight(1f),
                        shape = fieldShape, colors = fieldColors, textStyle = LiquidType.ListTitle.tabularNumbers(),
                    )
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Default.DateRange, contentDescription = "选择日期")
                    }
                }
                OutlinedTextField(repaymentDayText, { repaymentDayText = it.filter { c -> c in '0'..'9' }.take(2) },
                    label = { Text("每月还款日（1–28）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    shape = fieldShape, colors = fieldColors, textStyle = LiquidType.ListTitle.tabularNumbers())
                OutlinedTextField(note, { note = it.take(64) }, Modifier.fillMaxWidth(),
                    label = { Text("备注（选填）") }, singleLine = true,
                    shape = fieldShape, colors = fieldColors, textStyle = LiquidType.Body)
            }
        }

        if (principal != null && periods != null && mode != RepaymentMode.FIXED) {
            val previewPlan = LoanPlan(
                accountId = accountId, principal = principal, annualRatePct = rate,
                totalPeriods = periods, firstPaymentDate = firstDate,
                repaymentDay = repaymentDay ?: 20, mode = mode, monthlyPayment = 0.0,
            )
            LiquidCard(Modifier.fillMaxWidth(), material = LiquidMaterial.Glass, size = LiquidSize.Sm, isDark = isDark) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("预计月供", style = LiquidType.Caption, color = scheme.onSurfaceVariant)
                    Text(
                        FormatMoney(LoanPlanCalculator.effectiveMonthlyPayment(previewPlan)),
                        style = LiquidType.DisplayM.tabularNumbers(), color = palette.brand,
                    )
                    Text(
                        "剩余总利息约 ${FormatMoney(LoanPlanCalculator.remainingTotalInterest(previewPlan))}",
                        style = LiquidType.Caption.tabularNumbers(), color = scheme.onSurfaceVariant,
                    )
                }
            }
        }

        error?.let { Text(it, color = scheme.error, style = LiquidType.Body) }
        val editorScope = rememberCoroutineScope()
        Button(
            enabled = canSave,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            onClick = {
                editorScope.launch {
                    onSave(
                    (original ?: LoanPlan(accountId = accountId, principal = 0.0, annualRatePct = 0.0,
                        totalPeriods = 1, firstPaymentDate = firstDate, repaymentDay = repaymentDay!!)).copy(
                        accountId = accountId,
                        lender = lender.trim(),
                        principal = checkNotNull(principal),
                        annualRatePct = rate,
                        totalPeriods = checkNotNull(periods),
                        firstPaymentDate = firstDate,
                        repaymentDay = checkNotNull(repaymentDay),
                        mode = mode,
                        monthlyPayment = monthly ?: 0.0,
                        note = note.trim(),
                    )
                    )
                }
            },
        ) { Text(if (original == null) "创建计划" else "保存") }
    }

    if (showDatePicker) {
        val datePickerState = androidx.compose.material3.rememberDatePickerState(initialSelectedDateMillis = firstDate)
        AppleDatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            state = datePickerState,
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { firstDate = it }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun LoanRepayDialog(
    plan: LoanPlan,
    accounts: List<BankAccountBalance>,
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: (cashAccountId: Long, period: Int) -> Unit,
) {
    val period = plan.paidPeriods + 1
    val split = LoanPlanCalculator.splitForPeriod(plan, period)
    val loanAccount = accounts.firstOrNull { it.account.id == plan.accountId }
    val cashAccounts = accounts.filter {
        it.account.type == BankAccountType.DEBIT || it.account.type == BankAccountType.CREDIT
    }.filter { loanAccount == null || it.account.currency == loanAccount.account.currency }
    var cashAccountId by remember { mutableStateOf(cashAccounts.firstOrNull()?.account?.id ?: 0L) }
    var menu by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val selected = cashAccounts.firstOrNull { it.account.id == cashAccountId }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("记第 $period 期还贷") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (split == null) {
                    Text("该期无效或已结清", color = scheme.error)
                } else {
                    Text("本金（转账还入贷款账户）：" + FormatMoney(split.first))
                    Text("利息（记为支出）：" + FormatMoney(split.second))
                    Text(
                        "合计：" + FormatMoney(split.first + split.second),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                Box {
                    OutlinedButton(onClick = { menu = true }, enabled = cashAccounts.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                        Text("出账账户：" + (selected?.account?.name ?: "请选择"))
                    }
                    DropdownMenu(menu, { menu = false }) {
                        cashAccounts.forEach { row ->
                            DropdownMenuItem(
                                text = { Text(row.account.name) },
                                onClick = { cashAccountId = row.account.id; menu = false },
                            )
                        }
                    }
                }
                error?.let { Text(it, color = scheme.error) }
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("取消") } },
        confirmButton = {
            TextButton(
                enabled = !busy && split != null && cashAccountId != 0L,
                onClick = { onConfirm(cashAccountId, period) },
            ) { Text("确认还贷") }
        },
    )
}

/**
 * 提前还本弹窗：录入金额与方式（缩期 / 减供），实时预览新月供或新期数，
 * 确认后生成「提前还本」转账并更新计划。
 */
@Composable
private fun LoanPrepayDialog(
    plan: LoanPlan,
    accounts: List<BankAccountBalance>,
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: (cashAccountId: Long, amount: Double, shortenPeriods: Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val loanAccount = accounts.firstOrNull { it.account.id == plan.accountId }
    val cashAccounts = accounts.filter {
        it.account.type == BankAccountType.DEBIT || it.account.type == BankAccountType.CREDIT
    }.filter { loanAccount == null || it.account.currency == loanAccount.account.currency }
    var cashAccountId by remember { mutableStateOf(cashAccounts.firstOrNull()?.account?.id ?: 0L) }
    var menu by remember { mutableStateOf(false) }
    var amountText by remember { mutableStateOf("") }
    var shortenPeriods by remember { mutableStateOf(true) }
    val selected = cashAccounts.firstOrNull { it.account.id == cashAccountId }
    val amount = amountText.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
    val remain = LoanPlanCalculator.remainingPrincipal(plan)
    val currentMonthly = LoanPlanCalculator.effectiveMonthlyPayment(plan)

    // 预览：缩期 = 反解新期数；减供 = 期数不变重算月供
    val preview = remember(amount, shortenPeriods) {
        if (amount == null || amount <= 0) null
        else if (amount >= remain) "一次性结清剩余本金 ${FormatMoney(remain)}"
        else {
            val newRemain = ((remain - amount) * 100).roundToLong() / 100.0
            if (plan.mode != RepaymentMode.EQUAL_PAYMENT) {
                "等额本金/固定月供模式：剩余本金变为 ${FormatMoney(newRemain)}，后续每期本金随之减少"
            } else if (shortenPeriods) {
                val n = LoanPlanCalculator.solvePeriodsForMonthly(newRemain, plan.annualRatePct, currentMonthly)
                if (n == null) "月供不足以缩期，请改选「减少月供」"
                else "月供不变 ${FormatMoney(currentMonthly)}，剩余期数缩短为 $n 期"
            } else {
                val remainPeriods = plan.totalPeriods - plan.paidPeriods
                val newMonthly = LoanPlanCalculator.monthlyAfterPrepay(newRemain, plan.annualRatePct, remainPeriods)
                "期数不变（剩余 $remainPeriods 期），月供降为 ${FormatMoney(newMonthly)}"
            }
        }
    }
    val canConfirm = !busy && amount != null && amount > 0 && cashAccountId != 0L &&
        preview != null && !preview.startsWith("月供不足")

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("提前还款") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "当前剩余本金 ${FormatMoney(remain)} · 月供 ${FormatMoney(currentMonthly)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("提前还本金额") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = shortenPeriods,
                        onClick = { shortenPeriods = true },
                        label = { Text("月供不变·缩期") },
                    )
                    FilterChip(
                        selected = !shortenPeriods,
                        onClick = { shortenPeriods = false },
                        label = { Text("期数不变·减月供") },
                    )
                }
                preview?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.onSurface)
                }
                Box {
                    OutlinedButton(
                        onClick = { menu = true },
                        enabled = cashAccounts.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("出账账户：" + (selected?.account?.name ?: "请选择"))
                    }
                    DropdownMenu(menu, { menu = false }) {
                        cashAccounts.forEach { row ->
                            DropdownMenuItem(
                                text = { Text(row.account.name) },
                                onClick = { cashAccountId = row.account.id; menu = false },
                            )
                        }
                    }
                }
                error?.let { Text(it, color = scheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("取消") } },
        confirmButton = {
            TextButton(
                enabled = canConfirm,
                onClick = { onConfirm(cashAccountId, checkNotNull(amount), shortenPeriods) },
            ) { Text("确认提前还款") }
        },
    )
}
