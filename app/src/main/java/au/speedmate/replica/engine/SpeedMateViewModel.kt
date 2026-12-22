package au.speedmate.replica.engine

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import au.speedmate.replica.data.GeoDbRepository
import au.speedmate.replica.data.HistoryStore
import au.speedmate.replica.data.SettingsStore
import au.speedmate.replica.data.TrackRecorder
import au.speedmate.replica.model.AlertLevel
import au.speedmate.replica.model.BleDeviceItem
import au.speedmate.replica.model.CameraEntry
import au.speedmate.replica.model.CameraHistoryEvent
import au.speedmate.replica.model.DrivingUiState
import au.speedmate.replica.model.GpsStatus
import au.speedmate.replica.model.SoundMode
import au.speedmate.replica.model.SpeedHistorySample
import au.speedmate.replica.model.SpeedMateSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

class SpeedMateViewModel(app: Application) : AndroidViewModel(app), LocationListener {
    private val settingsStore = SettingsStore(app)
    private val historyStore = HistoryStore(app)
    private val geoDb = GeoDbRepository(app)
    val trackRecorder = TrackRecorder(app)
    private val alertEngine = AlertEngine(app)
    private val bleManager = BleCompanionManager(app)
    private val locationManager = app.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private val _settings = MutableStateFlow(settingsStore.load())
    val settings: StateFlow<SpeedMateSettings> = _settings.asStateFlow()

    private val _uiState = MutableStateFlow(
        DrivingUiState(
            geoDbVersion = geoDb.version,
            statusBanner = geoDb.loadError
        )
    )
    val uiState: StateFlow<DrivingUiState> = _uiState.asStateFlow()

    private val _bleDevices = MutableStateFlow<List<BleDeviceItem>>(emptyList())
    val bleDevices: StateFlow<List<BleDeviceItem>> = _bleDevices.asStateFlow()

    private val _cameraHistory = MutableStateFlow(historyStore.loadCameraHistory())
    val cameraHistory: StateFlow<List<CameraHistoryEvent>> = _cameraHistory.asStateFlow()

    private val _speedHistory = MutableStateFlow(historyStore.loadSpeedHistory())
    val speedHistory: StateFlow<List<SpeedHistorySample>> = _speedHistory.asStateFlow()

    val loadedCameras: List<CameraEntry> get() = geoDb.cameras.toList()

    private var demoJob: Job? = null
    private var lastCameraAnnounced: String? = null
    private var lastSchoolAnnounced: String? = null
    private var cameraEncounterActive = false
    private var activeEncounter: CameraHistoryEvent? = null
    private var lastSpeedSampleMs: Long = 0L

    private val isoFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

