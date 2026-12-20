package com.expensetracker.data.repository

import com.expensetracker.data.local.dao.KeywordRuleDao
import com.expensetracker.data.local.entity.KeywordRuleEntity
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class KeywordRuleRepository @Inject constructor(
    private val dao: KeywordRuleDao
) {
    /** Synchronous (suspend) query — called once per parse on a background thread. */
    suspend fun getAll(): List<KeywordRuleEntity> = dao.getAll()

    suspend fun insert(rule: KeywordRuleEntity): Long = dao.insert(rule)

    suspend fun delete(rule: KeywordRuleEntity) = dao.delete(rule)
}
