package au.speedmate.replica.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import au.speedmate.replica.model.AlertStyle
import au.speedmate.replica.model.BleDeviceItem
import au.speedmate.replica.model.DisplayTheme
import au.speedmate.replica.model.DrivingUiState
import au.speedmate.replica.model.LightBarPreset
import au.speedmate.replica.model.SleepMode
import au.speedmate.replica.model.SoundMode
import au.speedmate.replica.model.SpeechLanguage
import au.speedmate.replica.model.SpeedBarPosition
import au.speedmate.replica.model.SpeedMateSettings
import au.speedmate.replica.model.TrackMode
import au.speedmate.replica.model.default2026NswTerms
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: SpeedMateSettings,
    state: DrivingUiState,
    storageSummary: String,
    bleDevices: List<BleDeviceItem>,
    pairedCars: List<BleDeviceItem>,
    onTestSound: (SpeedMateSettings) -> Unit,
    onApply: (SpeedMateSettings) -> Unit,
    onScanBle: () -> Unit,
    onStopBle: () -> Unit,
    onFormatStorage: () -> Unit,
    onResetFactory: () -> Unit
) {
    var draft by remember(settings) { mutableStateOf(settings) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showFormatDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Device Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        // 1. Sound & Alerts
        SettingsSection("Sound & Alerts") {
            Text("Sound Mode", fontWeight = FontWeight.Medium, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SoundMode.entries.forEach { mode ->
                    FilterChip(
                        selected = draft.soundMode == mode,
                        onClick = {
                            val next = draft.copy(soundMode = mode)
                            draft = next
                            onApply(next)
                        },
                        label = { Text(mode.label, fontSize = 12.sp) }
                    )
                }
            }
            Text("Camera speeding warnings always play at max volume.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))

            Text("Alert sound", fontWeight = FontWeight.Medium, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AlertStyle.entries.forEach { style ->
                    FilterChip(
                        selected = draft.alertStyle == style,
                        onClick = {
                            val next = draft.copy(alertStyle = style)
                            draft = next
                            onApply(next)
                            onTestSound(next)
                        },
                        label = { Text(style.label, fontSize = 12.sp) }
                    )
                }
            }
            if (draft.alertStyle == AlertStyle.TONE) {
                SliderRow("Tone pitch", draft.speedingToneHz, 400f..2000f, " Hz") { draft = draft.copy(speedingToneHz = it) }
            }
            Button(onClick = { onTestSound(draft) }) { Text("Test sound") }

            SliderRow("Sound volume", draft.soundVolume, 0f..100f, "%") { draft = draft.copy(soundVolume = it) }
            SliderRow("Speeding volume", draft.speedingVolume, 0f..100f, "%") { draft = draft.copy(speedingVolume = it) }
            SliderRow("Audio cooldown", draft.audioCooldownSec, 1f..60f, " s") { draft = draft.copy(audioCooldownSec = it) }

            SwitchRow("General alerts", draft.generalAlerts) { draft = draft.copy(generalAlerts = it) }

            Text("Idle Light Bar Color", fontWeight = FontWeight.Medium, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LightBarPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = draft.idleColor == preset,
                        onClick = { draft = draft.copy(idleColor = preset) },
                        label = { Text(preset.label, fontSize = 11.sp) }
                    )
                }
            }

            Text("Speeding Light Bar Color", fontWeight = FontWeight.Medium, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LightBarPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = draft.speedingColor == preset,
                        onClick = { draft = draft.copy(speedingColor = preset) },
                        label = { Text(preset.label, fontSize = 11.sp) }
                    )
                }
            }

            Text("Speech Language Pack", fontWeight = FontWeight.Medium, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SpeechLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = draft.speechLanguage == lang,
                        onClick = { draft = draft.copy(speechLanguage = lang) },
                        label = { Text(lang.label, fontSize = 11.sp) }
                    )
                }
            }
        }

        // 2. Display
        SettingsSection("Display") {
            SwitchRow("Auto day/night mode (solar)", draft.autoDayNight) { draft = draft.copy(autoDayNight = it) }
            SliderRow("Daytime brightness", draft.displayBrightness, 10f..100f, "%") {
                val stepped = ((it / 10.0).roundToInt() * 10).coerceIn(10, 100)
                draft = draft.copy(displayBrightness = stepped)
            }
            Text("Display theme", fontWeight = FontWeight.Medium, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DisplayTheme.entries.forEach { theme ->
                    FilterChip(
                        selected = draft.displayTheme == theme,
                        onClick = { draft = draft.copy(displayTheme = theme) },
                        label = { Text(theme.label) }
                    )
                }
            }
            Text("Speed bar position", fontWeight = FontWeight.Medium, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpeedBarPosition.entries.forEach { pos ->
                    FilterChip(
                        selected = draft.speedBarPosition == pos,
                        onClick = { draft = draft.copy(speedBarPosition = pos) },
                        label = { Text(pos.label) }
                    )
                }
            }
        }

        // 3. Detection
        SettingsSection("Detection") {
            SliderRow("Speed threshold offset", draft.speedThresholdKmh, -20f..20f, " km/h") { draft = draft.copy(speedThresholdKmh = it) }
            SliderRow("Camera enter lead time", draft.cameraEnterSec, 1f..60f, " s") { draft = draft.copy(cameraEnterSec = it) }
            SliderRow("Camera out hold time", draft.cameraOutSec, 1f..60f, " s") { draft = draft.copy(cameraOutSec = it) }
            SliderRow("Min camera zone radius", draft.minCameraRadiusM, 1f..1000f, " m") { draft = draft.copy(minCameraRadiusM = it) }
        }

        // 4. School-Zone Calendar (2026 NSW)
        SettingsSection("Zone Calendar (2026 NSW)") {
            val dayLabels = listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                dayLabels.forEach { (num, label) ->
                    FilterChip(
                        selected = num in draft.activeWeekdays,
                        onClick = {
                            val next = draft.activeWeekdays.toMutableSet()
                            if (!next.add(num)) next.remove(num)
                            draft = draft.copy(activeWeekdays = next)
                        },
                        label = { Text(label, fontSize = 11.sp) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft.morningStart,
                    onValueChange = { draft = draft.copy(morningStart = it) },
                    label = { Text("AM Start") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                OutlinedTextField(
                    value = draft.morningEnd,
                    onValueChange = { draft = draft.copy(morningEnd = it) },
                    label = { Text("AM End") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft.afternoonStart,
                    onValueChange = { draft = draft.copy(afternoonStart = it) },
                    label = { Text("PM Start") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                OutlinedTextField(
                    value = draft.afternoonEnd,
                    onValueChange = { draft = draft.copy(afternoonEnd = it) },
                    label = { Text("PM End") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }
            draft.terms.forEachIndexed { idx, term ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(term.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(end = 4.dp))
                    OutlinedTextField(
                        value = term.startIso,
                        onValueChange = { v ->
                            val updated = draft.terms.toMutableList()
                            updated[idx] = term.copy(startIso = v)
                            draft = draft.copy(terms = updated)
                        },
                        label = { Text("Start") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = term.endIso,
                        onValueChange = { v ->
                            val updated = draft.terms.toMutableList()
                            updated[idx] = term.copy(endIso = v)
                            draft = draft.copy(terms = updated)
                        },
                        label = { Text("End") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }
            TextButton(onClick = { draft = draft.copy(terms = default2026NswTerms()) }) {
                Text("Reset 2026 NSW Eastern Term Dates")
            }
        }

        // 5. Track Recording & Storage
        SettingsSection("Track Log & Storage") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TrackMode.entries.forEach { mode ->
                    FilterChip(
                        selected = draft.trackMode == mode,
                        onClick = { draft = draft.copy(trackMode = mode) },
                        label = { Text(mode.label) }
                    )
                }
            }
            Text("Storage: $storageSummary (${state.trackPointsSaved} points this session)", fontSize = 12.sp)
            OutlinedButton(onClick = { showFormatDialog = true }) {
                Text("Format / Clear TrkLogs")
            }
        }

        // 6. Device, Sleep & Bluetooth Companion
        SettingsSection("Device & Bluetooth") {
            OutlinedTextField(
                value = draft.deviceName,
                onValueChange = { draft = draft.copy(deviceName = it) },
                label = { Text("Device Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SleepMode.entries.forEach { sm ->
                    FilterChip(
                        selected = draft.sleepMode == sm,
                        onClick = { draft = draft.copy(sleepMode = sm) },
                        label = { Text(sm.label) }
                    )
                }
            }
            SliderRow("GPS idle sleep", draft.gpsIdleMinutes, 1f..30f, " min") { draft = draft.copy(gpsIdleMinutes = it) }
            SliderRow("GPS wake trigger", draft.gpsTriggerKmh, 1f..20f, " km/h") { draft = draft.copy(gpsTriggerKmh = it) }

            Text(
                "Saved cars start GPS and alerts, then turn them off when the car disconnects.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (pairedCars.isEmpty()) {
                Text(
                    "No paired cars yet. Pair one in Android Bluetooth settings.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            pairedCars.forEach { car ->
                SwitchRow("Wake with ${car.name}", car.address in draft.wakeAddresses) { on ->
                    draft = draft.copy(
                        wakeAddresses = if (on) draft.wakeAddresses + car.address else draft.wakeAddresses - car.address
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onScanBle) { Text("Scan BLE") }
                OutlinedButton(onClick = onStopBle) { Text("Stop") }
            }
            bleDevices.forEach { dev ->
                Text("• ${dev.name} (${dev.address}) ${dev.rssi} dBm", fontSize = 12.sp)
            }
        }

        // 7. About
        SettingsSection("About") {
            Text("Firmware: ${state.firmwareVersion} · Device: ${state.deviceHardwareVersion}", fontSize = 13.sp)
            Text("GeoDB: ${state.geoDbVersion}", fontSize = 13.sp)
            Text("Language Pack: ${draft.speechLanguage.label}", fontSize = 13.sp)
            Text(
                "Driver aid only. Always follow posted signs, roadworks limits and police directions.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
        }

        Button(
            onClick = { onApply(draft) },
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("Apply Settings", fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = { showResetDialog = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Reset to Factory Defaults", color = RedAlert)
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset to factory defaults?") },
            text = { Text("This erases saved settings, device name, and calendar edits.") },
            confirmButton = {
                TextButton(onClick = {
                    showResetDialog = false
                    onResetFactory()
                }) { Text("RESET", color = RedAlert) }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showFormatDialog) {
        AlertDialog(
            onDismissRequest = { showFormatDialog = false },
            title = { Text("Format TrkLogs storage?") },
            text = { Text("All recorded GPX, PLT, and SMT track files will be deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    showFormatDialog = false
                    onFormatStorage()
                }) { Text("CONFIRM", color = RedAlert) }
            },
            dismissButton = {
                TextButton(onClick = { showFormatDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp)
            HorizontalDivider()
            content()
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Int,
    range: ClosedFloatingPointRange<Float>,
    unit: String,
    onChange: (Int) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 13.sp)
            Text("$value$unit", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.toFloat().coerceIn(range.start, range.endInclusive),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = range
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
