@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.superxyline.focustally.quickrecord

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.core.view.WindowCompat
import com.superxyline.focustally.data.BankAccountType
import com.superxyline.focustally.data.Category
import com.superxyline.focustally.data.BankAccountBalance
import com.superxyline.focustally.data.Transaction
import com.superxyline.focustally.data.TransactionType
import com.superxyline.focustally.data.repository.LedgerRepositories
import com.superxyline.focustally.ui.TransactionViewModel
import com.superxyline.focustally.ui.TransactionViewModelFactory
import com.superxyline.focustally.ui.theme.Space
import com.superxyline.focustally.ui.theme.TallyTheme
import com.superxyline.focustally.util.ThemeManager
import com.superxyline.focustally.util.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 通知栏快捷开关点按后展示的底部快捷记账弹窗（透明底 Activity）。 */
class QuickRecordActivity : ComponentActivity() {

    private val repos by lazy { LedgerRepositories.get(this) }
    private val themeManager by lazy { ThemeManager(this) }
    private val viewModel: TransactionViewModel by viewModels {
        TransactionViewModelFactory(
            repos.transactions,
            repos.categories,
            repos.currencyAssets,
            repos.album,
            repos.keywordCategories,
            repos.assets,
            repos.loanPlans,
            themeManager
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val snapshot = QuickRecordStore.loadFresh(this)
        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            val customPrimaryColorHex by viewModel.customPrimaryColorHex.collectAsState()
            val darkTheme = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.AUTO -> isSystemInDarkTheme()
            }
            TallyTheme(darkTheme = darkTheme, customPrimaryColorHex = customPrimaryColorHex) {
                QuickRecordSheet(
                    viewModel = viewModel,
                    snapshot = snapshot,
                    onFinished = { finish() }
                )
            }
        }
    }
}

