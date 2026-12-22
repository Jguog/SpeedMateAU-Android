package au.speedmate.replica.data

import android.content.Context
import au.speedmate.replica.model.CameraEntry
import au.speedmate.replica.model.RoadLimitEntry
import au.speedmate.replica.model.SchoolZoneEntry
import org.json.JSONObject
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class GeoDbRepository(context: Context) {
    var version: String = "unknown"
        private set
    val roadLimits = mutableListOf<RoadLimitEntry>()
    val schoolZones = mutableListOf<SchoolZoneEntry>()
    val cameras = mutableListOf<CameraEntry>()
    var loadError: String? = null
        private set

    init {
        try {
            val raw = context.assets.open("nsw_geodb.json").bufferedReader().use { it.readText() }
            val json = JSONObject(raw)
            version = json.optString("version", "2026.12-sample-nsw")

            val roadsArr = json.optJSONArray("roadLimits")
            if (roadsArr != null) {
                for (i in 0 until roadsArr.length()) {
                    val o = roadsArr.getJSONObject(i)
                    roadLimits += RoadLimitEntry(
                        name = o.getString("name"),
                        lat = o.getDouble("lat"),
                        lon = o.getDouble("lon"),
                        radiusM = o.getDouble("radiusM"),
                        limitKmh = o.getInt("limitKmh")
                    )
                }
            }

            val schoolsArr = json.optJSONArray("schoolZones")
            if (schoolsArr != null) {
                for (i in 0 until schoolsArr.length()) {
                    val o = schoolsArr.getJSONObject(i)
                    schoolZones += SchoolZoneEntry(
                        name = o.getString("name"),
                        lat = o.getDouble("lat"),
                        lon = o.getDouble("lon"),
                        radiusM = o.getDouble("radiusM"),
                        schoolLimitKmh = o.getInt("schoolLimitKmh")
                    )
                }
            }

            val camArr = json.optJSONArray("cameras")
            if (camArr != null) {
                for (i in 0 until camArr.length()) {
                    val o = camArr.getJSONObject(i)
                    cameras += CameraEntry(
                        name = o.getString("name"),
                        lat = o.getDouble("lat"),
                        lon = o.getDouble("lon"),
                        type = o.getString("type"),
                        limitKmh = o.getInt("limitKmh")
                    )
                }
            }
        } catch (e: Exception) {
            loadError = "GEODB ERROR: ${e.message}"
        }
    }

    fun findNearestRoad(lat: Double, lon: Double): Pair<RoadLimitEntry, Double>? =
        roadLimits.map { it to distanceMeters(lat, lon, it.lat, it.lon) }
            .filter { (entry, dist) -> dist <= entry.radiusM }
            .minByOrNull { it.second }

    fun findNearestSchoolZone(lat: Double, lon: Double): Pair<SchoolZoneEntry, Double>? =
        schoolZones.map { it to distanceMeters(lat, lon, it.lat, it.lon) }
            .filter { (entry, dist) -> dist <= entry.radiusM }
            .minByOrNull { it.second }

    fun findNearestCamera(lat: Double, lon: Double): Pair<CameraEntry, Double>? =
        cameras.map { it to distanceMeters(lat, lon, it.lat, it.lon) }
            .minByOrNull { it.second }

    companion object {
        fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return r * c
        }
    }
}
