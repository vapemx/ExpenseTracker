package com.expensetracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.expensetracker.data.local.entity.NotificationLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationLogDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: NotificationLogEntity)

    /** Most-recent entries first, capped at 200 to avoid unbounded growth in the UI. */
    @Query("SELECT * FROM notification_log ORDER BY timestamp DESC LIMIT 200")
    fun observeRecent(): Flow<List<NotificationLogEntity>>

    /** Hard-delete all entries — exposed via the debug screen "Clear" button. */
    @Query("DELETE FROM notification_log")
    suspend fun deleteAll()
}
