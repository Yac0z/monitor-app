package com.example.myapplication.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.myapplication.collector.BatteryCollector
import com.example.myapplication.collector.NetworkCollector
import com.example.myapplication.collector.RamCollector
import com.example.myapplication.data.local.AppDatabase
import com.example.myapplication.data.local.SystemMetricEntity
import com.example.myapplication.data.repository.NetworkRepository
import com.example.myapplication.data.repository.SystemRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MonitoringService : Service() {

    private val CHANNEL_ID = "monitoring_service_channel"
    private val NOTIFICATION_ID = 1
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    
    private lateinit var systemRepository: SystemRepository
    private lateinit var networkRepository: NetworkRepository
    
    private lateinit var batteryCollector: BatteryCollector
    private lateinit var ramCollector: RamCollector
    private lateinit var networkCollector: NetworkCollector
    
    private val handler = Handler(Looper.getMainLooper())
    private val interval: Long = 5000 // 5 seconds

    private val collectionRunnable = object : Runnable {
        override fun run() {
            collectMetrics()
            handler.postDelayed(this, interval)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification())

        val db = AppDatabase.getDatabase(this)
        systemRepository = SystemRepository(db.systemMetricDao())
        networkRepository = NetworkRepository(db.networkMetricDao())
        
        batteryCollector = BatteryCollector(this)
        ramCollector = RamCollector(this)
        networkCollector = NetworkCollector(this)

        handler.post(collectionRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    private fun collectMetrics() {
        scope.launch {
            try {
                val battery = batteryCollector.collect()
                val ram = ramCollector.collect()
                
                val sysMetric = SystemMetricEntity(
                    deviceId = "phone_mvp",
                    timestamp = System.currentTimeMillis(),
                    cpuGlobalPct = 0.0,
                    ramTotal = ram.total,
                    ramUsed = ram.used,
                    ramPct = ram.percent,
                    batteryLevel = battery.level,
                    batteryTemp = battery.temperature,
                    batteryHealth = battery.health,
                    batteryCharging = battery.isCharging,
                    storageTotal = 0,
                    storageUsed = 0,
                    storagePct = 0.0
                )
                systemRepository.insert(sysMetric)
                
                val netMetric = networkCollector.collect()
                networkRepository.insert(netMetric)
                
                Log.d("MonitoringService", "Metrics collected: Battery=${sysMetric.batteryLevel}%, Network=${netMetric.networkType}")
            } catch (e: Exception) {
                Log.e("MonitoringService", "Error collecting metrics", e)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(collectionRunnable)
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("NetData Monitoring")
            .setContentText("Collecting system performance data...")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "NetData Monitoring Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Running background metrics collection"
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }
}
