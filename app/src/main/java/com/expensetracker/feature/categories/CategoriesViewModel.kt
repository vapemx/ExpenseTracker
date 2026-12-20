package com.expensetracker.feature.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.data.local.entity.CategoryEntity
import com.expensetracker.data.repository.CategoryRepository
import com.expensetracker.data.repository.TransactionRepository
import com.expensetracker.domain.model.Category
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CategoriesViewModel @Inject constructor(
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
) : ViewModel() {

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

    fun addCategory(name: String, icon: String, colorHex: String) {
        viewModelScope.launch {
            categoryRepository.insert(
                CategoryEntity(
                    name = name.trim(),
                    icon = icon,
                    colorHex = colorHex,
                    isDefault = false,
                )
            )
        }
    }

    fun updateCategory(category: Category) {
        viewModelScope.launch {
            categoryRepository.update(
                CategoryEntity(
                    id = category.id,
                    name = category.name.trim(),
                    icon = category.icon,
                    colorHex = category.colorHex,
                    isDefault = category.isDefault,
                )
            )
        }
    }

    fun deleteCategory(category: Category) {
        if (category.isDefault) return
        viewModelScope.launch {
            val fallback = categoryRepository.getByName("Sin categoría")
            val fallbackId = fallback?.id ?: 1L
            transactionRepository.reassignCategory(category.id, fallbackId)
            categoryRepository.delete(
                CategoryEntity(
                    id = category.id,
                    name = category.name,
                    icon = category.icon,
                    colorHex = category.colorHex,
                    isDefault = category.isDefault,
                )
            )
        }
    }
}
