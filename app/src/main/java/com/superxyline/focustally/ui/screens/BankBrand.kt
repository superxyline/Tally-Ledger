package com.superxyline.focustally.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.superxyline.focustally.R
import com.superxyline.focustally.data.BankAccount
import java.util.Locale

internal enum class BankBrand(val title: String, @DrawableRes val logo: Int, vararg val aliases: String) {
    ICBC("中国工商银行", R.drawable.bank_logo_icbc, "工商银行", "工行", "ICBC"),
    ABC("中国农业银行", R.drawable.bank_logo_abc, "农业银行", "农行", "ABC"),
    BOC("中国银行", R.drawable.bank_logo_boc, "中行", "BOC"),
    CCB("中国建设银行", R.drawable.bank_logo_ccb, "建设银行", "建行", "CCB"),
    CMB("招商银行", R.drawable.bank_logo_cmb, "招行", "CMB"),
    BOCOM("交通银行", R.drawable.bank_logo_bocom, "交行", "BOCOM"),
    PSBC("中国邮政储蓄银行", R.drawable.bank_logo_psbc, "邮政储蓄银行", "邮储银行", "邮政银行", "邮储", "PSBC"),
    SPDB("浦发银行", R.drawable.bank_logo_spdb, "浦发", "上海浦东发展银行", "浦东发展银行", "SPDB"),
    CGB("广发银行", R.drawable.bank_logo_cgb, "广发", "广东发展银行", "CGB"),
    CITIC("中信银行", R.drawable.bank_logo_citic, "中信", "CITIC"),
    CIB("兴业银行", R.drawable.bank_logo_cib, "兴业", "CIB"),
    CMBC("中国民生银行", R.drawable.bank_logo_cmbc, "民生银行", "民生", "CMBC"),
    HUAXIA("华夏银行", R.drawable.bank_logo_huaxia, "华夏", "HXB"),
    CEB("中国光大银行", R.drawable.bank_logo_ceb, "光大银行", "光大", "CEB"),
    BOHAI("渤海银行", R.drawable.bank_logo_bohai, "渤海", "CBHB"),
    PINGAN("平安银行", R.drawable.bank_logo_pingan, "平安", "PAB"),
    CZB("浙商银行", R.drawable.bank_logo_czb, "浙商", "CZB"),
    HFB("恒丰银行", R.drawable.bank_logo_hfb, "恒丰", "HFB"),
    NINGBO("宁波银行", R.drawable.bank_logo_ningbo, "宁波", "BONB"),
    JIANGSU("江苏银行", R.drawable.bank_logo_jiangsu, "江苏", "BOJS"),
    SHANGHAI("上海银行", R.drawable.bank_logo_shanghai, "上海", "BOS"),
    BEIJING("北京银行", R.drawable.bank_logo_beijing, "北京", "BOB"),
    NANJING("南京银行", R.drawable.bank_logo_nanjing, "南京", "NJCB"),
    HANGZHOU("杭州银行", R.drawable.bank_logo_hangzhou, "杭州", "HZCB"),
    HUISHANG("徽商银行", R.drawable.bank_logo_huishang, "徽商", "HSBANK"),
    CHENGDU("成都银行", R.drawable.bank_logo_chengdu, "成都", "BOCD"),
    CHANGSHA("长沙银行", R.drawable.bank_logo_changsha, "长沙", "BCS"),
    QINGDAO("青岛银行", R.drawable.bank_logo_qingdao, "青岛", "QCB"),
    CHONGQING("重庆银行", R.drawable.bank_logo_chongqing, "重庆", "CQBANK"),
    ZHONGYUAN("中原银行", R.drawable.bank_logo_zhongyuan, "中原", "ZYB"),
    SUZHOU("苏州银行", R.drawable.bank_logo_suzhou, "苏州", "SZCB"),
    CDB("国家开发银行", R.drawable.bank_logo_cdb, "国开行", "国开", "CDB"),
    EXIM("中国进出口银行", R.drawable.bank_logo_exim, "进出口银行", "进出口", "EXIM"),
    ADBC("中国农业发展银行", R.drawable.bank_logo_adbc, "农发行", "农业发展银行", "ADBC"),
    WEBANK("微众银行", R.drawable.bank_logo_webank, "微众", "WeBank"),
    MYBANK("网商银行", R.drawable.bank_logo_mybank, "网商", "MYbank"),
    ALIPAY("支付宝", R.drawable.bank_logo_alipay, "支付宝余额", "Alipay"),
    WECHAT("微信", R.drawable.bank_logo_wechat, "微信支付", "微信余额", "微信零钱", "WeChat Pay", "WeChat"),
    // 平台月付 / 信用支付产品
    HUABEI("花呗", R.drawable.bank_logo_huabei, "花呗分期", "支付宝花呗", "花呗月付"),
    WECHAT_FENFU("微信分付", R.drawable.bank_logo_fenfu, "分付", "微信月付"),
    JDBAITIAO("京东白条", R.drawable.bank_logo_baitiao, "白条", "京东月付", "京东金融白条"),
    DOUYIN("抖音月付", R.drawable.bank_logo_douyin, "抖音", "抖音支付", "DOUYIN"),
    MEITUAN("美团月付", R.drawable.bank_logo_meituan, "美团", "美团支付", "美团买单"),
    KUAISHOU("快手月付", R.drawable.bank_logo_kuaishou, "快手", "快手支付"),
    ;

    val searchTerms: List<String> = (listOf(title) + aliases).map(::normalizeBankName)
}

private fun normalizeBankName(value: String): String =
    value.filterNot(Char::isWhitespace).lowercase(Locale.ROOT)

internal fun bankBrandFor(account: BankAccount): BankBrand? {
    val name = normalizeBankName(account.name)
    // 花呗 is an Alipay product, so the account name wins even when the issuer was filled in as another bank.
    if (HUABEI_MARK in name) return BankBrand.HUABEI
    val issuer = normalizeBankName(account.bankName)
    val exactMatch = BankBrand.entries.firstOrNull { issuer in it.searchTerms }
    if (exactMatch != null || issuer.isNotEmpty()) return exactMatch
    // Older wallets may have a recognizable account name but no issuer field.
    return BankBrand.entries.firstOrNull { name in it.searchTerms }
}

private const val HUABEI_MARK = "花呗"

internal fun bankBrandSuggestions(query: String): List<BankBrand> {
    val key = normalizeBankName(query)
    if (key.isEmpty()) return BankBrand.entries.take(4)
    return BankBrand.entries.mapNotNull { brand ->
        val rank = when {
            key == brand.searchTerms.first() -> 0
            key in brand.searchTerms -> 1
            brand.searchTerms.any { it.startsWith(key) } -> 2
            brand.searchTerms.any { key in it } -> 3
            else -> return@mapNotNull null
        }
        brand to rank
    }.sortedBy { it.second }.take(4).map { it.first }
}

@Composable
internal fun BankBrandIcon(
    brand: BankBrand?,
    modifier: Modifier = Modifier,
    fallbackTint: Color = MaterialTheme.colorScheme.primary,
) {
    if (brand == null) {
        Icon(Icons.Default.AccountBalance, contentDescription = null, modifier = modifier, tint = fallbackTint)
    } else {
        Image(painterResource(brand.logo), contentDescription = null, modifier = modifier.clip(RoundedCornerShape(7.dp)))
    }
}