    @SuppressLint("MissingPermission")
    fun startGpsUpdates() {
        if (_uiState.value.demoMode) return
        val hasGps = locationManager.allProviders.contains(LocationManager.GPS_PROVIDER)
        if (!hasGps) {
            _uiState.update { it.copy(gpsStatus = GpsStatus.MISSING, matchedRoadName = "GPS MISSING") }
            return
        }
        runCatching {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 1f, this)
            _uiState.update { it.copy(gpsStatus = GpsStatus.WAITING, satelliteProgress = 0.4f) }
        }.onFailure {
            _uiState.update { it.copy(gpsStatus = GpsStatus.NO_FIX, matchedRoadName = "NO GPS FIX") }
        }
    }

    fun stopGpsUpdates() {
        runCatching { locationManager.removeUpdates(this) }
    }

    override fun onLocationChanged(location: Location) {
        if (_uiState.value.demoMode) return
        val speedKmh = if (location.hasSpeed()) location.speed * 3.6 else 0.0
        processFix(location.latitude, location.longitude, location.altitude, speedKmh)
    }

    fun setDemoMode(enabled: Boolean) {
        demoJob?.cancel()
        if (enabled) {
            stopGpsUpdates()
            _uiState.update { it.copy(demoMode = true, statusBanner = "Demo drive active (Hornsby / Sydney)") }
            demoJob = viewModelScope.launch {
                val route = listOf(
                    Triple(-33.7082, 151.1010, 38.0), // Near Hornsby South School Zone
                    Triple(-33.7072, 151.1006, 48.0), // Speeding in school zone
                    Triple(-33.7042, 151.0991, 62.0), // Pacific Hwy 60 km/h
                    Triple(-33.7034, 151.0987, 68.0), // Approaching camera, speeding!
                    Triple(-33.7030, 151.0985, 56.0), // Slowing at camera
                    Triple(-33.8490, 151.2112, 74.0)  // Harbour Bridge approach
                )
                var idx = 0
                while (true) {
                    val (lat, lon, spd) = route[idx % route.size]
                    processFix(lat, lon, 24.0, spd)
                    idx++
                    delay(2800L)
                }
            }
        } else {
            flushActiveEncounter()
            _uiState.update { it.copy(demoMode = false, statusBanner = null, gpsStatus = GpsStatus.WAITING) }
            startGpsUpdates()
        }
    }

    fun processFix(lat: Double, lon: Double, altM: Double, speedKmh: Double) {
        val s = _settings.value
        val nowDt = LocalDateTime.now()
        val nowMs = System.currentTimeMillis()
        val roadMatch = geoDb.findNearestRoad(lat, lon)
        val schoolMatch = geoDb.findNearestSchoolZone(lat, lon)
        val camMatch = geoDb.findNearestCamera(lat, lon)

        val schoolActiveNow = alertEngine.isSchoolZoneActive(s, nowDt)
        val inSchoolZone = schoolMatch != null
        val postedLimit = when {
            inSchoolZone && schoolActiveNow -> schoolMatch!!.first.schoolLimitKmh
            roadMatch != null -> roadMatch.first.limitKmh
            else -> null
        }

        val speedMs = speedKmh / 3.6
        val enterRadius = max(speedMs * s.cameraEnterSec, s.minCameraRadiusM.toDouble())
        val outRadius = max(speedMs * s.cameraOutSec, s.minCameraRadiusM.toDouble())

        val camDist = camMatch?.second?.roundToInt()
        val inCameraZone = if (camMatch != null) {
            val threshold = if (cameraEncounterActive) max(enterRadius, outRadius) else enterRadius
            val hit = camMatch.second <= threshold
            cameraEncounterActive = hit
            hit
        } else {
            cameraEncounterActive = false
            false
        }

        val alertThreshold = postedLimit?.plus(s.speedThresholdKmh)
        val isSpeeding = alertThreshold != null && speedKmh > alertThreshold + 0.1

        // Track camera encounter history with entry speed, peak GPS speed, and closest distance
        if (inCameraZone && camMatch != null) {
            val cam = camMatch.first
            val distInt = camDist ?: 0
            val cur = activeEncounter
            if (cur == null || cur.cameraName != cam.name) {
                flushActiveEncounter()
                val evt = CameraHistoryEvent(
                    id = UUID.randomUUID().toString(),
                    timestampIso = nowDt.format(isoFormatter),
                    cameraName = cam.name,
                    cameraType = cam.type,
                    postedLimitKmh = cam.limitKmh,
                    entrySpeedKmh = speedKmh,
                    peakSpeedKmh = speedKmh,
                    closestDistanceM = distInt,
                    wasSpeeding = isSpeeding,
                    lat = cam.lat,
                    lon = cam.lon
                )
                activeEncounter = evt
                upsertCameraHistory(evt)
            } else {
                val updated = cur.copy(
                    peakSpeedKmh = max(cur.peakSpeedKmh, speedKmh),
                    closestDistanceM = minOf(cur.closestDistanceM, distInt),
                    wasSpeeding = cur.wasSpeeding || isSpeeding
                )
                activeEncounter = updated
                upsertCameraHistory(updated)
            }
        } else if (activeEncounter != null) {
            flushActiveEncounter()
        }

        // Record GPS speed sample every 2s (or immediately in demo mode)
        val sampleIntervalMs = if (_uiState.value.demoMode) 500L else 2000L
        if (nowMs - lastSpeedSampleMs >= sampleIntervalMs) {
            lastSpeedSampleMs = nowMs
            val sample = SpeedHistorySample(
                timestampMs = nowMs,
                timestampLabel = nowDt.format(timeFormatter),
                speedKmh = speedKmh,
                postedLimitKmh = postedLimit,
                roadName = roadMatch?.first?.name ?: "Unmapped road",
                lat = lat,
                lon = lon
            )
            _speedHistory.update { old ->
                val next = (listOf(sample) + old).take(1000)
                historyStore.saveSpeedHistory(next)
                next
            }
        }

        if (inCameraZone && camMatch?.first?.name != lastCameraAnnounced) {
            lastCameraAnnounced = camMatch?.first?.name
            alertEngine.speakEvent("Speed camera ahead, ${camDist ?: 0} metres", s)
        } else if (!inCameraZone) {
            lastCameraAnnounced = null
        }

        if (inSchoolZone && schoolActiveNow && schoolMatch?.first?.name != lastSchoolAnnounced) {
            lastSchoolAnnounced = schoolMatch?.first?.name
            alertEngine.speakEvent("Active school zone. Speed limit 40.", s)
        } else if (!inSchoolZone) {
            lastSchoolAnnounced = null
        }

        val alertLevel = when {
            isSpeeding && inCameraZone -> AlertLevel.CAMERA_SPEEDING
            isSpeeding -> AlertLevel.SPEEDING
            else -> AlertLevel.NONE
        }

        if (alertLevel != AlertLevel.NONE) {
            alertEngine.playSpeedingWarning(s, isCameraZone = alertLevel == AlertLevel.CAMERA_SPEEDING)
        }

        val night = s.autoDayNight && alertEngine.isNightTime(lat, nowDt)
        val brightness = if (night) (s.displayBrightness * 0.2f).roundToInt().coerceAtLeast(10) else s.displayBrightness

        trackRecorder.recordPoint(s.trackMode, lat, lon, altM, speedKmh)

        _uiState.update {
            it.copy(
                gpsStatus = GpsStatus.FIX_OK,
                satelliteProgress = 1f,
                currentSpeedKmh = speedKmh,
                latitude = lat,
                longitude = lon,
                altitudeM = altM,
                postedLimitKmh = postedLimit,
                effectiveLimitKmh = alertThreshold,
                matchedRoadName = roadMatch?.first?.name ?: "Unmapped road",
                inSchoolZone = inSchoolZone,
                schoolZoneActiveNow = inSchoolZone && schoolActiveNow,
                schoolZoneName = schoolMatch?.first?.name,
                inCameraZone = inCameraZone,
                cameraName = if (inCameraZone || (camDist != null && camDist <= 800)) camMatch?.first?.name else null,
                cameraDistanceM = camDist,
                cameraApproachRadiusM = enterRadius.roundToInt(),
                alertLevel = alertLevel,
                isNightMode = night,
                effectiveBrightnessPct = brightness,
                trackPointsSaved = trackRecorder.pointsRecorded
            )
        }
    }

    private fun upsertCameraHistory(evt: CameraHistoryEvent) {
        _cameraHistory.update { old ->
            val idx = old.indexOfFirst { it.id == evt.id }
            val next = if (idx >= 0) {
                old.toMutableList().apply { set(idx, evt) }
            } else {
                listOf(evt) + old
            }.take(500)
            historyStore.saveCameraHistory(next)
            next
        }
    }

    private fun flushActiveEncounter() {
        activeEncounter?.let { upsertCameraHistory(it) }
        activeEncounter = null
    }

    fun exportHistoryCsv() {
        val msg = historyStore.exportCsv(_cameraHistory.value, _speedHistory.value)
        _uiState.update { it.copy(statusBanner = msg) }
    }

    fun clearHistory() {
        activeEncounter = null
        historyStore.clearAll()
        _cameraHistory.value = emptyList()
        _speedHistory.value = emptyList()
        _uiState.update { it.copy(statusBanner = "Camera & GPS speed history cleared") }
    }

    fun cycleSoundMode() {
        val modes = SoundMode.entries
        val next = modes[(modes.indexOf(_settings.value.soundMode) + 1) % modes.size]
        updateSettings(_settings.value.copy(soundMode = next))
    }

    fun testAlert(settings: SpeedMateSettings = _settings.value) {
        alertEngine.playTest(settings)
    }

    fun onCarLink(address: String, name: String?, connected: Boolean) {
        if (address !in _settings.value.wakeAddresses) return
        if (connected) {
            _uiState.update { it.copy(linkedCarName = name ?: address) }
            if (!_uiState.value.demoMode) startGpsUpdates()
        } else {
            stopGpsUpdates()
            _uiState.update { it.copy(linkedCarName = null, gpsStatus = GpsStatus.WAITING, matchedRoadName = "Standing by") }
        }
    }

    fun bondedCars(): List<BleDeviceItem> = bleManager.bondedCars()

    fun refreshBluetoothLink() {
        val name = bleManager.connectedWakeName(_settings.value.wakeAddresses)
        if (name != null) {
            _uiState.update { it.copy(linkedCarName = name) }
            if (!_uiState.value.demoMode) startGpsUpdates()
        } else if (_uiState.value.linkedCarName != null) {
            stopGpsUpdates()
            _uiState.update { it.copy(linkedCarName = null, gpsStatus = GpsStatus.WAITING, matchedRoadName = "Standing by") }
        }
    }

    fun toggleSleep() {
        _uiState.update { it.copy(isSleeping = !it.isSleeping) }
    }

    fun updateSettings(newSettings: SpeedMateSettings) {
        _settings.value = newSettings
        settingsStore.save(newSettings)
        alertEngine.setLanguage(newSettings.speechLanguage.localeTag)
        refreshBluetoothLink()
    }

    fun resetFactoryDefaults() {
        val defaults = settingsStore.reset()
        _settings.value = defaults
        _uiState.update { it.copy(statusBanner = "Factory defaults restored") }
    }

    fun formatSdStorage() {
        trackRecorder.formatStorage()
        _uiState.update { it.copy(trackPointsSaved = 0, statusBanner = "TrkLogs storage cleared") }
    }

    fun scanBleDevices() {
        _bleDevices.value = emptyList()
        bleManager.startScan(
            onDeviceFound = { dev ->
                _bleDevices.update { list ->
                    if (list.any { it.address == dev.address }) list else list + dev
                }
            },
            onError = { msg -> _uiState.update { it.copy(statusBanner = msg) } }
        )
    }

    fun stopBleScan() = bleManager.stopScan()

    fun clearBanner() = _uiState.update { it.copy(statusBanner = null) }

    override fun onCleared() {
        super.onCleared()
        flushActiveEncounter()
        demoJob?.cancel()
        stopGpsUpdates()
        stopBleScan()
        alertEngine.shutdown()
    }
}
