package com.superxyline.focustally.data.repository

import com.superxyline.focustally.data.Category
import com.superxyline.focustally.data.CategoryDao
import com.superxyline.focustally.data.TransactionType
import kotlinx.coroutines.flow.Flow

class CategoryRepository(private val dao: CategoryDao) {
    fun getAllCategories(): Flow<List<Category>> = dao.getAllCategories()
    fun getCategoriesByType(type: TransactionType): Flow<List<Category>> = dao.getCategoriesByType(type)
    suspend fun insertCategory(category: Category) = dao.insertCategory(category)
    suspend fun updateCategory(category: Category) = dao.updateCategory(category)
    suspend fun deleteCategory(category: Category) = dao.deleteCategory(category)
    suspend fun getCategoriesByTypeSync(type: TransactionType): List<Category> =
        dao.getCategoriesByTypeSync(type)
}
