package com.expensetracker.feature.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.data.local.entity.TransactionEntity
import com.expensetracker.data.repository.CategoryRepository
import com.expensetracker.data.repository.TransactionRepository
import com.expensetracker.domain.model.Category
import com.expensetracker.domain.model.TimePeriod
import com.expensetracker.domain.model.Transaction
import com.expensetracker.domain.model.toEpochMillisRange
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
) : ViewModel() {

    /** Currently selected time period filter. */
    val selectedPeriod: MutableStateFlow<TimePeriod> = MutableStateFlow(TimePeriod.Month)

    /**
     * Transactions filtered by the selected period, joined with their category name and color
     * so the UI never has to do lookups.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val transactions: StateFlow<List<TransactionWithCategory>> =
        combine(
            selectedPeriod.flatMapLatest { period ->
                val (start, end) = period.toEpochMillisRange()
                transactionRepository.getByDateRange(start, end)
            },
            categoryRepository.getAll(),
        ) { entities, categories ->
            val categoryMap = categories.associateBy { it.id }
            entities.map { entity ->
                val cat = categoryMap[entity.categoryId]
                TransactionWithCategory(
                    transaction = Transaction(
                        id = entity.id,
                        amount = entity.amount,
                        merchant = entity.merchant,
                        bankSource = entity.bankSource,
                        categoryId = entity.categoryId,
                        timestamp = entity.timestamp,
                        rawNotificationText = entity.rawNotificationText,
                    ),
                    category = cat?.let {
                        Category(
                            id = it.id,
                            name = it.name,
                            icon = it.icon,
                            colorHex = it.colorHex,
                            isDefault = it.isDefault,
                        )
                    },
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    /** All categories, used to populate the bottom-sheet picker. */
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

    fun selectPeriod(period: TimePeriod) {
        selectedPeriod.value = period
    }

    fun updateCategory(transactionId: Long, newCategoryId: Long) {
        viewModelScope.launch {
            // Find the entity and re-insert with updated categoryId (REPLACE strategy).
            // We use a targeted UPDATE via reassignCategory would change ALL for that category;
            // instead we do a direct DAO update by entity — simplest is a @Query update.
            transactionRepository.updateCategory(transactionId, newCategoryId)
        }
    }

    /**
     * Inserts a manually entered transaction.
     * @param amount positive amount in MXN
     * @param merchant descriptive name / merchant
     * @param categoryId category to assign
     * @param timestampMillis epoch millis for the transaction date
     */
    fun addManual(amount: Double, merchant: String, categoryId: Long, timestampMillis: Long) {
        viewModelScope.launch {
            transactionRepository.insert(
                TransactionEntity(
                    amount = amount,
                    merchant = merchant,
                    bankSource = "MANUAL",
                    categoryId = categoryId,
                    timestamp = timestampMillis,
                    rawNotificationText = "",
                )
            )
        }
    }

    fun deleteTransaction(transaction: com.expensetracker.domain.model.Transaction) {
        viewModelScope.launch {
            transactionRepository.delete(
                TransactionEntity(
                    id = transaction.id,
                    amount = transaction.amount,
                    merchant = transaction.merchant,
                    bankSource = transaction.bankSource,
                    categoryId = transaction.categoryId,
                    timestamp = transaction.timestamp,
                    rawNotificationText = transaction.rawNotificationText,
                )
            )
        }
    }
}

/** A [Transaction] enriched with its resolved [Category] for display. */
data class TransactionWithCategory(
    val transaction: Transaction,
    val category: Category?,
)
