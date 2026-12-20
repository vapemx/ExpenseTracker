package com.expensetracker.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.expensetracker.data.local.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(budget: BudgetEntity): Long

    @Update
    suspend fun update(budget: BudgetEntity)

    @Delete
    suspend fun delete(budget: BudgetEntity)

    @Query("SELECT * FROM budgets ORDER BY categoryId ASC")
    fun getAll(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE categoryId = :categoryId LIMIT 1")
    suspend fun getByCategory(categoryId: Long): BudgetEntity?

    @Query("DELETE FROM budgets WHERE id = :budgetId")
    suspend fun deleteById(budgetId: Long)

    /**
     * Returns all budgets joined with their category name.
     * Global budgets (categoryId IS NULL) have categoryName = null.
     * Results are ordered: global budgets first, then per-category alphabetically.
     */
    @Query(
        """
        SELECT b.*, c.name AS categoryName
        FROM budgets b
        LEFT JOIN categories c ON b.categoryId = c.id
        ORDER BY b.categoryId IS NULL DESC, c.name ASC
        """
    )
    fun getAllWithCategory(): Flow<List<BudgetWithCategory>>
}
