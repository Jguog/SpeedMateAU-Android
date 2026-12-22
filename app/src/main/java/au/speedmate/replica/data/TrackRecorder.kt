package au.speedmate.replica.data

import android.content.Context
import au.speedmate.replica.model.TrackMode
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class TrackRecorder(context: Context) {
    private val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "TrkLogs").apply {
        mkdirs()
    }

    var pointsRecorded: Int = 0
        private set

    fun recordPoint(mode: TrackMode, lat: Double, lon: Double, altM: Double, speedKmh: Double) {
        if (mode == TrackMode.OFF) return
        val today = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
        val file = File(dir, "speedmate_$today.${mode.ext}")

        when (mode) {
            TrackMode.GPX -> {
                if (!file.exists()) {
                    file.writeText(
                        "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                            "<gpx version=\"1.1\" creator=\"SpeedMateAU-Replica\"><trk><name>$today</name><trkseg>\n"
                    )
                }
                val ts = Instant.now().toString()
                file.appendText(
                    "  <trkpt lat=\"%.6f\" lon=\"%.6f\"><ele>%.1f</ele><time>%s</time><speed>%.2f</speed></trkpt>\n"
                        .format(lat, lon, altM, ts, speedKmh / 3.6)
                )
            }
            TrackMode.PLT -> {
                if (!file.exists()) {
                    file.writeText("OziExplorer Track Point File Version 2.1\nWGS 84\nAltitude is in Feet\nSpeedMateAU\n")
                }
                val ts = Instant.now().epochSecond / 86400.0 + 25569.0
                file.appendText(
                    "%.6f,%.6f,0,%.1f,%.6f,%.2f\n".format(lat, lon, altM * 3.28084, ts, speedKmh)
                )
            }
            TrackMode.SMT -> {
                DataOutputStream(FileOutputStream(file, true)).use { out ->
                    out.writeLong(System.currentTimeMillis())
                    out.writeDouble(lat)
                    out.writeDouble(lon)
                    out.writeFloat(altM.toFloat())
                    out.writeFloat(speedKmh.toFloat())
                }
            }
            TrackMode.OFF -> Unit
        }
        pointsRecorded++
    }

    fun listFiles(): List<File> = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()

    fun storageSummary(): String {
        val files = listFiles()
        val totalKb = files.sumOf { it.length() } / 1024
        return "${files.size} file(s), ${totalKb} KB in TrkLogs/"
    }

    fun formatStorage() {
        listFiles().forEach { it.delete() }
        pointsRecorded = 0
    }
}
