package com.example.myapplication.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SystemMetricDao {
    @Insert
    suspend fun insert(metric: SystemMetricEntity)

    @Query("SELECT * FROM system_metrics ORDER BY timestamp DESC LIMIT 50")
    fun getRecentMetrics(): Flow<List<SystemMetricEntity>>

    @Query("SELECT * FROM system_metrics WHERE synced = 0")
    suspend fun getUnsyncedMetrics(): List<SystemMetricEntity>

    @Query("UPDATE system_metrics SET synced = 1 WHERE id IN (:ids)")
    suspend fun markAsSynced(ids: List<Long>)
}
