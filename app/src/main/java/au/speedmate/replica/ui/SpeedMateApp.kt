package au.speedmate.replica.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import au.speedmate.replica.engine.SpeedMateViewModel
import au.speedmate.replica.model.DisplayTheme

@Composable
fun SpeedMateApp(viewModel: SpeedMateViewModel) {
    val settings by viewModel.settings.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val bleDevices by viewModel.bleDevices.collectAsState()
    val cameraHistory by viewModel.cameraHistory.collectAsState()
    val speedHistory by viewModel.speedHistory.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }

    val systemDark = isSystemInDarkTheme()
    val useDark = when (settings.displayTheme) {
        DisplayTheme.SYSTEM -> systemDark
        DisplayTheme.DARK -> true
        DisplayTheme.LIGHT -> false
    }

    SpeedMateTheme(darkTheme = useDark) {
        Scaffold(
            bottomBar = {
                val pill = RoundedCornerShape(percent = 50)
                NavigationBar(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp)
                        .shadow(8.dp, pill)
                        .clip(pill),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 0.dp,
                    windowInsets = WindowInsets(0)
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.Speed, contentDescription = null) },
                        label = { Text("Drive") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.History, contentDescription = null) },
                        label = { Text("History") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text("Settings") }
                    )
                }
            }
        ) { padding ->
            Box(modifier = Modifier.padding(padding)) {
                when (selectedTab) {
                    0 -> DrivingScreen(
                        state = uiState,
                        settings = settings,
                        onSoundMode = { mode -> viewModel.updateSettings(settings.copy(soundMode = mode)) },
                        onTestSound = viewModel::testAlert,
                        onToggleDemo = { viewModel.setDemoMode(!uiState.demoMode) },
                        onToggleSleep = viewModel::toggleSleep
                    )
                    1 -> HistoryScreen(
                        uiState = uiState,
                        cameraHistory = cameraHistory,
                        speedHistory = speedHistory,
                        loadedCameras = viewModel.loadedCameras,
                        onExportCsv = viewModel::exportHistoryCsv,
                        onClearHistory = viewModel::clearHistory
                    )
                    else -> SettingsScreen(
                        settings = settings,
                        state = uiState,
                        storageSummary = viewModel.trackRecorder.storageSummary(),
                        bleDevices = bleDevices,
                        pairedCars = viewModel.bondedCars(),
                        onTestSound = viewModel::testAlert,
                        onApply = viewModel::updateSettings,
                        onScanBle = viewModel::scanBleDevices,
                        onStopBle = viewModel::stopBleScan,
                        onFormatStorage = viewModel::formatSdStorage,
                        onResetFactory = viewModel::resetFactoryDefaults
                    )
                }
            }
        }
    }
}
