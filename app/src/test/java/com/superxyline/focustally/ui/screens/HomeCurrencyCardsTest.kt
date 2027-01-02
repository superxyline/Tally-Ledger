package com.superxyline.focustally.ui.screens

import com.superxyline.focustally.data.CurrencyAsset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCurrencyCardsTest {
    private val cny = CurrencyAsset(id = 1, code = "CNY", symbol = "¥", name = "人民币", cardColor = "#43A047", isDefault = true)
    private val usd = CurrencyAsset(id = 2, code = "USD", symbol = "$", name = "美元", cardColor = "#1565C0")
    private val eur = CurrencyAsset(id = 3, code = "EUR", symbol = "€", name = "欧元", cardColor = "#5E35B1")
    private val jpy = CurrencyAsset(id = 4, code = "JPY", symbol = "¥", name = "日元", cardColor = "#D81B60")

    @Test
    fun baseCurrencyAlwaysShownAndZeroForeignCurrenciesHidden() {
        val visible = VisibleHomeCurrencyAssets(listOf(cny, usd, eur, jpy), emptyMap())
        assertEquals(listOf("CNY"), visible.map { it.code })
    }

    @Test
    fun foreignCurrencyShownOnlyWhenPeriodAmountIsNonZero() {
        val summaries = mapOf(
            "USD" to CurrencyPeriodSummary(income = 0.0, expense = 12.5),
            "EUR" to CurrencyPeriodSummary(income = 100.0, expense = 100.0),
            "JPY" to CurrencyPeriodSummary(income = 0.0, expense = 0.0),
        )
        val visible = VisibleHomeCurrencyAssets(listOf(cny, usd, eur, jpy), summaries)
        assertEquals(listOf("CNY", "USD", "EUR"), visible.map { it.code })
        assertFalse(visible.any { it.code == "JPY" })
    }

    @Test
    fun foreignIncomeOnlyAlsoShowsCardAndDefaultAssetStaysFirst() {
        val otherDefault = usd.copy(isDefault = true)
        val summaries = mapOf("EUR" to CurrencyPeriodSummary(income = 8.0))
        val visible = VisibleHomeCurrencyAssets(listOf(cny.copy(isDefault = false), otherDefault, eur), summaries)
        assertTrue(visible.map { it.code }.containsAll(listOf("CNY", "USD", "EUR")))
        assertEquals("USD", visible.first().code)
    }

    @Test
    fun roundedZeroAmountDoesNotLeakCard() {
        val visible = VisibleHomeCurrencyAssets(
            listOf(cny, usd),
            mapOf("USD" to CurrencyPeriodSummary(income = 0.0, expense = 1e-12)),
        )
        assertEquals(listOf("CNY"), visible.map { it.code })
    }
}
