package com.superxyline.focustally.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.superxyline.focustally.data.TransactionType
import com.superxyline.focustally.ui.theme.LiquidType

/** 常用备注预设：文字 + 建议归入的分类。 */
internal data class CommonNotePreset(val text: String, val category: String)

/**
 * 常用备注：既包含用户最近手动输入过的备注，也包含内置的高频备注（吃饭、充话费、加油等）。
 * 内置预设按当前分类/收支类型动态匹配，点击后自动填入备注与分类。
 */
internal object CommonNotePresets {
    private val expenseGeneral = listOf(
        CommonNotePreset("吃饭", "餐饮"),
        CommonNotePreset("外卖", "餐饮"),
        CommonNotePreset("买菜", "餐饮"),
        CommonNotePreset("奶茶", "餐饮"),
        CommonNotePreset("充话费", "通讯"),
        CommonNotePreset("加油", "交通"),
        CommonNotePreset("打车", "交通"),
        CommonNotePreset("超市", "购物"),
        CommonNotePreset("房租", "居住"),
        CommonNotePreset("水电费", "水电煤"),
        CommonNotePreset("买药", "医疗"),
        CommonNotePreset("看电影", "娱乐"),
    )

    private val incomeGeneral = listOf(
        CommonNotePreset("工资", "工资"),
        CommonNotePreset("奖金", "奖金"),
        CommonNotePreset("兼职", "兼职"),
        CommonNotePreset("理财收益", "理财"),
        CommonNotePreset("报销", "报销"),
        CommonNotePreset("红包", "红包"),
        CommonNotePreset("退款", "退款"),
        CommonNotePreset("收礼金", "人情收入"),
    )

    private val byCategory: Map<String, List<CommonNotePreset>> = mapOf(
        "餐饮" to listOf(
            CommonNotePreset("吃饭", "餐饮"), CommonNotePreset("外卖", "餐饮"),
            CommonNotePreset("买菜", "餐饮"), CommonNotePreset("早餐", "餐饮"),
            CommonNotePreset("午餐", "餐饮"), CommonNotePreset("晚餐", "餐饮"),
            CommonNotePreset("奶茶", "餐饮"), CommonNotePreset("咖啡", "餐饮"),
            CommonNotePreset("聚餐", "餐饮"), CommonNotePreset("零食", "餐饮"),
        ),
        "交通" to listOf(
            CommonNotePreset("加油", "交通"), CommonNotePreset("打车", "交通"),
            CommonNotePreset("公交地铁", "交通"), CommonNotePreset("停车费", "交通"),
            CommonNotePreset("洗车", "交通"), CommonNotePreset("高速费", "交通"),
            CommonNotePreset("保养", "交通"),
        ),
        "购物" to listOf(
            CommonNotePreset("超市", "购物"), CommonNotePreset("网购", "购物"),
            CommonNotePreset("买衣服", "购物"), CommonNotePreset("日用品", "购物"),
            CommonNotePreset("买鞋", "购物"),
        ),
        "日用" to listOf(
            CommonNotePreset("超市", "日用"), CommonNotePreset("日用品", "日用"),
            CommonNotePreset("纸巾", "日用"), CommonNotePreset("洗衣液", "日用"),
            CommonNotePreset("清洁用品", "日用"),
        ),
        "服饰" to listOf(
            CommonNotePreset("买衣服", "服饰"), CommonNotePreset("买鞋", "服饰"),
            CommonNotePreset("帽子", "服饰"), CommonNotePreset("包包", "服饰"),
        ),
        "居住" to listOf(
            CommonNotePreset("房租", "居住"), CommonNotePreset("物业费", "居住"),
            CommonNotePreset("装修", "居住"), CommonNotePreset("家具", "居住"),
        ),
        "水电煤" to listOf(
            CommonNotePreset("水费", "水电煤"), CommonNotePreset("电费", "水电煤"),
            CommonNotePreset("燃气费", "水电煤"), CommonNotePreset("暖气费", "水电煤"),
        ),
        "通讯" to listOf(
            CommonNotePreset("充话费", "通讯"), CommonNotePreset("交宽带", "通讯"),
            CommonNotePreset("流量包", "通讯"),
        ),
        "娱乐" to listOf(
            CommonNotePreset("看电影", "娱乐"), CommonNotePreset("游戏充值", "娱乐"),
            CommonNotePreset("KTV", "娱乐"), CommonNotePreset("会员续费", "娱乐"),
        ),
        "旅行" to listOf(
            CommonNotePreset("酒店", "旅行"), CommonNotePreset("机票", "旅行"),
            CommonNotePreset("门票", "旅行"), CommonNotePreset("民宿", "旅行"),
        ),
        "医疗" to listOf(
            CommonNotePreset("买药", "医疗"), CommonNotePreset("看病", "医疗"),
            CommonNotePreset("体检", "医疗"), CommonNotePreset("挂号", "医疗"),
        ),
        "教育" to listOf(
            CommonNotePreset("学费", "教育"), CommonNotePreset("买书", "教育"),
            CommonNotePreset("培训", "教育"), CommonNotePreset("考试", "教育"),
        ),
        "运动" to listOf(
            CommonNotePreset("健身", "运动"), CommonNotePreset("游泳", "运动"),
            CommonNotePreset("球馆", "运动"), CommonNotePreset("运动装备", "运动"),
        ),
        "美容" to listOf(
            CommonNotePreset("理发", "美容"), CommonNotePreset("护肤", "美容"),
            CommonNotePreset("美甲", "美容"), CommonNotePreset("化妆品", "美容"),
        ),
        "宠物" to listOf(
            CommonNotePreset("猫粮", "宠物"), CommonNotePreset("狗粮", "宠物"),
            CommonNotePreset("宠物用品", "宠物"), CommonNotePreset("宠物医院", "宠物"),
        ),
        "数码" to listOf(
            CommonNotePreset("手机", "数码"), CommonNotePreset("电脑", "数码"),
            CommonNotePreset("耳机", "数码"), CommonNotePreset("相机", "数码"),
        ),
        "保险" to listOf(
            CommonNotePreset("保险费", "保险"), CommonNotePreset("车险", "保险"),
            CommonNotePreset("医疗险", "保险"),
        ),
        "育儿" to listOf(
            CommonNotePreset("奶粉", "育儿"), CommonNotePreset("尿不湿", "育儿"),
            CommonNotePreset("玩具", "育儿"), CommonNotePreset("早教", "育儿"),
        ),
        "会员订阅" to listOf(
            CommonNotePreset("视频会员", "会员订阅"), CommonNotePreset("音乐会员", "会员订阅"),
            CommonNotePreset("云盘会员", "会员订阅"),
        ),
        "人情支出" to listOf(
            CommonNotePreset("份子钱", "人情支出"), CommonNotePreset("随礼", "人情支出"),
            CommonNotePreset("送礼", "人情支出"), CommonNotePreset("红包", "人情支出"),
        ),
        "其他" to listOf(CommonNotePreset("其他", "其他")),
        // 收入分类
        "工资" to listOf(CommonNotePreset("工资", "工资"), CommonNotePreset("月薪", "工资")),
        "奖金" to listOf(CommonNotePreset("奖金", "奖金"), CommonNotePreset("年终奖", "奖金")),
        "兼职" to listOf(CommonNotePreset("兼职", "兼职"), CommonNotePreset("外快", "兼职")),
        "理财" to listOf(
            CommonNotePreset("理财收益", "理财"), CommonNotePreset("分红", "理财"),
            CommonNotePreset("利息", "理财"),
        ),
        "报销" to listOf(CommonNotePreset("报销", "报销")),
        "红包" to listOf(CommonNotePreset("红包", "红包")),
        "退款" to listOf(CommonNotePreset("退款", "退款")),
        "人情收入" to listOf(CommonNotePreset("收礼金", "人情收入"), CommonNotePreset("收红包", "人情收入")),
        // 还款/转账
        "信用卡还款" to listOf(
            CommonNotePreset("信用卡还款", "信用卡还款"), CommonNotePreset("还花呗", "信用卡还款"),
            CommonNotePreset("还白条", "信用卡还款"),
        ),
        "账户转账" to listOf(CommonNotePreset("转账", "账户转账")),
    )

