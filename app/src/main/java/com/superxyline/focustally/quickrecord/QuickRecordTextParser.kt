package com.superxyline.focustally.quickrecord

/** 从当前页面文本中解析出的付款草稿，仅保存在本机且不保存页面原文。 */
data class QuickRecordDraft(
    val amount: Double,
    val isIncome: Boolean,
    val merchant: String,
    val category: String,
    val occurredAt: Long?,
)

/**
 * 支付/账单页面的屏幕文本解析器（纯 Kotlin，可在 JVM 单测中验证）。
 *
 * 输入为无障碍服务按界面顺序采集到的可见文本列表；输出尽量准确的金额、收/支、商户、
 * 分类与时间。原则是宁可解析失败让用户手填，也不要把优惠、余额或订单号当金额。
 */
object QuickRecordTextParser {

    private val successSignals = listOf(
        "支付成功", "付款成功", "交易成功", "支付完成", "付款完成", "已支付", "已付款",
        "成功支付", "成功付款", "扣款成功", "扣款完成", "缴费成功", "充值成功", "转账成功",
        "收款成功", "已到账", "收款到账", "收款入账", "到账成功", "消费成功",
    )
    private val negativeStates = listOf(
        "支付失败", "付款失败", "交易失败", "交易关闭", "已取消", "待支付", "待付款",
        "等待支付", "等待付款", "未支付", "未付款", "支付超时", "订单关闭", "退款中",
    )
    private val incomeSignals = listOf(
        "收款成功", "已到账", "收款到账", "收款入账", "到账成功", "收到转账", "向你转账",
        "向你付款", "收到红包", "入账成功", "收款通知",
    )
    /** 最高优先级：页面同时出现“付款金额”与“实付”时，以实际支付金额为准。 */
    private val topAmountLabels = listOf(
        "实际支付", "实际付款", "实付金额", "实付",
    )
    private val strongAmountLabels = listOf(
        "付款金额", "支付金额", "交易金额",
        "订单金额", "应付金额", "实收金额", "收款金额", "到账金额", "转账金额", "消费金额",
        "扣款金额", "支付总额", "付款总额", "订单总额", "合计", "总计", "共计",
    )
    private val weakAmountLabels = listOf(
        "金额", "支付", "付款", "消费", "收款", "到账", "转账", "扣款", "实收",
    )
    private val excludedAmountLabels = listOf(
        "优惠", "立减", "减免", "折扣", "红包", "余额", "积分", "原价", "节省", "返现",
        "抵扣", "手续费", "服务费", "已省", "共减", "代金券", "满减", "券",
    )
    private val merchantLabels = listOf(
        "商户全称", "商户名称", "收款方名称", "收款方", "收款人", "收款商户", "交易对象",
        "交易对方", "付款给", "转账给", "对方账户", "对方户名", "对方", "商户", "商品说明",
        "商品名称", "订单标题", "商品", "门店",
    )
    private val ignoredMerchantWords = setOf(
        "支付成功", "付款成功", "交易成功", "支付完成", "付款完成", "完成", "返回", "首页",
        "我的", "账单", "交易详情", "账单详情", "支付方式", "零钱", "余额", "银行卡", "信用卡",
        "储蓄卡", "查看账单", "常见问题", "对此订单有疑问", "商家服务", "更多", "详情", "全部",
        "微信支付", "支付宝", "云闪付", "立即支付", "确认付款", "收付款", "扫一扫", "收款",
        "付款", "消费", "收入", "支出", "金额", "时间", "订单号", "交易单号", "商户单号",
        "手续费", "优惠", "合计", "总计", "备注", "分类", "标签", "选择支付方式", "请输入金额",
        "搜索", "取消", "确定", "交易记录", "账单分类", "当前状态", "支付时间", "付款时间",
        "商品详情", "订单详情", "交易时间", "支付金额", "付款金额", "实付金额", "实付",
    )

