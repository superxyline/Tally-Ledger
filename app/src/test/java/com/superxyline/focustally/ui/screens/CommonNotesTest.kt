package com.superxyline.focustally.ui.screens

import com.superxyline.focustally.data.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommonNotesTest {

    @Test
    fun expenseGeneralContainsEverydayNotes() {
        val texts = CommonNotePresets.presetsFor("", TransactionType.EXPENSE).map { it.text }
        assertTrue("吃饭" in texts)
        assertTrue("充话费" in texts)
        assertTrue("加油" in texts)
        assertTrue("打车" in texts)
    }

    @Test
    fun categoryNotesMatchSelectedCategory() {
        assertEquals(listOf("充话费", "交宽带", "流量包"), CommonNotePresets.presetsFor("通讯", TransactionType.EXPENSE).map { it.text })
        assertTrue(CommonNotePresets.presetsFor("交通", TransactionType.EXPENSE).any { it.text == "加油" })
        assertTrue(CommonNotePresets.presetsFor("餐饮", TransactionType.EXPENSE).any { it.text == "吃饭" })
    }

    @Test
    fun incomeShowsIncomeNotesInsteadOfExpensePresets() {
        val texts = CommonNotePresets.presetsFor("", TransactionType.INCOME).map { it.text }
        assertTrue("工资" in texts)
        assertTrue("报销" in texts)
        assertTrue("吃饭" !in texts)
    }

    @Test
    fun presetCategoryOnlyResolvesWhenCategoryIsAvailable() {
        val expenseCategories = listOf("餐饮", "交通", "通讯", "其他")
        assertEquals("餐饮", CommonNotePresets.categoryFor("吃饭", expenseCategories))
        assertEquals("通讯", CommonNotePresets.categoryFor("充话费", expenseCategories))
        assertEquals("交通", CommonNotePresets.categoryFor("加油", expenseCategories))
        // 当前类型没有该分类时不强行匹配
        assertEquals(null, CommonNotePresets.categoryFor("吃饭", listOf("工资", "其他")))
        assertEquals(null, CommonNotePresets.categoryFor("未知备注", expenseCategories))
    }
}
