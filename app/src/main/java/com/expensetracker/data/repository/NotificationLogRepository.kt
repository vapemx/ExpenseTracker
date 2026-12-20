package com.expensetracker.data.repository

import com.expensetracker.data.local.dao.NotificationLogDao
import com.expensetracker.data.local.entity.NotificationLogEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationLogRepository @Inject constructor(
    private val dao: NotificationLogDao
) {
    fun observeRecent(): Flow<List<NotificationLogEntity>> = dao.observeRecent()

    suspend fun log(entry: NotificationLogEntity) = dao.insert(entry)

    suspend fun clearAll() = dao.deleteAll()
}
