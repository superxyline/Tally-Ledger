package com.superxyline.focustally.ui.screens

import com.superxyline.focustally.data.BankAccount
import com.superxyline.focustally.data.BankAccountType
import org.junit.Assert.*
import org.junit.Test

class BankBrandTest {
    private fun account(bank: String, name: String = "工资卡") =
        BankAccount(name = name, bankName = bank, openingBalance = 0.0)

    @Test fun matchesAliasesAndLegacyWalletNames() {
        assertEquals(BankBrand.CCB, bankBrandFor(account("建行")))
        assertEquals(BankBrand.ICBC, bankBrandFor(account(" ICBC ")))
        assertEquals(BankBrand.WECHAT, bankBrandFor(account("", "微信余额")))
        assertEquals(BankBrand.ALIPAY, bankBrandFor(account("支付宝")))
        assertNull(bankBrandFor(account("自定义银行")))
        assertNull(bankBrandFor(account("自定义银行", "微信余额")))
    }

    @Test fun huabeiAccountNameUsesHuabeiBrandEvenWhenIssuerDiffers() {
        // 花呗是支付宝的信用支付产品：账户名优先于发卡行，显示独立的花呗品牌图标。
        assertEquals(BankBrand.HUABEI, bankBrandFor(account("招商银行", "花呗")))
        assertEquals(BankBrand.HUABEI, bankBrandFor(account("测试银行", "花呗")))
        assertEquals(BankBrand.HUABEI, bankBrandFor(account("", "花呗")))
        assertEquals(BankBrand.HUABEI, bankBrandFor(account("招商银行", "我的花呗")))
        assertEquals(
            BankBrand.HUABEI,
            bankBrandFor(BankAccount(
                name = "花呗", bankName = "招商银行", openingBalance = 0.0,
                exportKey = "huabei-credit", type = BankAccountType.CREDIT,
            )),
        )
        // 其他账户仍只看发卡行，不会因为账户名含某个机构名就覆盖发卡行。
        assertEquals(BankBrand.CMB, bankBrandFor(account("招商银行", "支付宝余额")))
        assertNull(bankBrandFor(account("自定义银行", "工资卡")))
    }

    @Test fun platformMonthlyPayBrandsAreRecognized() {
        assertEquals(BankBrand.DOUYIN, bankBrandFor(account("抖音月付")))
        assertEquals(BankBrand.MEITUAN, bankBrandFor(account("美团月付")))
        assertEquals(BankBrand.KUAISHOU, bankBrandFor(account("快手月付")))
        assertEquals(BankBrand.JDBAITIAO, bankBrandFor(account("京东白条")))
        assertEquals(BankBrand.WECHAT_FENFU, bankBrandFor(account("微信分付")))
        assertEquals(BankBrand.HUABEI, bankBrandFor(account("花呗")))
    }

    @Test fun suggestionsCompleteAbbreviationsAndPreferExactIssuer() {
        assertEquals(BankBrand.CCB, bankBrandSuggestions("建行").first())
        assertEquals(BankBrand.BOC, bankBrandSuggestions("中国银行").first())
        assertEquals(BankBrand.CMBC, bankBrandSuggestions("cmbc").first())
        assertEquals(BankBrand.PINGAN, bankBrandSuggestions("平安").first())
        assertEquals(BankBrand.PINGAN, bankBrandSuggestions("平安银行").first())
        assertEquals(BankBrand.CZB, bankBrandSuggestions("浙商银行").first())
        assertEquals(BankBrand.HFB, bankBrandSuggestions("恒丰").first())
        assertEquals(BankBrand.WEBANK, bankBrandSuggestions("微众银行").first())
        assertEquals(BankBrand.MYBANK, bankBrandSuggestions("网商银行").first())
        assertEquals(BankBrand.EXIM, bankBrandSuggestions("进出口银行").first())
        assertTrue(bankBrandSuggestions("自定义银行").isEmpty())
        assertTrue(bankBrandSuggestions("").size <= 4)
        assertEquals(BankBrand.HUABEI, bankBrandSuggestions("花呗").first())
        assertEquals(BankBrand.DOUYIN, bankBrandSuggestions("抖音").first())
        assertEquals(BankBrand.MEITUAN, bankBrandSuggestions("美团").first())
        assertEquals(BankBrand.KUAISHOU, bankBrandSuggestions("快手").first())
        assertEquals(BankBrand.JDBAITIAO, bankBrandSuggestions("白条").first())
        assertEquals(BankBrand.WECHAT_FENFU, bankBrandSuggestions("分付").first())
    }

    @Test fun everySupportedIssuerHasUniqueLogoAndMatchesItself() {
        assertEquals(44, BankBrand.entries.map { it.logo }.distinct().size)
        BankBrand.entries.forEach { assertEquals(it, bankBrandFor(account(it.title))) }
    }
}