@Composable
private fun QuickRecordSheet(
    viewModel: TransactionViewModel,
    snapshot: QuickRecordSnapshot?,
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val allCategories by viewModel.allCategories.collectAsState()
    val bankAccounts by viewModel.bankAccounts.collectAsState()
    val allAssets by viewModel.allAssets.collectAsState()

    var type by remember(snapshot) {
        mutableStateOf(if (snapshot?.isIncome == true) TransactionType.INCOME else TransactionType.EXPENSE)
    }
    var amountText by remember(snapshot) {
        mutableStateOf(snapshot?.amount?.let { formatQuickAmount(it) } ?: "")
    }
    var note by remember(snapshot) { mutableStateOf(snapshot?.merchant.orEmpty()) }
    var category by remember(snapshot) {
        mutableStateOf(snapshot?.category?.takeIf { it.isNotBlank() } ?: "其他")
    }
    var accountId by remember(snapshot) { mutableStateOf<Long?>(null) }
    var accountMenuExpanded by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var accessibilityEnabled by remember { mutableStateOf(ScreenReadAccessibilityService.isEnabled(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityEnabled = ScreenReadAccessibilityService.isEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val categories: List<Category> = remember(allCategories, type, category) {
        val filtered = allCategories.filter { it.type == type }
        if (filtered.isNotEmpty()) filtered else listOf(Category(name = category, icon = "📦", type = type))
    }
    LaunchedEffect(categories, type) {
        if (categories.none { it.name == category }) {
            category = categories.firstOrNull { it.name == "其他" }?.name ?: categories.firstOrNull()?.name.orEmpty()
        }
    }

    val selectedAccount: BankAccountBalance? = bankAccounts.firstOrNull { it.account.id == accountId }
    val currency = selectedAccount?.account?.currency ?: "CNY"
    val currencySymbol = allAssets.firstOrNull { it.code == currency }?.symbol?.takeIf { it.isNotBlank() } ?: "¥"
    val timeFormat = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    ModalBottomSheet(
        onDismissRequest = onFinished,
        sheetState = sheetState,
        windowInsets = WindowInsets(0, 0, 0, 0),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.PageHorizontal)
                .padding(bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "快捷记账",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val statusText = if (snapshot != null) {
                        "已读取 ${snapshot.sourceLabel} · ${timeFormat.format(Date(snapshot.capturedAt))}"
                    } else {
                        "未读取到当前页面付款记录，请手动填写"
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onFinished) {
                    Icon(Icons.Default.Close, contentDescription = "关闭")
                }
            }

            if (!accessibilityEnabled) {
                Text(
                    text = "开启屏幕读取权限后，点按快捷开关可自动读取支付页面的金额与商户。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }.onFailure {
                                Toast.makeText(context, "无法打开无障碍设置，请从系统设置中开启", Toast.LENGTH_LONG).show()
                            }
                        }
                        .padding(vertical = 6.dp),
                )
            }

            Spacer(Modifier.height(8.dp))

            // 支出 / 收入
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickTypeTab(
                    label = "支出",
                    selected = type == TransactionType.EXPENSE,
                    onClick = {
                        if (type != TransactionType.EXPENSE) {
                            type = TransactionType.EXPENSE
                        }
                    },
                )
                QuickTypeTab(
                    label = "收入",
                    selected = type == TransactionType.INCOME,
                    onClick = {
                        if (type != TransactionType.INCOME) {
                            type = TransactionType.INCOME
                        }
                    },
                )
            }

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    amountText = input.filter { it.isDigit() || it == '.' }.take(12)
                    error = null
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("金额") },
                leadingIcon = { Text(currencySymbol, style = MaterialTheme.typography.titleMedium) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(60) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("商户 / 备注") },
                singleLine = true,
            )

            Spacer(Modifier.height(12.dp))
            Text(
                text = "分类",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = category == cat.name,
                        onClick = { category = cat.name },
                        label = { Text("${cat.icon} ${cat.name}") },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "账户",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(12.dp))
                Box {
                    Text(
                        text = selectedAccount?.let { "${it.account.name} · ${it.account.currency}" } ?: "不关联账户",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable { accountMenuExpanded = true }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                    )
                    DropdownMenu(
                        expanded = accountMenuExpanded,
                        onDismissRequest = { accountMenuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("不关联账户") },
                            onClick = {
                                accountId = null
                                accountMenuExpanded = false
                            },
                        )
                        bankAccounts.forEach { row ->
                            val suffix = when (row.account.type) {
                                com.superxyline.focustally.data.BankAccountType.CREDIT -> "信用卡"
                                com.superxyline.focustally.data.BankAccountType.LOAN_OUT -> "借出"
                                com.superxyline.focustally.data.BankAccountType.LOAN_IN -> "借入"
                                com.superxyline.focustally.data.BankAccountType.LOAN -> "贷款"
                                else -> "储蓄卡"
                            }
                            DropdownMenuItem(
                                text = { Text("${row.account.name} · $suffix · ${row.account.currency}") },
                                onClick = {
                                    accountId = row.account.id
                                    accountMenuExpanded = false
                                },
                            )
                        }
                    }
                }
            }

            error?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(14.dp))
            Button(
                enabled = !saving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(25.dp),
                onClick = {
                    val amountDouble = amountText.trim().toDoubleOrNull()
                    if (amountDouble == null || amountDouble <= 0.0) {
                        error = "请输入有效金额"
                        return@Button
                    }
                    if (category.isBlank()) {
                        error = "请选择分类"
                        return@Button
                    }
                    saving = true
                    error = null
                    val savedNote = note.trim()
                    val transaction = Transaction(
                        amount = amountDouble,
                        category = category,
                        note = savedNote,
                        date = snapshot?.occurredAt ?: System.currentTimeMillis(),
                        type = type,
                        currency = currency,
                        bankAccountId = accountId,
                    )
                    scope.launch {
                        try {
                            viewModel.saveManualTransaction(transaction, editing = false)
                            if (savedNote.isNotBlank()) viewModel.addRecentNote(savedNote)
                            Toast.makeText(context, "已保存", Toast.LENGTH_SHORT).show()
                            onFinished()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: IllegalArgumentException) {
                            error = e.message ?: "支付账户无效"
                        } catch (_: Exception) {
                            error = "保存失败，请重试"
                        } finally {
                            saving = false
                        }
                    }
                },
            ) {
                Text(if (saving) "保存中…" else "保存")
            }
        }
    }
}

@Composable
private fun QuickTypeTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .background(bg, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 9.dp),
    ) {
        Text(
            text = label,
            color = fg,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

private fun formatQuickAmount(amount: Double): String = DecimalFormat("0.##").format(amount)
