package com.expensetracker.data.repository

import com.expensetracker.data.local.dao.TransactionDao
import com.expensetracker.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepository @Inject constructor(
    private val dao: TransactionDao
) {
    fun getAll(): Flow<List<TransactionEntity>> = dao.getAll()

    fun getByDateRange(start: Long, end: Long): Flow<List<TransactionEntity>> =
        dao.getByDateRange(start, end)

    fun getByCategory(categoryId: Long): Flow<List<TransactionEntity>> =
        dao.getByCategory(categoryId)

    suspend fun insert(transaction: TransactionEntity): Long = dao.insert(transaction)

    suspend fun delete(transaction: TransactionEntity) = dao.delete(transaction)

    suspend fun reassignCategory(oldCategoryId: Long, newCategoryId: Long) =
        dao.reassignCategory(oldCategoryId, newCategoryId)

    suspend fun updateCategory(transactionId: Long, newCategoryId: Long) =
        dao.updateCategory(transactionId, newCategoryId)
}
