package com.expensetracker.notifications

import com.expensetracker.data.repository.CategoryRepository
import com.expensetracker.data.repository.KeywordRuleRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Infers a category ID for a parsed transaction merchant name.
 *
 * Strategy:
 *  1. Load all [KeywordRule] rows from the DB (synchronous suspend, called on a background thread).
 *  2. For each rule, check if the merchant name (lowercased) contains the keyword.
 *  3. Return the first matching categoryId, or the ID of "Sin categoría" as fallback.
 *
 * Per plan: do NOT hardcode `1L` — query CategoryDao by name so any future re-seed is safe.
 */
@Singleton
class CategoryInferenceEngine @Inject constructor(
    private val keywordRuleRepository: KeywordRuleRepository,
    private val categoryRepository: CategoryRepository
) {

    /**
     * Returns the best matching [categoryId] for [merchant], or the "Sin categoría" id on no match.
     * Must be called from a coroutine running on a background dispatcher.
     */
    suspend fun infer(merchant: String): Long {
        val lowerMerchant = merchant.lowercase()
        val rules = keywordRuleRepository.getAll()

        for (rule in rules) {
            if (lowerMerchant.contains(rule.keyword)) {
                return rule.categoryId
            }
        }

        // Fallback: "Sin categoría" — query by name rather than hardcoding id=1.
        return categoryRepository.getByName("Sin categoría")?.id ?: 1L
    }
}
