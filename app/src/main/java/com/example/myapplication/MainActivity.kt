package com.example.myapplication

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.*
import com.example.myapplication.data.local.AppDatabase
import com.example.myapplication.data.local.SystemMetricEntity
import com.example.myapplication.data.local.NetworkMetricEntity
import com.example.myapplication.data.repository.NetworkRepository
import com.example.myapplication.data.repository.SystemRepository
import com.example.myapplication.service.MonitoringService
import com.example.myapplication.ui.components.MetricChart
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.viewmodel.MainViewModel

sealed class Screen(val route: String, val title: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    object System : Screen("system", "System", Icons.Outlined.SettingsSuggest, Icons.Default.SettingsSuggest)
    object Network : Screen("network", "Network", Icons.Outlined.NetworkCheck, Icons.Default.NetworkCheck)
    object Gps : Screen("gps", "Location", Icons.Outlined.LocationOn, Icons.Default.LocationOn)
    object Trends : Screen("trends", "Trends", Icons.Outlined.Analytics, Icons.Default.Analytics)
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val db = AppDatabase.getDatabase(applicationContext)
        val sysRepo = SystemRepository(db.systemMetricDao())
        val netRepo = NetworkRepository(db.networkMetricDao())
        MainViewModel.Factory(sysRepo, netRepo)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val serviceIntent = Intent(this, MonitoringService::class.java)
        startForegroundService(serviceIntent)

        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        ModernNavigationBar(currentRoute) { route ->
                            navController.navigate(route) {
                                // Simplified navigation to avoid private API issues
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }
                ) { innerPadding ->
                    val sysMetrics by viewModel.systemMetrics.collectAsState()
                    val latestNet by viewModel.latestNetwork.collectAsState()
                    
                    NavHost(
                        navController = navController, 
                        startDestination = Screen.System.route,
                        modifier = Modifier.padding(innerPadding),
                        enterTransition = { fadeIn() + slideInHorizontally() },
                        exitTransition = { fadeOut() + slideOutHorizontally() }
                    ) {
                        composable(Screen.System.route) { SystemScreen(sysMetrics) }
                        composable(Screen.Network.route) { NetworkScreen(latestNet) }
                        composable(Screen.Gps.route) { GpsScreen() }
                        composable(Screen.Trends.route) { TrendsScreen(sysMetrics) }
                    }
                }
            }
        }
    }
}

@Composable
fun ModernNavigationBar(currentRoute: String?, onNavigate: (String) -> Unit) {
    NavigationBar(
        tonalElevation = 0.dp,
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.border(0.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
    ) {
        val items = listOf(Screen.System, Screen.Network, Screen.Gps, Screen.Trends)
        items.forEach { screen ->
            val selected = currentRoute == screen.route
            NavigationBarItem(
                icon = { 
                    Icon(
                        if (selected) screen.selectedIcon else screen.icon, 
                        contentDescription = screen.title,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    ) 
                },
                label = { 
                    Text(
                        screen.title, 
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    ) 
                },
                selected = selected,
                onClick = { onNavigate(screen.route) },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SystemScreen(metrics: List<SystemMetricEntity>) {
    val latest = metrics.firstOrNull()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            "System Monitor", 
            style = MaterialTheme.typography.headlineMedium, 
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            "Real-time hardware status", 
            style = MaterialTheme.typography.bodyMedium, 
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )
        
        Spacer(modifier = Modifier.height(24.dp))

        // Battery Section
        ModernMetricGauge(
            title = "Battery",
            value = latest?.batteryLevel ?: 0,
            unit = "%",
            details = "Temp: ${latest?.batteryTemp ?: "--"}°C • ${if((latest?.batteryLevel ?: 0) > 20) "Good" else "Low"}",
            icon = Icons.Default.BatteryChargingFull,
            progress = (latest?.batteryLevel?.toFloat() ?: 0f) / 100f,
            color = MaterialTheme.colorScheme.tertiary
        )

        Spacer(modifier = Modifier.height(20.dp))

        // RAM Section
        val usedMb = (latest?.ramUsed?.let { it / 1024 / 1024 } ?: 0).toInt()
        val totalMb = (latest?.ramTotal?.let { it / 1024 / 1024 } ?: 4000).toInt()
        val ramPct = (latest?.ramPct ?: 0.0).toFloat()
        ModernMetricGauge(
            title = "Memory (RAM)",
            value = ramPct.toInt(),
            unit = "%",
            details = "Used: $usedMb MB / $totalMb MB",
            icon = Icons.Default.Memory,
            progress = ramPct / 100f,
            color = MaterialTheme.colorScheme.secondary
        )
    }
}

@Composable
fun ModernMetricGauge(
    title: String, 
    value: Any, 
    unit: String, 
    details: String, 
    icon: ImageVector, 
    progress: Float,
    color: Color
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(color.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    "$value$unit", 
                    style = MaterialTheme.typography.headlineSmall, 
                    fontWeight = FontWeight.Black,
                    color = color
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = color,
                trackColor = color.copy(alpha = 0.1f)
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Text(
                details, 
                style = MaterialTheme.typography.labelMedium, 
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetworkScreen(latestNet: NetworkMetricEntity?) {
    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Text("Network", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
        Text("Radio & throughput metrics", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val icon = if (latestNet?.networkType == "WiFi") Icons.Default.Wifi else Icons.Default.SignalCellularAlt
                Icon(icon, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(16.dp))
                Text(latestNet?.networkType ?: "Disconnected", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                Text(
                    if (latestNet?.networkType == "WiFi") "SSID: ${latestNet.wifiSsid ?: "Unknown"}" else "Cellular Network Active",
                    style = MaterialTheme.typography.bodySmall, 
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                )
                
                Spacer(modifier = Modifier.height(24.dp))
                
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    val downMb = (latestNet?.throughputDown ?: 0.0) / 1000
                    val upMb = (latestNet?.throughputUp ?: 0.0) / 1000
                    NetworkMiniStat("Signal", "${latestNet?.signalLevel ?: "--"} dBm", Icons.Default.SignalCellularAlt)
                    NetworkMiniStat("Down", "${downMb.toInt()} Mbps", Icons.Default.Download)
                    NetworkMiniStat("Up", "${upMb.toInt()} Mbps", Icons.Default.Upload)
                }
            }
        }
    }
}

@Composable
fun NetworkMiniStat(label: String, value: String, icon: ImageVector) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Text(value, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
    }
}

@Composable
fun GpsScreen() {
    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Text("Geolocation", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
        Text("GPS Tracking Placeholder", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                Text("Interactive Map Placeholder", color = Color.Gray)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrendsScreen(metrics: List<SystemMetricEntity>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("Analytics", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
        Text("Historical performance trends", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
        
        Spacer(modifier = Modifier.height(24.dp))
        
        TrendChartCard("Battery History (%)", metrics, { it.batteryLevel.toFloat() }, android.graphics.Color.GREEN)
        Spacer(modifier = Modifier.height(20.dp))
        TrendChartCard("RAM Usage (MB)", metrics, { (it.ramUsed / 1024 / 1024).toFloat() }, android.graphics.Color.CYAN)
    }
}

@Composable
fun TrendChartCard(title: String, metrics: List<SystemMetricEntity>, selector: (SystemMetricEntity) -> Float, color: Int) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))
            MetricChart(
                metrics = metrics,
                label = "",
                valueSelector = selector,
                lineColor = color,
                modifier = Modifier.height(200.dp)
            )
        }
    }
}

private fun Modifier.size(size: Int) = this.size(size.dp)
