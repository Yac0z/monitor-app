package com.example.myapplication.ui.components

import android.graphics.Color
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.myapplication.data.local.SystemMetricEntity
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MetricChart(
    metrics: List<SystemMetricEntity>,
    label: String,
    valueSelector: (SystemMetricEntity) -> Float,
    lineColor: Int = Color.BLUE,
    modifier: Modifier = Modifier
) {
    val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    
    AndroidView(
        factory = { context ->
            LineChart(context).apply {
                description.isEnabled = false
                setTouchEnabled(true)
                setPinchZoom(true)
                xAxis.position = XAxis.XAxisPosition.BOTTOM
                xAxis.setDrawGridLines(false)
                xAxis.textColor = Color.GRAY
                axisLeft.textColor = Color.GRAY
                axisRight.isEnabled = false
                legend.textColor = Color.GRAY
            }
        },
        update = { chart ->
            val entries = metrics.reversed().mapIndexed { index, metric ->
                Entry(index.toFloat(), valueSelector(metric))
            }

            val dataSet = LineDataSet(entries, label).apply {
                color = lineColor
                setCircleColor(lineColor)
                lineWidth = 2f
                circleRadius = 3f
                setDrawCircleHole(false)
                valueTextColor = Color.TRANSPARENT // Hide values on points for cleaner look
                mode = LineDataSet.Mode.CUBIC_BEZIER
                setDrawFilled(true)
                fillColor = lineColor
                fillAlpha = 50
            }

            chart.data = LineData(dataSet)
            chart.invalidate() // Refresh chart
        },
        modifier = modifier
            .fillMaxWidth()
            .height(250.dp)
    )
}
