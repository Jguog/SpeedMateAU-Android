package au.speedmate.replica.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import au.speedmate.replica.model.AlertLevel
import au.speedmate.replica.model.DrivingUiState
import au.speedmate.replica.model.GpsStatus
import au.speedmate.replica.model.SoundMode
import au.speedmate.replica.model.SpeedBarPosition
import au.speedmate.replica.model.SpeedMateSettings
import kotlin.math.roundToInt

@Composable
fun DrivingScreen(
    state: DrivingUiState,
    settings: SpeedMateSettings,
    onCycleSoundMode: () -> Unit,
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
                Text("SLEEP MODE", color = Color(0xFF4B5563), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("Tap to wake SpeedMate", color = Color(0xFF6B7280), fontSize = 13.sp)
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Light Bar Indicator (matches SpeedMate top hardware LED bar)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(lightBarColor)
        )

        // GPS Status / Road label
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = when {
                    state.demoMode -> state.matchedRoadName
                    state.linkedCarName == null && state.gpsStatus != GpsStatus.FIX_OK -> "Standing by"
                    state.gpsStatus == GpsStatus.FIX_OK -> state.matchedRoadName
                    state.gpsStatus == GpsStatus.NO_FIX -> "No fix"
                    state.gpsStatus == GpsStatus.MISSING -> "GPS missing"
                    else -> "Looking for a fix"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            if (state.gpsStatus == GpsStatus.WAITING) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { state.satelliteProgress },
                    modifier = Modifier.fillMaxWidth(0.6f).height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = SignalOrange
                )
            }
            if (state.linkedCarName != null) {
                Text(state.linkedCarName, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (!state.demoMode && state.gpsStatus != GpsStatus.FIX_OK) {
                Text(
                    "GPS starts when a saved car connects",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state.demoMode) {
                Text(
                    "DEMO ROUTE ACTIVE",
                    color = SignalOrange,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Giant Road Sign Speed Limit Circle (displays limit, NOT vehicle speed)
        Box(
            modifier = Modifier
                .size(230.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(
                    width = 18.dp,
                    color = when (state.alertLevel) {
                        AlertLevel.CAMERA_SPEEDING -> RedAlert
                        AlertLevel.SPEEDING -> AmberAlert
                        AlertLevel.NONE -> Color(0xFFDC2626)
                    },
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = state.postedLimitKmh?.toString() ?: "--",
                    color = Color(0xFF111827),
                    fontSize = 86.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 86.sp
                )
                if (settings.speedBarPosition == SpeedBarPosition.IN_SIGN) {
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { ratio.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .width(120.dp)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp)),
                        color = when (state.alertLevel) {
                            AlertLevel.CAMERA_SPEEDING -> RedAlert
                            AlertLevel.SPEEDING -> AmberAlert
                            AlertLevel.NONE -> Color(0xFF16A34A)
                        },
                        trackColor = Color(0xFFE5E7EB)
                    )
                }
            }
        }

        // Current GPS Vehicle Speed readout
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.Center) {
            Text(
                text = state.currentSpeedKmh.roundToInt().toString(),
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold,
                color = if (state.alertLevel != AlertLevel.NONE) RedAlert else MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "km/h",
                fontSize = 18.sp,
                modifier = Modifier.padding(bottom = 10.dp),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
            )
        }

        if (settings.speedBarPosition == SpeedBarPosition.BOTTOM) {
            LinearProgressIndicator(
                progress = { ratio.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp)),
                color = when (state.alertLevel) {
                    AlertLevel.CAMERA_SPEEDING -> RedAlert
                    AlertLevel.SPEEDING -> AmberAlert
                    AlertLevel.NONE -> Color(0xFF16A34A)
                }
            )
        }

        // School Zone & Camera Indicators
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatusCard(
                modifier = Modifier.weight(1f),
                title = "School Zone",
                subtitle = when {
                    state.schoolZoneActiveNow -> "ACTIVE NOW"
                    state.inSchoolZone -> "Inactive hrs"
                    else -> "Clear"
                },
                active = state.schoolZoneActiveNow,
                activeColor = AmberAlert,
                icon = { Icon(Icons.Default.School, contentDescription = null, tint = if (state.schoolZoneActiveNow) Color.Black else MaterialTheme.colorScheme.onSurface) }
            )
            StatusCard(
                modifier = Modifier.weight(1f),
                title = "Camera",
                subtitle = when {
                    state.inCameraZone -> "IN ZONE ${state.cameraDistanceM ?: 0} m"
                    state.cameraDistanceM != null && state.cameraDistanceM <= 800 -> "Ahead ${state.cameraDistanceM} m"
                    else -> "Clear"
                },
                active = state.inCameraZone,
                activeColor = RedAlert,
                icon = { Icon(Icons.Default.CameraAlt, contentDescription = null, tint = if (state.inCameraZone) Color.White else MaterialTheme.colorScheme.onSurface) }
            )
        }

        // Bottom quick buttons (mirroring hardware Select / Down buttons)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onCycleSoundMode,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Icon(
                    imageVector = when (settings.soundMode) {
                        SoundMode.DANGEROUS_ONLY -> Icons.Default.NotificationsOff
                        SoundMode.SPEEDING_ALERTS -> Icons.Default.Warning
                        SoundMode.ALL_SOUNDS -> Icons.AutoMirrored.Filled.VolumeUp
                    },
                    contentDescription = null,
                    tint = SignalOrange,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    settings.soundMode.label,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(onClick = onTestSound) {
                Text("Test", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = onToggleDemo,
                border = BorderStroke(1.dp, if (state.demoMode) SignalOrange else MaterialTheme.colorScheme.outline)
            ) {
                Icon(Icons.Default.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (state.demoMode) "Stop Demo" else "Demo", fontSize = 12.sp)
            }
            OutlinedButton(onClick = onToggleSleep) {
                Text("Sleep", fontSize = 12.sp)
            }
        }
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
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = if (active) activeColor else MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    color = if (active && activeColor == AmberAlert) Color.Black else if (active) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (active && activeColor == AmberAlert) Color.Black else if (active) Color.White else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
