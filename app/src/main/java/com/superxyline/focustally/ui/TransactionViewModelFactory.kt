package com.superxyline.focustally.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.superxyline.focustally.data.repository.*
import com.superxyline.focustally.util.ThemeManager

class TransactionViewModelFactory(
    private val transactionDao: TransactionRepository,
    private val categoryDao: CategoryRepository,
    private val currencyAssetDao: CurrencyAssetRepository,
    private val albumPhotoDao: AlbumRepository,
    private val keywordCategoryDao: KeywordCategoryRepository,
    private val assets: AssetRepository,
    private val loanPlans: LoanPlanRepository,
    private val themeManager: ThemeManager
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TransactionViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return TransactionViewModel(transactionDao, categoryDao, currencyAssetDao, albumPhotoDao, keywordCategoryDao, assets, loanPlans, themeManager) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
