package au.speedmate.replica.data

import android.content.Context
import au.speedmate.replica.model.CameraHistoryEvent
import au.speedmate.replica.model.SpeedHistorySample
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class HistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("speedmate_history_v1", Context.MODE_PRIVATE)
    private val exportDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "TrkLogs").apply {
        mkdirs()
    }

    fun loadCameraHistory(): List<CameraHistoryEvent> {
        val raw = prefs.getString("camera_events", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        CameraHistoryEvent(
                            id = o.optString("id"),
                            timestampIso = o.optString("timestampIso"),
                            cameraName = o.optString("cameraName"),
                            cameraType = o.optString("cameraType"),
                            postedLimitKmh = o.optInt("postedLimitKmh"),
                            entrySpeedKmh = o.optDouble("entrySpeedKmh"),
                            peakSpeedKmh = o.optDouble("peakSpeedKmh"),
                            closestDistanceM = o.optInt("closestDistanceM"),
                            wasSpeeding = o.optBoolean("wasSpeeding"),
                            lat = o.optDouble("lat"),
                            lon = o.optDouble("lon")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveCameraHistory(list: List<CameraHistoryEvent>) {
        val trimmed = list.take(500)
        val arr = JSONArray().apply {
            trimmed.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("timestampIso", e.timestampIso)
                    put("cameraName", e.cameraName)
                    put("cameraType", e.cameraType)
                    put("postedLimitKmh", e.postedLimitKmh)
                    put("entrySpeedKmh", e.entrySpeedKmh)
                    put("peakSpeedKmh", e.peakSpeedKmh)
                    put("closestDistanceM", e.closestDistanceM)
                    put("wasSpeeding", e.wasSpeeding)
                    put("lat", e.lat)
                    put("lon", e.lon)
                })
            }
        }
        prefs.edit().putString("camera_events", arr.toString()).apply()
    }

    fun loadSpeedHistory(): List<SpeedHistorySample> {
        val raw = prefs.getString("speed_samples", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        SpeedHistorySample(
                            timestampMs = o.optLong("timestampMs"),
                            timestampLabel = o.optString("timestampLabel"),
                            speedKmh = o.optDouble("speedKmh"),
                            postedLimitKmh = if (o.has("postedLimitKmh") && !o.isNull("postedLimitKmh")) o.getInt("postedLimitKmh") else null,
                            roadName = o.optString("roadName"),
                            lat = o.optDouble("lat"),
                            lon = o.optDouble("lon")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveSpeedHistory(list: List<SpeedHistorySample>) {
        val trimmed = list.take(1000)
        val arr = JSONArray().apply {
            trimmed.forEach { s ->
                put(JSONObject().apply {
                    put("timestampMs", s.timestampMs)
                    put("timestampLabel", s.timestampLabel)
                    put("speedKmh", s.speedKmh)
                    put("postedLimitKmh", s.postedLimitKmh ?: JSONObject.NULL)
                    put("roadName", s.roadName)
                    put("lat", s.lat)
                    put("lon", s.lon)
                })
            }
        }
        prefs.edit().putString("speed_samples", arr.toString()).apply()
    }

    fun exportCsv(
        cameraEvents: List<CameraHistoryEvent>,
        speedSamples: List<SpeedHistorySample>
    ): String {
        val today = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
        val camFile = File(exportDir, "camera_history_$today.csv")
        val spdFile = File(exportDir, "gps_speed_history_$today.csv")

        val camSb = StringBuilder("timestamp,camera_name,type,limit_kmh,entry_speed_kmh,peak_speed_kmh,closest_dist_m,was_speeding,lat,lon\n")
        cameraEvents.forEach { e ->
            camSb.append(
                "${e.timestampIso},\"${e.cameraName.replace("\"", "'")}\",${e.cameraType},${e.postedLimitKmh}," +
                    "%.1f,%.1f,%d,%s,%.6f,%.6f\n".format(e.entrySpeedKmh, e.peakSpeedKmh, e.closestDistanceM, e.wasSpeeding, e.lat, e.lon)
            )
        }
        camFile.writeText(camSb.toString())

        val spdSb = StringBuilder("timestamp,speed_kmh,limit_kmh,road_name,lat,lon\n")
        speedSamples.forEach { s ->
            spdSb.append(
                "${s.timestampLabel},%.1f,${s.postedLimitKmh ?: ""},\"${s.roadName.replace("\"", "'")}\",%.6f,%.6f\n"
                    .format(s.speedKmh, s.lat, s.lon)
            )
        }
        spdFile.writeText(spdSb.toString())

        return "Exported CSVs to TrkLogs/ (${cameraEvents.size} cameras, ${speedSamples.size} speed samples)"
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }
}