    private val moneyRegex = Regex(
        """(?:[¥￥]\s*|RMB\s*|CNY\s*)(-?\d[\d,]*(?:\.\d{1,2})?)|(-?\d[\d,]*(?:\.\d{1,2})?)\s*元"""
    )
    private val plainNumberRegex = Regex("""^\d[\d,]*(?:\.\d{1,2})?$""")
    private val labeledPlainNumberRegex = Regex(
        """^\s*(实际支付|实际付款|实付金额|实付|付款金额|支付金额|交易金额|订单金额|应付金额|实收金额|收款金额|到账金额|转账金额|消费金额|扣款金额|合计|总计|共计)[\s:：]*(\d[\d,]*(?:\.\d{1,2})?)\s*$"""
    )
    private val dateTimeRegex = Regex(
        """(\d{4})[-/.年](\d{1,2})[-/.月](\d{1,2})日?(?:[ T]+(\d{1,2}):(\d{2})(?::(\d{2}))?)?"""
    )
    private val todayTimeRegex = Regex("""(?:今天|今日)\s*(\d{1,2}):(\d{2})""")
    private val yesterdayTimeRegex = Regex("""(?:昨天|昨日)\s*(\d{1,2}):(\d{2})""")

    private data class Candidate(val amount: Double, val score: Int, val index: Int)

    fun parse(rawLines: List<String>, now: Long = System.currentTimeMillis()): QuickRecordDraft? {
        val lines = normalize(rawLines)
        if (lines.isEmpty()) return null
        val joined = lines.joinToString("\n")

        val hasSuccess = successSignals.any { joined.contains(it) }
        if (!hasSuccess && negativeStates.any { joined.contains(it) }) return null

        val hasMerchantLabel = merchantLabels.any { joined.contains(it) }
        val amountCandidate = extractAmount(lines) ?: return null
        // 有成功语义，或同时出现“金额字段 + 商户字段”的账单详情页才认为是付款记录。
        if (!hasSuccess && !(hasMerchantLabel && hasExplicitAmountLabel(lines))) return null

        val isIncome = detectIncome(joined)
        val merchant = extractMerchant(lines, joined)
        val category = inferCategory(lines.joinToString(" ") { it } + " " + merchant)
        val occurredAt = extractTime(joined, now)

        return QuickRecordDraft(
            amount = amountCandidate,
            isIncome = isIncome,
            merchant = merchant,
            category = category,
            occurredAt = occurredAt,
        )
    }

    private fun normalize(raw: List<String>): List<String> {
        val result = ArrayList<String>(raw.size)
        for (line in raw) {
            val cleaned = line.replace('\u00a0', ' ').replace('\u3000', ' ')
                .replace(Regex("\\s+"), " ").trim().take(80)
            if (cleaned.isEmpty()) continue
            if (result.lastOrNull() == cleaned) continue
            result += cleaned
            if (result.size >= 300) break
        }
        return result
    }

    private fun hasExplicitAmountLabel(lines: List<String>): Boolean =
        lines.any { line -> strongAmountLabels.any { line.contains(it) } }

    private fun detectIncome(text: String): Boolean {
        val hasIncome = incomeSignals.any { text.contains(it) }
        if (!hasIncome) return false
        val hasExpenseSuccess = listOf(
            "支付成功", "付款成功", "已支付", "已付款", "成功支付", "成功付款", "扣款成功", "消费成功",
        ).any { text.contains(it) }
        return !hasExpenseSuccess
    }

    private fun extractAmount(lines: List<String>): Double? {
        val candidates = ArrayList<Candidate>()
        lines.forEachIndexed { index, line ->
            for (match in moneyRegex.findAll(line)) {
                val raw = match.groupValues.drop(1).firstOrNull { it.isNotEmpty() } ?: continue
                val amount = raw.replace(",", "").toDoubleOrNull() ?: continue
                if (!amount.isFinite() || amount <= 0.0) continue
                val prefix = line.substring(0, match.range.first)
                if (isExcludedContext(prefix)) continue
                val label = nearestLabel(prefix, lines, index)
                val score = scoreFor(label, prefix, match.value.contains("元"))
                candidates += Candidate(amount, score, index)
            }
            // 标签与无币种符号数字在同一行：如“付款金额 25.00”
            labeledPlainNumberRegex.find(line)?.let { match ->
                val label = match.groupValues[1]
                val amount = match.groupValues[2].replace(",", "").toDoubleOrNull()
                if (amount != null && amount > 0.0) {
                    candidates += Candidate(amount, if (label in topAmountLabels) 130 else 100, index)
                }
            }
            // 字段名与数值分两行展示：标签行下方紧跟纯数字
            if (plainNumberRegex.matches(line)) {
                val amount = line.replace(",", "").toDoubleOrNull() ?: return@forEachIndexed
                if (amount > 0.0) {
                    val labelLine = lines.getOrNull(index - 1).orEmpty()
                    val topLabel = topAmountLabels.any { labelLine.contains(it) }
                    val strongLabel = strongAmountLabels.any { labelLine.contains(it) }
                    if (topLabel || strongLabel) {
                        if (!isExcludedContext(labelLine)) {
                            candidates += Candidate(amount, if (topLabel) 130 else 100, index)
                        }
                    }
                }
            }
        }
        if (candidates.isEmpty()) return null
        val maxScore = candidates.maxOf { it.score }
        val top = candidates.filter { it.score == maxScore }
        val distinct = top.map { it.amount }.distinct()
        // 同优先级出现多个不同金额视为歧义，放弃自动预填。
        if (distinct.size > 1) return null
        return distinct.single()
    }

