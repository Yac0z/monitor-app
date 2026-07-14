package com.example.myapplication.collector

import android.app.ActivityManager
import android.content.Context

data class RamInfo(
    val total: Long,
    val used: Long,
    val percent: Double
)

class RamCollector(private val context: Context) : MetricCollector<RamInfo> {
    override fun collect(): RamInfo {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)

        val total = memoryInfo.totalMem
        val used = total - memoryInfo.availMem
        val percent = (used.toDouble() / total.toDouble()) * 100

        return RamInfo(total, used, percent)
    }
}
