package com.expensetracker.domain.model

/** A keyword-to-category mapping rule used by the category inference engine. */
data class KeywordRule(
    val id: Long,
    val keyword: String,
    val categoryId: Long
)