    private fun isExcludedContext(context: String): Boolean {
        val tail = context.takeLast(14)
        return excludedAmountLabels.any { tail.contains(it) }
    }

    private fun nearestLabel(prefix: String, lines: List<String>, index: Int): String {
        val trimmedPrefix = prefix.trim().trimEnd(':', '：', ' ')
        if (trimmedPrefix.isNotEmpty()) {
            val inline = topAmountLabels.firstOrNull { trimmedPrefix.contains(it) }
                ?: strongAmountLabels.firstOrNull { trimmedPrefix.contains(it) }
                ?: weakAmountLabels.firstOrNull { trimmedPrefix.contains(it) }
            if (inline != null) return inline
            // 同一行前面是商户名等文本，不把它当标签，继续看上一行
        }
        val prev = lines.getOrNull(index - 1)?.trim().orEmpty().trimEnd(':', '：', ' ')
        if (prev.isNotEmpty()) {
            topAmountLabels.firstOrNull { prev.contains(it) }?.let { return it }
            strongAmountLabels.firstOrNull { prev.contains(it) }?.let { return it }
            // 弱标签必须独立成行或作为行尾短语，避免把“支付成功”等状态文案误当金额标签
            weakAmountLabels.firstOrNull { label ->
                prev == label || prev.endsWith(label) && prev.length <= label.length + 4
            }?.let { return it }
        }
        return ""
    }

    private fun scoreFor(label: String, prefix: String, hasYuanSuffix: Boolean): Int {
        if (label in topAmountLabels) return 130
        if (topAmountLabels.any { prefix.contains(it) }) return 130
        if (label in strongAmountLabels) return 100
        if (strongAmountLabels.any { prefix.contains(it) }) return 100
        if (label in weakAmountLabels) return 60
        if (weakAmountLabels.any { prefix.contains(it) }) return 50
        return if (hasYuanSuffix) 30 else 20
    }

    private fun extractMerchant(lines: List<String>, joined: String): String {
        for (label in merchantLabels) {
            lines.forEachIndexed { index, line ->
                if (!line.contains(label)) return@forEachIndexed
                val inline = line.substringAfter(label).trim().trimStart(':', '：', ' ').trim()
                if (isUsableMerchant(inline)) return inline.take(30)
                val next = lines.getOrNull(index + 1)?.trim().orEmpty()
                if (isUsableMerchant(next)) return next.take(30)
            }
        }
        // 兜底：在页面里寻找最像商户名的一行（排除常见按钮、状态、金额、时间与长数字）
        val fallback = lines.filter { line ->
            val t = line.trim()
            t.length in 2..24 &&
                isUsableMerchant(t) &&
                !t.any { it.isDigit() } &&
                !t.contains("¥") && !t.contains("￥") && !t.contains("元") &&
                dateTimeRegex.find(t) == null &&
                !t.contains("订单号") && !t.contains("单号")
        }
        return fallback.firstOrNull()?.trim()?.take(30).orEmpty()
    }

    private fun isUsableMerchant(text: String): Boolean {
        val t = text.trim().trim('>', '›', ' ', ':').trim()
        if (t.isEmpty() || t.length > 40) return false
        if (t in ignoredMerchantWords) return false
        if (ignoredMerchantWords.any { t == it }) return false
        if (successSignals.any { t.contains(it) }) return false
        if (negativeStates.any { t.contains(it) }) return false
        if (moneyRegex.containsMatchIn(t)) return false
        if (plainNumberRegex.matches(t)) return false
        if (dateTimeRegex.containsMatchIn(t)) return false
        if (t.matches(Regex("""[\d\s:：./\-]+"""))) return false
        // 纯按钮/说明性短句过滤
        if (t.startsWith("查看") || t.startsWith("更多") || t.contains("常见问题")) return false
        return true
    }

