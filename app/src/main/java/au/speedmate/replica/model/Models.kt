package au.speedmate.replica.model

enum class AlertStyle(val label: String) {
    CHIME("Chime"),
    DOUBLE("Double beep"),
    PULSE("Radar pulse"),
    BELL("Bell"),
    TONE("Tone"),
    VOICE("Spoken")
}

enum class SoundMode(val label: String, val shortDesc: String) {
    ALL_SOUNDS("All sounds", "Spoken events, speeding tones & camera warnings"),
    SPEEDING_ALERTS("Speeding alerts", "Speeding tones & camera warnings only"),
    DANGEROUS_ONLY("Dangerous only", "Camera speeding warnings only (max volume)")
}

enum class DisplayTheme(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light")
}

enum class SpeedBarPosition(val label: String) {
    IN_SIGN("In sign"),
    BOTTOM("Bottom"),
    OFF("Off")
}

enum class TrackMode(val label: String, val ext: String) {
    OFF("Off", ""),
    GPX("GPX", "gpx"),
    PLT("PLT", "plt"),
    SMT("SMT", "smt")
}

enum class SleepMode(val label: String) {
    MANUAL("Manual"),
    GPS("GPS Auto")
}

enum class SpeechLanguage(val code: String, val label: String, val localeTag: String) {
    EN_AU("en-AU", "English (AU)", "en-AU"),
    ZH_CN("zh-CN", "中文 (Chinese)", "zh-CN"),
    JA_JP("ja-JP", "日本語 (Japanese)", "ja-JP"),
    KO_KR("ko-KR", "한국어 (Korean)", "ko-KR")
}

enum class LightBarPreset(val label: String, val hex: Long) {
    OFF("Off", 0xFF1E2228),
    BLUE("Cyan", 0xFF00B8D4),
    GREEN("Emerald", 0xFF22C55E),
    AMBER("Amber", 0xFFF59E0B),
    ORANGE("Signal Orange", 0xFFFF5A1F),
    RED("Red", 0xFFEF4444)
}

data class TermRange(
    val name: String,
    val startIso: String, // YYYY-MM-DD
    val endIso: String
)

data class SpeedMateSettings(
    // Sound & Alerts
    val soundMode: SoundMode = SoundMode.ALL_SOUNDS,
    val alertStyle: AlertStyle = AlertStyle.CHIME,
    val soundVolume: Int = 100,       // 0..100
    val generalAlerts: Boolean = true,
    val speedingVolume: Int = 50,     // 0..100
    val audioCooldownSec: Int = 10,   // 1..60
    val speedingToneHz: Int = 880,    // 400..2000
    val cameraToneHz: Int = 1320,     // 400..2400
    val idleColor: LightBarPreset = LightBarPreset.OFF,
    val speedingColor: LightBarPreset = LightBarPreset.AMBER,
    val speechLanguage: SpeechLanguage = SpeechLanguage.EN_AU,

    // Display
    val autoDayNight: Boolean = true,
    val displayBrightness: Int = 100, // 10..100 step 10
    val displayTheme: DisplayTheme = DisplayTheme.SYSTEM,
    val speedBarPosition: SpeedBarPosition = SpeedBarPosition.IN_SIGN,

    // Detection
    val speedThresholdKmh: Int = 0,     // -20..+20
    val cameraEnterSec: Int = 10,       // 1..60
    val cameraOutSec: Int = 6,          // 1..60
    val minCameraRadiusM: Int = 50,     // 1..1000

    // Zone Calendar (2026 NSW Eastern Division defaults)
    val activeWeekdays: Set<Int> = setOf(1, 2, 3, 4, 5), // 1=Mon .. 7=Sun
    val morningStart: String = "08:00",
    val morningEnd: String = "09:30",
    val afternoonStart: String = "14:30",
    val afternoonEnd: String = "16:00",
    val terms: List<TermRange> = default2026NswTerms(),

    // Track Log
    val trackMode: TrackMode = TrackMode.GPX,

    // Device & Sleep
    val deviceName: String = "SpeedMate-AU",
    val sleepMode: SleepMode = SleepMode.MANUAL,
    val gpsIdleMinutes: Int = 5,
    val gpsTriggerKmh: Int = 5,
    val wakeAddresses: Set<String> = emptySet()
)

fun default2026NswTerms(): List<TermRange> = listOf(
    TermRange("Term 1", "2026-02-02", "2026-04-02"),
    TermRange("Term 2", "2026-04-22", "2026-07-03"),
    TermRange("Term 3", "2026-07-21", "2026-09-25"),
    TermRange("Term 4", "2026-10-13", "2026-12-17")
)

data class RoadLimitEntry(
    val name: String,
    val lat: Double,
    val lon: Double,
    val radiusM: Double,
    val limitKmh: Int
)

data class SchoolZoneEntry(
    val name: String,
    val lat: Double,
    val lon: Double,
    val radiusM: Double,
    val schoolLimitKmh: Int
)

data class CameraEntry(
    val name: String,
    val lat: Double,
    val lon: Double,
    val type: String,
    val limitKmh: Int
)

enum class GpsStatus {
    WAITING,
    NO_FIX,
    FIX_OK,
    MISSING
}

enum class AlertLevel {
    NONE,
    SPEEDING,
    CAMERA_SPEEDING
}

data class DrivingUiState(
    val gpsStatus: GpsStatus = GpsStatus.WAITING,
    val satelliteProgress: Float = 0.25f,
    val currentSpeedKmh: Double = 0.0,
    val latitude: Double = -33.7042,
    val longitude: Double = 151.0991,
    val altitudeM: Double = 18.0,
    val postedLimitKmh: Int? = null,
    val effectiveLimitKmh: Int? = null,
    val matchedRoadName: String = "Waiting for GPS",
    val inSchoolZone: Boolean = false,
    val schoolZoneActiveNow: Boolean = false,
    val schoolZoneName: String? = null,
    val inCameraZone: Boolean = false,
    val cameraName: String? = null,
    val cameraDistanceM: Int? = null,
    val cameraApproachRadiusM: Int = 50,
    val alertLevel: AlertLevel = AlertLevel.NONE,
    val isNightMode: Boolean = false,
    val effectiveBrightnessPct: Int = 100,
    val isSleeping: Boolean = false,
    val demoMode: Boolean = false,
    val geoDbVersion: String = "2026.12-sample-nsw",
    val firmwareVersion: String = "1.5.3",
    val deviceHardwareVersion: String = "2.1.0",
    val lastAnnouncement: String? = null,
    val trackPointsSaved: Int = 0,
    val statusBanner: String? = null,
    val linkedCarName: String? = null
)

data class BleDeviceItem(
    val name: String,
    val address: String,
    val rssi: Int,
    val connected: Boolean = false
)

data class CameraHistoryEvent(
    val id: String,
    val timestampIso: String,
    val cameraName: String,
    val cameraType: String,
    val postedLimitKmh: Int,
    val entrySpeedKmh: Double,
    val peakSpeedKmh: Double,
    val closestDistanceM: Int,
    val wasSpeeding: Boolean,
    val lat: Double,
    val lon: Double
)

data class SpeedHistorySample(
    val timestampMs: Long,
    val timestampLabel: String,
    val speedKmh: Double,
    val postedLimitKmh: Int?,
    val roadName: String,
    val lat: Double,
    val lon: Double
)
