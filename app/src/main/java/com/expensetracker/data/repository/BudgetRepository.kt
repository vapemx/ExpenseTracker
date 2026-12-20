package com.expensetracker.data.repository

import com.expensetracker.data.local.dao.BudgetDao
import com.expensetracker.data.local.dao.BudgetWithCategory
import com.expensetracker.data.local.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BudgetRepository @Inject constructor(
    private val dao: BudgetDao
) {
    fun getAll(): Flow<List<BudgetEntity>> = dao.getAll()

    fun getAllWithCategory(): Flow<List<BudgetWithCategory>> = dao.getAllWithCategory()

    suspend fun insert(budget: BudgetEntity): Long = dao.insert(budget)

    suspend fun update(budget: BudgetEntity) = dao.update(budget)

    suspend fun delete(budget: BudgetEntity) = dao.delete(budget)

    suspend fun deleteById(budgetId: Long) = dao.deleteById(budgetId)

    suspend fun getByCategory(categoryId: Long): BudgetEntity? = dao.getByCategory(categoryId)
}
