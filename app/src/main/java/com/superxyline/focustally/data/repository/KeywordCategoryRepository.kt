package com.superxyline.focustally.data.repository

import com.superxyline.focustally.data.KeywordCategory
import com.superxyline.focustally.data.KeywordCategoryDao
import kotlinx.coroutines.flow.Flow

class KeywordCategoryRepository(private val dao: KeywordCategoryDao) {
    fun getAllKeywordCategories(): Flow<List<KeywordCategory>> = dao.getAllKeywordCategories()
    suspend fun getAllKeywordCategoriesOnce(): List<KeywordCategory> = dao.getAllKeywordCategoriesOnce()
    suspend fun insertKeywordCategory(keywordCategory: KeywordCategory) =
        dao.insertKeywordCategory(keywordCategory)

    suspend fun updateKeywordCategory(keywordCategory: KeywordCategory) =
        dao.updateKeywordCategory(keywordCategory)

    suspend fun deleteKeywordCategory(keywordCategory: KeywordCategory) =
        dao.deleteKeywordCategory(keywordCategory)

    suspend fun deleteAll() = dao.deleteAll()
}
