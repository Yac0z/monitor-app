package com.example.myapplication.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "system_metrics")
data class SystemMetricEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deviceId: String,
    val timestamp: Long,
    val cpuGlobalPct: Double,
    val ramTotal: Long,
    val ramUsed: Long,
    val ramPct: Double,
    val batteryLevel: Int,
    val batteryTemp: Float,
    val batteryHealth: Int,
    val batteryCharging: Boolean,
    val storageTotal: Long,
    val storageUsed: Long,
    val storagePct: Double,
    val synced: Boolean = false
)