    private val allPresets: List<CommonNotePreset> =
        (expenseGeneral + incomeGeneral + byCategory.values.flatten()).distinctBy { it.text + "|" + it.category }

    fun presetsFor(category: String, type: TransactionType): List<CommonNotePreset> {
        val key = category.trim()
        if (key.isNotEmpty()) {
            byCategory[key]?.let { return it }
        }
        return when (type) {
            TransactionType.INCOME -> incomeGeneral
            TransactionType.EXPENSE -> expenseGeneral
            TransactionType.LEND, TransactionType.BORROW -> expenseGeneral
            TransactionType.REPAYMENT, TransactionType.TRANSFER -> expenseGeneral
        }
    }

    /** 根据备注文字匹配当前可用分类；找不到或不匹配当前类型时返回 null。 */
    fun categoryFor(note: String, allowedCategories: List<String>): String? =
        allPresets.firstOrNull { it.text == note && it.category in allowedCategories }?.category
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CommonNotesSection(
    recentNotes: List<String>,
    category: String,
    type: TransactionType,
    onPick: (String) -> Unit,
    onClearRecent: (() -> Unit)? = null,
) {
    val presetNotes = CommonNotePresets.presetsFor(category, type)
    val displayedNotes = (recentNotes + presetNotes.map { it.text }).distinct().take(14)
    if (displayedNotes.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "常用备注",
                style = LiquidType.Caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (onClearRecent != null && recentNotes.isNotEmpty()) {
                IconButton(
                    onClick = onClearRecent,
                    modifier = Modifier.size(24.dp),
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "清空最近备注",
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            displayedNotes.forEach { label ->
                SuggestionChip(
                    onClick = { onPick(label) },
                    label = { Text(label, style = MaterialTheme.typography.bodySmall) },
                    shape = RoundedCornerShape(10.dp),
                    border = null,
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
    }
}
