package au.speedmate.replica.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import au.speedmate.replica.model.AlertLevel
import au.speedmate.replica.model.DrivingUiState
import au.speedmate.replica.model.GpsStatus
import au.speedmate.replica.model.SoundMode
import au.speedmate.replica.model.SpeedBarPosition
import au.speedmate.replica.model.SpeedMateSettings
import kotlin.math.roundToInt

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun DrivingScreen(
    state: DrivingUiState,
    settings: SpeedMateSettings,
    onSoundMode: (SoundMode) -> Unit,
    onTestSound: () -> Unit,
    onToggleDemo: () -> Unit,
    onToggleSleep: () -> Unit
) {
    if (state.isSleeping) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable { onToggleSleep() },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Sleep", color = Color(0xFFF5F5F7), fontSize = 28.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                Text("Tap to wake", color = Color(0xFF98989D), fontSize = 14.sp)
            }
        }
        return
    }

    val lightBarColor = when (state.alertLevel) {
        AlertLevel.CAMERA_SPEEDING -> RedAlert
        AlertLevel.SPEEDING -> Color(settings.speedingColor.hex)
        AlertLevel.NONE -> Color(settings.idleColor.hex)
    }
    val ratio = if (state.postedLimitKmh != null && state.postedLimitKmh > 0) {
        (state.currentSpeedKmh / state.postedLimitKmh).toFloat().coerceIn(0f, 1.2f)
    } else 0f
    val speeding = state.alertLevel != AlertLevel.NONE
    val road = when {
        state.demoMode -> state.matchedRoadName
        state.linkedCarName == null && state.gpsStatus != GpsStatus.FIX_OK -> "Standing by"
        state.gpsStatus == GpsStatus.FIX_OK -> state.matchedRoadName
        state.gpsStatus == GpsStatus.NO_FIX -> "No fix"
        state.gpsStatus == GpsStatus.MISSING -> "GPS missing"
        else -> "Looking for a fix"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(lightBarColor)
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = state.currentSpeedKmh.roundToInt().toString(),
            fontSize = 92.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-2).sp,
            lineHeight = 84.sp,
            color = if (speeding) RedAlert else MaterialTheme.colorScheme.onBackground
        )
        Text(
            "KM/H",
            fontSize = 12.sp,
            letterSpacing = 2.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            LimitSign(limit = state.postedLimitKmh, level = state.alertLevel)
            Column(modifier = Modifier.weight(1f)) {
                Text(road, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                Text(
                    when {
                        state.schoolZoneActiveNow -> "School zone"
                        state.demoMode -> "Sample route"
                        state.linkedCarName != null -> state.linkedCarName
                        else -> "Posted limit"
                    },
                    fontSize = 12.sp,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!state.demoMode && state.linkedCarName == null && state.gpsStatus != GpsStatus.FIX_OK) {
                    Text(
                        "GPS starts when a saved car connects",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (state.gpsStatus == GpsStatus.WAITING) {
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { state.satelliteProgress },
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(99.dp)),
                color = MaterialTheme.colorScheme.onSurface,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
        }
        if (settings.speedBarPosition != SpeedBarPosition.OFF) {
            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = { ratio.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(99.dp)),
                color = if (speeding) RedAlert else MaterialTheme.colorScheme.onSurface,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatusCard(
                modifier = Modifier.weight(1f),
                title = "School",
                subtitle = when {
                    state.schoolZoneActiveNow -> "Active"
                    state.inSchoolZone -> "Outside hours"
                    else -> "Clear"
                },
                active = state.schoolZoneActiveNow,
                activeColor = AmberAlert,
                icon = { Icon(Icons.Default.School, contentDescription = null) }
            )
            StatusCard(
                modifier = Modifier.weight(1f),
                title = "Camera",
                subtitle = when {
                    state.inCameraZone -> "${state.cameraDistanceM ?: 0} m"
                    state.cameraDistanceM != null && state.cameraDistanceM <= 800 -> "Ahead ${state.cameraDistanceM} m"
                    else -> "Clear"
                },
                active = state.inCameraZone,
                activeColor = RedAlert,
                icon = { Icon(Icons.Default.CameraAlt, contentDescription = null) }
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            settings.soundMode.shortDesc,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SoundMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = settings.soundMode == mode,
                    onClick = { onSoundMode(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index, SoundMode.entries.size)
                ) {
                    Text(soundShort(mode), maxLines = 1, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = onTestSound, modifier = Modifier.weight(1f)) { Text("Test") }
            FilledTonalButton(onClick = onToggleDemo, modifier = Modifier.weight(1f)) {
                Text(if (state.demoMode) "Stop" else "Demo")
            }
            FilledTonalButton(onClick = onToggleSleep, modifier = Modifier.weight(1f)) { Text("Sleep") }
        }
    }
}

private fun soundShort(mode: SoundMode) = when (mode) {
    SoundMode.ALL_SOUNDS -> "All"
    SoundMode.SPEEDING_ALERTS -> "Speeding"
    SoundMode.DANGEROUS_ONLY -> "Cameras"
}

@Composable
private fun LimitSign(limit: Int?, level: AlertLevel) {
    val ring = when (level) {
        AlertLevel.CAMERA_SPEEDING -> RedAlert
        AlertLevel.SPEEDING -> AmberAlert
        AlertLevel.NONE -> Color(0xFFE10600)
    }
    Box(
        modifier = Modifier
            .size(92.dp)
            .clip(CircleShape)
            .background(Color.White)
            .border(8.dp, ring, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = limit?.toString() ?: "—",
            color = Color(0xFF111111),
            fontSize = if (limit != null && limit >= 100) 26.sp else 32.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun StatusCard(
    modifier: Modifier,
    title: String,
    subtitle: String,
    active: Boolean,
    activeColor: Color,
    icon: @Composable () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val ink = if (activeColor == AmberAlert) Color.Black else Color.White
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = if (active) activeColor else scheme.surfaceContainer,
            contentColor = if (active) ink else scheme.onSurface
        ),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    title,
                    fontSize = 12.sp,
                    color = if (active) ink.copy(alpha = 0.75f) else scheme.onSurfaceVariant
                )
                Text(
                    subtitle,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (active) ink else scheme.onSurface
                )
            }
        }
    }
}