    private fun extractTime(text: String, now: Long): Long? {
        dateTimeRegex.find(text)?.let { m ->
            val year = m.groupValues[1].toIntOrNull() ?: return@let
            val month = m.groupValues[2].toIntOrNull() ?: return@let
            val day = m.groupValues[3].toIntOrNull() ?: return@let
            if (year !in 2000..2100 || month !in 1..12 || day !in 1..31) return@let
            val hour = m.groupValues[4].toIntOrNull() ?: 12
            val minute = m.groupValues[5].toIntOrNull() ?: 0
            val second = m.groupValues[6].toIntOrNull() ?: 0
            if (hour !in 0..23 || minute !in 0..59 || second !in 0..59) return@let
            val cal = java.util.Calendar.getInstance().apply {
                clear()
                set(year, month - 1, day, hour, minute, second)
            }
            return cal.timeInMillis
        }
        val cal = java.util.Calendar.getInstance().apply {
            timeInMillis = now
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        todayTimeRegex.find(text)?.let { m ->
            val hour = m.groupValues[1].toIntOrNull() ?: return@let
            val minute = m.groupValues[2].toIntOrNull() ?: return@let
            if (hour in 0..23 && minute in 0..59) {
                cal.set(java.util.Calendar.HOUR_OF_DAY, hour)
                cal.set(java.util.Calendar.MINUTE, minute)
                return cal.timeInMillis
            }
        }
        yesterdayTimeRegex.find(text)?.let { m ->
            val hour = m.groupValues[1].toIntOrNull() ?: return@let
            val minute = m.groupValues[2].toIntOrNull() ?: return@let
            if (hour in 0..23 && minute in 0..59) {
                cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
                cal.set(java.util.Calendar.HOUR_OF_DAY, hour)
                cal.set(java.util.Calendar.MINUTE, minute)
                return cal.timeInMillis
            }
        }
        return null
    }

    /** 按商户/备注文本猜分类，类别名需与默认分类保持一致。 */
    fun inferCategory(text: String): String {
        fun hit(vararg words: String) = words.any { text.contains(it, ignoreCase = true) }
        return when {
            hit("餐饮", "美食", "外卖", "饿了么", "美团", "餐厅", "咖啡", "奶茶", "肯德基", "麦当劳", "星巴克", "瑞幸", "茶", "食堂", "火锅", "烧烤", "饭店", "餐") -> "餐饮"
            hit("交通", "公交", "地铁", "滴滴", "出租", "加油", "高铁", "机票", "12306", "哈啰", "单车", "骑行", "停车", "高速", "过路费", "打车") -> "交通"
            hit("服饰", "衣服", "鞋", "帽", "优衣库", "耐克", "阿迪", "服装") -> "服饰"
            hit("日用", "便利店", "洗护", "纸巾", "清洁", "洗衣") -> "日用"
            hit("超市", "购物", "商场", "淘宝", "京东", "拼多多", "天猫", "唯品会", "沃尔玛", "盒马") -> "购物"
            hit("房租", "租房", "物业", "装修", "家具", "居住") -> "居住"
            hit("水费", "电费", "燃气", "煤气", "国家电网", "自来水", "供暖", "水电") -> "水电煤"
            hit("话费", "流量", "宽带", "中国移动", "中国联通", "中国电信", "通讯") -> "通讯"
            hit("会员", "订阅", "续费", "VIP", "大会员") -> "会员订阅"
            hit("娱乐", "电影", "游戏", "KTV", "视频", "音乐", "网易云", "腾讯视频", "爱奇艺", "B站", "直播") -> "娱乐"
            hit("酒店", "民宿", "旅游", "门票", "景点", "携程", "飞猪", "去哪儿", "旅行") -> "旅行"
            hit("医院", "药店", "药房", "医疗", "挂号", "体检", "诊所", "买药") -> "医疗"
            hit("学费", "培训", "课程", "书店", "考试", "教育", "书本") -> "教育"
            hit("健身", "运动", "瑜伽", "游泳", "球馆", "跑步") -> "运动"
            hit("美容", "理发", "美甲", "护肤", "化妆", "美发") -> "美容"
            hit("宠物", "猫粮", "狗粮", "猫砂", "宠物医院") -> "宠物"
            hit("数码", "手机", "电脑", "耳机", "相机", "电子") -> "数码"
            hit("保险") -> "保险"
            hit("育儿", "奶粉", "尿不湿", "玩具", "母婴") -> "育儿"
            hit("人情", "礼金", "份子钱", "婚礼", "随礼") -> "人情支出"
            hit("工资", "薪水", "奖金", "分红", "报销", "退款", "红包") -> "其他"
            else -> "其他"
        }
    }
}
