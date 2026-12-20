package com.expensetracker.feature.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.data.local.dao.BudgetWithCategory
import com.expensetracker.data.local.entity.BudgetEntity
import com.expensetracker.data.repository.BudgetRepository
import com.expensetracker.data.repository.CategoryRepository
import com.expensetracker.domain.model.Category
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BudgetsViewModel @Inject constructor(
    private val budgetRepository: BudgetRepository,
    private val categoryRepository: CategoryRepository,
) : ViewModel() {

    /** All budgets joined with their category name — global first, then per-category alphabetically. */
    val budgets: StateFlow<List<BudgetWithCategory>> =
        budgetRepository.getAllWithCategory()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )

    /** All categories, used to populate the category dropdown in the bottom sheet. */
    val categories: StateFlow<List<Category>> =
        categoryRepository.getAll()
            .map { entities ->
                entities.map {
                    Category(
                        id = it.id,
                        name = it.name,
                        icon = it.icon,
                        colorHex = it.colorHex,
                        isDefault = it.isDefault,
                    )
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )

    /** Emits a user-facing error message when a duplicate budget is attempted. */
    private val _duplicateError = MutableSharedFlow<String>(replay = 0)
    val duplicateError = _duplicateError.asSharedFlow()

    fun addBudget(categoryId: Long?, limitAmount: Double, periodType: String, startDate: Long) {
        viewModelScope.launch {
            // Guard: only one budget per (categoryId, periodType) is allowed
            val existing = budgetRepository.getAllWithCategory().first()
            val duplicate = existing.any { it.budget.categoryId == categoryId && it.budget.periodType == periodType }
            if (duplicate) {
                _duplicateError.emit("Ya existe un presupuesto para esta categoría y período.")
                return@launch
            }
            budgetRepository.insert(
                BudgetEntity(
                    categoryId = categoryId,
                    limitAmount = limitAmount,
                    periodType = periodType,
                    startDate = startDate,
                )
            )
        }
    }

    fun updateBudget(
        id: Long,
        categoryId: Long?,
        limitAmount: Double,
        periodType: String,
        startDate: Long,
    ) {
        viewModelScope.launch {
            // Guard: ensure no other budget (different id) has same (categoryId, periodType)
            val existing = budgetRepository.getAllWithCategory().first()
            val duplicate = existing.any {
                it.budget.id != id &&
                    it.budget.categoryId == categoryId &&
                    it.budget.periodType == periodType
            }
            if (duplicate) {
                _duplicateError.emit("Ya existe un presupuesto para esta categoría y período.")
                return@launch
            }
            budgetRepository.update(
                BudgetEntity(
                    id = id,
                    categoryId = categoryId,
                    limitAmount = limitAmount,
                    periodType = periodType,
                    startDate = startDate,
                )
            )
        }
    }

    fun deleteBudget(budgetId: Long) {
        viewModelScope.launch {
            budgetRepository.deleteById(budgetId)
        }
    }
}
