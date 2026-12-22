package au.speedmate.replica.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import au.speedmate.replica.data.GeoDbRepository
import au.speedmate.replica.model.CameraEntry
import au.speedmate.replica.model.CameraHistoryEvent
import au.speedmate.replica.model.DrivingUiState
import au.speedmate.replica.model.SpeedHistorySample
import kotlin.math.roundToInt

@Composable
fun HistoryScreen(
    uiState: DrivingUiState,
    cameraHistory: List<CameraHistoryEvent>,
    speedHistory: List<SpeedHistorySample>,
    loadedCameras: List<CameraEntry>,
    onExportCsv: () -> Unit,
    onClearHistory: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) } // 0=Encounters, 1=GPS Speed, 2=Loaded Cameras
    var showClearDialog by remember { mutableStateOf(false) }

    val speedingCount = cameraHistory.count { it.wasSpeeding }
    val maxSpeed = speedHistory.maxOfOrNull { it.speedKmh }?.roundToInt() ?: 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("History & Cameras", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        // Summary KPI Strip
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiMiniCard(Modifier.weight(1f), "Encounters", cameraHistory.size.toString())
            KpiMiniCard(Modifier.weight(1f), "Speeding", speedingCount.toString(), if (speedingCount > 0) RedAlert else null)
            KpiMiniCard(Modifier.weight(1f), "Max GPS", "$maxSpeed km/h")
            KpiMiniCard(Modifier.weight(1f), "Loaded", loadedCameras.size.toString())
        }

        // Sub-tabs
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Encounters", fontSize = 12.sp) })
            FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("GPS Speed", fontSize = 12.sp) })
            FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text("Cameras", fontSize = 12.sp) })
        }

        // Actions
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onExportCsv,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.weight(1f)
            ) { Text("Export CSV", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            OutlinedButton(
                onClick = { showClearDialog = true },
                modifier = Modifier.weight(0.6f)
            ) { Text("Clear", fontSize = 12.sp, color = RedAlert) }
        }

        when (tab) {
            0 -> EncountersList(cameraHistory)
            1 -> SpeedLogView(speedHistory)
            2 -> LoadedCamerasList(loadedCameras, uiState.latitude, uiState.longitude)
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear history?") },
            text = { Text("This permanently removes all logged speed camera encounters and GPS speed samples.") },
            confirmButton = {
                TextButton(onClick = {
                    showClearDialog = false
                    onClearHistory()
                }) { Text("CLEAR", color = RedAlert) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun KpiMiniCard(modifier: Modifier, label: String, value: String, valueColor: Color? = null) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = valueColor ?: MaterialTheme.colorScheme.onSurface)
            Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
        }
    }
}

@Composable
private fun EncountersList(events: List<CameraHistoryEvent>) {
    if (events.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No camera encounters logged yet. Drive or start Demo mode.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
        }
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(events, key = { it.id }) { e ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(e.cameraName, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(
                            text = if (e.wasSpeeding) "SPEEDING" else "CLEAR",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (e.wasSpeeding) RedAlert else Color(0xFF16A34A))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Text("${e.timestampIso} · Limit ${e.postedLimitKmh} km/h · Closest ${e.closestDistanceM} m", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                    Text("Entry GPS: ${e.entrySpeedKmh.roundToInt()} km/h  |  Peak GPS: ${e.peakSpeedKmh.roundToInt()} km/h", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun SpeedLogView(samples: List<SpeedHistorySample>) {
    if (samples.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No GPS speed samples recorded yet.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Mini sparkline chart: GPS Speed (orange) vs Limit (dashed gray)
        Card(
            modifier = Modifier.fillMaxWidth().height(130.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            val chartSamples = samples.take(40).reversed()
            Column(modifier = Modifier.padding(10.dp)) {
                Text("Recent GPS Speed (km/h)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                Spacer(Modifier.height(6.dp))
                val line = MaterialTheme.colorScheme.onSurface
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val maxV = maxOf(100f, (chartSamples.maxOfOrNull { it.speedKmh } ?: 0.0).toFloat() + 10f)
                    val stepX = if (chartSamples.size > 1) size.width / (chartSamples.size - 1) else size.width
                    val path = Path()
                    chartSamples.forEachIndexed { i, s ->
                        val x = i * stepX
                        val y = size.height - (s.speedKmh.toFloat() / maxV) * size.height
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        if (s.postedLimitKmh != null) {
                            val ly = size.height - (s.postedLimitKmh.toFloat() / maxV) * size.height
                            drawCircle(Color(0xFF94A3B8), radius = 2.5f, center = Offset(x, ly))
                        }
                    }
                    drawPath(path, color = line, style = Stroke(width = 4f))
                }
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(samples) { s ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${s.timestampLabel} · ${s.roadName}", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Text("%.4f, %.4f".format(s.lat, s.lon), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    }
                    val over = s.postedLimitKmh != null && s.speedKmh > s.postedLimitKmh
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${s.speedKmh.roundToInt()} km/h", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = if (over) RedAlert else MaterialTheme.colorScheme.onSurface)
                        Text("Limit ${s.postedLimitKmh ?: "--"}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadedCamerasList(cameras: List<CameraEntry>, curLat: Double, curLon: Double) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(cameras) { c ->
            val distM = GeoDbRepository.distanceMeters(curLat, curLon, c.lat, c.lon).roundToInt()
            val distStr = if (distM >= 1000) "%.1f km".format(distM / 1000.0) else "$distM m"
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(c.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("${c.type.replace('_', ' ')} · Limit ${c.limitKmh} km/h", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                        Text("%.4f, %.4f".format(c.lat, c.lon), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f))
                    }
                    Text(distStr, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}
