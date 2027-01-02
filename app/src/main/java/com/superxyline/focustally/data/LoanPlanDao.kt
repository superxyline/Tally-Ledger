package com.superxyline.focustally.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LoanPlanDao {
    @Query("SELECT * FROM loan_plans ORDER BY finished ASC, firstPaymentDate ASC")
    fun observeAll(): Flow<List<LoanPlan>>

    @Query("SELECT * FROM loan_plans WHERE accountId = :accountId LIMIT 1")
    suspend fun findByAccount(accountId: Long): LoanPlan?

    @Query("SELECT * FROM loan_plans WHERE id = :id")
    suspend fun find(id: Long): LoanPlan?

    @Insert
    suspend fun insert(plan: LoanPlan): Long

    @Update
    suspend fun update(plan: LoanPlan)

    @Query("UPDATE loan_plans SET paidPeriods = :paidPeriods, finished = :finished WHERE id = :id")
    suspend fun updateProgress(id: Long, paidPeriods: Int, finished: Boolean)

    @Query("DELETE FROM loan_plans WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM loan_plans WHERE accountId = :accountId")
    suspend fun deleteForAccount(accountId: Long)
}
