package com.example.myapplication.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "network_metrics")
data class NetworkMetricEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deviceId: String,
    val timestamp: Long,
    val networkType: String, // 2G/3G/4G/5G
    val signalLevel: Int, // 0-4
    val throughputUp: Double,
    val throughputDown: Double,
    val latencyMs: Int,
    val wifiSsid: String?,
    val wifiRssi: Int?,
    val synced: Boolean = false
)
