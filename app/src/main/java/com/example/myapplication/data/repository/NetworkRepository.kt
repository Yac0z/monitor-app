package com.example.myapplication.data.repository

import com.example.myapplication.data.local.NetworkMetricDao
import com.example.myapplication.data.local.NetworkMetricEntity
import kotlinx.coroutines.flow.Flow

class NetworkRepository(private val networkMetricDao: NetworkMetricDao) {
    val recentMetrics: Flow<List<NetworkMetricEntity>> = networkMetricDao.getRecentMetrics()
    val latestMetric: Flow<NetworkMetricEntity?> = networkMetricDao.getLatestMetric()

    suspend fun insert(metric: NetworkMetricEntity) {
        networkMetricDao.insert(metric)
    }
}
