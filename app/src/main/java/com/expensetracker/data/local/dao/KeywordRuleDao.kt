package com.expensetracker.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.expensetracker.data.local.entity.KeywordRuleEntity

@Dao
interface KeywordRuleDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: KeywordRuleEntity): Long

    @Delete
    suspend fun delete(rule: KeywordRuleEntity)

    @Query("SELECT * FROM keyword_rules")
    suspend fun getAll(): List<KeywordRuleEntity>
}
