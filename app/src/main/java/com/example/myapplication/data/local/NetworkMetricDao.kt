package com.example.myapplication.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NetworkMetricDao {
    @Insert
    suspend fun insert(metric: NetworkMetricEntity)

    @Query("SELECT * FROM network_metrics ORDER BY timestamp DESC LIMIT 50")
    fun getRecentMetrics(): Flow<List<NetworkMetricEntity>>

    @Query("SELECT * FROM network_metrics ORDER BY timestamp DESC LIMIT 1")
    fun getLatestMetric(): Flow<NetworkMetricEntity?>
}
