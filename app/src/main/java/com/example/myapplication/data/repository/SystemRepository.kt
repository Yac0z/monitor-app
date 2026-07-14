package com.example.myapplication.data.repository

import com.example.myapplication.data.local.SystemMetricDao
import com.example.myapplication.data.local.SystemMetricEntity
import kotlinx.coroutines.flow.Flow

class SystemRepository(private val systemMetricDao: SystemMetricDao) {
    val recentMetrics: Flow<List<SystemMetricEntity>> = systemMetricDao.getRecentMetrics()

    suspend fun insert(metric: SystemMetricEntity) {
        systemMetricDao.insert(metric)
    }
}
