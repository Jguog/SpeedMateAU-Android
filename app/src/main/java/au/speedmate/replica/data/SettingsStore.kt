package au.speedmate.replica.data

import android.content.Context
import au.speedmate.replica.model.AlertStyle
import au.speedmate.replica.model.DisplayTheme
import au.speedmate.replica.model.LightBarPreset
import au.speedmate.replica.model.SleepMode
import au.speedmate.replica.model.SoundMode
import au.speedmate.replica.model.SpeechLanguage
import au.speedmate.replica.model.SpeedBarPosition
import au.speedmate.replica.model.SpeedMateSettings
import au.speedmate.replica.model.TermRange
import au.speedmate.replica.model.TrackMode
import au.speedmate.replica.model.default2026NswTerms
import org.json.JSONArray
import org.json.JSONObject

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("speedmate_settings_v1", Context.MODE_PRIVATE)

    fun load(): SpeedMateSettings {
        val raw = prefs.getString("json", null) ?: return SpeedMateSettings()
        return try {
            val o = JSONObject(raw)
            val wakeArr = o.optJSONArray("wakeAddresses")
            val wake = if (wakeArr != null) {
                buildSet { for (i in 0 until wakeArr.length()) add(wakeArr.getString(i)) }
            } else emptySet<String>()
            val daysArr = o.optJSONArray("activeWeekdays")
            val days = if (daysArr != null) {
                buildSet { for (i in 0 until daysArr.length()) add(daysArr.getInt(i)) }
            } else setOf(1, 2, 3, 4, 5)

            val termsArr = o.optJSONArray("terms")
            val terms = if (termsArr != null && termsArr.length() > 0) {
                buildList {
                    for (i in 0 until termsArr.length()) {
                        val t = termsArr.getJSONObject(i)
                        add(TermRange(t.getString("name"), t.getString("startIso"), t.getString("endIso")))
                    }
                }
            } else default2026NswTerms()

            SpeedMateSettings(
                soundMode = enumOrDefault(o.optString("soundMode"), SoundMode.ALL_SOUNDS),
                alertStyle = enumOrDefault(o.optString("alertStyle"), AlertStyle.CHIME),
                soundVolume = o.optInt("soundVolume", 100),
                generalAlerts = o.optBoolean("generalAlerts", true),
                speedingVolume = o.optInt("speedingVolume", 50),
                audioCooldownSec = o.optInt("audioCooldownSec", 10),
                speedingToneHz = o.optInt("speedingToneHz", 880),
                cameraToneHz = o.optInt("cameraToneHz", 1320),
                idleColor = enumOrDefault(o.optString("idleColor"), LightBarPreset.OFF),
                speedingColor = enumOrDefault(o.optString("speedingColor"), LightBarPreset.AMBER),
                speechLanguage = enumOrDefault(o.optString("speechLanguage"), SpeechLanguage.EN_AU),
                autoDayNight = o.optBoolean("autoDayNight", true),
                displayBrightness = o.optInt("displayBrightness", 100),
                displayTheme = enumOrDefault(o.optString("displayTheme"), DisplayTheme.SYSTEM),
                speedBarPosition = enumOrDefault(o.optString("speedBarPosition"), SpeedBarPosition.IN_SIGN),
                speedThresholdKmh = o.optInt("speedThresholdKmh", 0),
                cameraEnterSec = o.optInt("cameraEnterSec", 10),
                cameraOutSec = o.optInt("cameraOutSec", 6),
                minCameraRadiusM = o.optInt("minCameraRadiusM", 50),
                activeWeekdays = days,
                morningStart = o.optString("morningStart", "08:00"),
                morningEnd = o.optString("morningEnd", "09:30"),
                afternoonStart = o.optString("afternoonStart", "14:30"),
                afternoonEnd = o.optString("afternoonEnd", "16:00"),
                terms = terms,
                trackMode = enumOrDefault(o.optString("trackMode"), TrackMode.GPX),
                deviceName = o.optString("deviceName", "SpeedMate-AU"),
                sleepMode = enumOrDefault(o.optString("sleepMode"), SleepMode.MANUAL),
                gpsIdleMinutes = o.optInt("gpsIdleMinutes", 5),
                gpsTriggerKmh = o.optInt("gpsTriggerKmh", 5),
                wakeAddresses = wake
            )
        } catch (_: Exception) {
            SpeedMateSettings()
        }
    }

    fun save(s: SpeedMateSettings) {
        val o = JSONObject().apply {
            put("soundMode", s.soundMode.name)
            put("alertStyle", s.alertStyle.name)
            put("soundVolume", s.soundVolume)
            put("generalAlerts", s.generalAlerts)
            put("speedingVolume", s.speedingVolume)
            put("audioCooldownSec", s.audioCooldownSec)
            put("speedingToneHz", s.speedingToneHz)
            put("cameraToneHz", s.cameraToneHz)
            put("idleColor", s.idleColor.name)
            put("speedingColor", s.speedingColor.name)
            put("speechLanguage", s.speechLanguage.name)
            put("autoDayNight", s.autoDayNight)
            put("displayBrightness", s.displayBrightness)
            put("displayTheme", s.displayTheme.name)
            put("speedBarPosition", s.speedBarPosition.name)
            put("speedThresholdKmh", s.speedThresholdKmh)
            put("cameraEnterSec", s.cameraEnterSec)
            put("cameraOutSec", s.cameraOutSec)
            put("minCameraRadiusM", s.minCameraRadiusM)
            put("activeWeekdays", JSONArray(s.activeWeekdays.sorted()))
            put("morningStart", s.morningStart)
            put("morningEnd", s.morningEnd)
            put("afternoonStart", s.afternoonStart)
            put("afternoonEnd", s.afternoonEnd)
            put("terms", JSONArray().apply {
                s.terms.forEach { t ->
                    put(JSONObject().apply {
                        put("name", t.name)
                        put("startIso", t.startIso)
                        put("endIso", t.endIso)
                    })
                }
            })
            put("trackMode", s.trackMode.name)
            put("deviceName", s.deviceName)
            put("sleepMode", s.sleepMode.name)
            put("gpsIdleMinutes", s.gpsIdleMinutes)
            put("gpsTriggerKmh", s.gpsTriggerKmh)
            put("wakeAddresses", JSONArray(s.wakeAddresses.toList()))
        }
        prefs.edit().putString("json", o.toString()).apply()
    }

    fun reset(): SpeedMateSettings {
        val defaults = SpeedMateSettings()
        prefs.edit().clear().apply()
        save(defaults)
        return defaults
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T =
        runCatching { enumValueOf<T>(name) }.getOrDefault(default)
}
