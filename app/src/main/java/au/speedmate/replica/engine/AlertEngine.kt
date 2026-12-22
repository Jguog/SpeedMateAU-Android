package au.speedmate.replica.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import au.speedmate.replica.model.AlertStyle
import au.speedmate.replica.model.SoundMode
import au.speedmate.replica.model.SpeedMateSettings
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tan

class AlertEngine(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var ttsReady = false
    private var lastAlertEpochMs: Long = 0L

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) {
            tts?.language = Locale("en", "AU")
        }
    }

    fun setLanguage(localeTag: String) {
        if (!ttsReady) return
        val locale = Locale.forLanguageTag(localeTag)
        tts?.language = locale
    }

    fun isSchoolZoneActive(settings: SpeedMateSettings, now: LocalDateTime = LocalDateTime.now()): Boolean {
        val dow = now.dayOfWeek.value // 1=Mon .. 7=Sun
        if (dow !in settings.activeWeekdays) return false

        val today = now.toLocalDate()
        val inTerm = settings.terms.any { term ->
            runCatching {
                val start = LocalDate.parse(term.startIso)
                val end = LocalDate.parse(term.endIso)
                !today.isBefore(start) && !today.isAfter(end)
            }.getOrDefault(false)
        }
        if (!inTerm) return false

        val time = now.toLocalTime()
        return inWindow(time, settings.morningStart, settings.morningEnd) ||
            inWindow(time, settings.afternoonStart, settings.afternoonEnd)
    }

    private fun inWindow(now: LocalTime, startStr: String, endStr: String): Boolean =
        runCatching {
            val s = LocalTime.parse(startStr)
            val e = LocalTime.parse(endStr)
            !now.isBefore(s) && !now.isAfter(e)
        }.getOrDefault(false)

    /** Approximate solar night calculation (sunrise/sunset) for Auto day/night mode. */
    fun isNightTime(lat: Double, now: LocalDateTime = LocalDateTime.now()): Boolean {
        val dayOfYear = now.dayOfYear
        val decl = Math.toRadians(23.44) * sin(2 * PI * (284 + dayOfYear) / 365.0)
        val latRad = Math.toRadians(lat)
        val cosH = (-tan(latRad) * tan(decl)).coerceIn(-1.0, 1.0)
        val dayLengthHours = 2.0 * Math.toDegrees(acos(cosH)) / 15.0
        val sunrise = 12.0 - dayLengthHours / 2.0
        val sunset = 12.0 + dayLengthHours / 2.0
        val currentHour = now.hour + now.minute / 60.0
        return currentHour < sunrise || currentHour > sunset
    }

    fun speakEvent(message: String, settings: SpeedMateSettings) {
        if (settings.soundMode != SoundMode.ALL_SOUNDS || !settings.generalAlerts) return
        if (settings.soundVolume <= 0 || !ttsReady) return
        val now = System.currentTimeMillis()
        if (now - lastAlertEpochMs < settings.audioCooldownSec * 1000L) return
        lastAlertEpochMs = now
        setLanguage(settings.speechLanguage.localeTag)
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "sm_evt")
    }

    fun playSpeedingWarning(settings: SpeedMateSettings, isCameraZone: Boolean) {
        val now = System.currentTimeMillis()
        val cooldownMs = if (isCameraZone) 1800L else settings.audioCooldownSec * 1000L
        if (now - lastAlertEpochMs < cooldownMs) return
        lastAlertEpochMs = now

        // Per SpeedMate guide: camera speeding warnings ALWAYS stay at maximum volume
        // and bypass Dangerous Only mode and Sound volume = 0%.
        val effectiveVol = if (isCameraZone) {
            100
        } else {
            if (settings.soundMode == SoundMode.DANGEROUS_ONLY) return
            ((settings.soundVolume * settings.speedingVolume) / 100).coerceIn(0, 100)
        }
        if (effectiveVol <= 0) return
        when (settings.alertStyle) {
            AlertStyle.VOICE -> {
                if (!speakLine(if (isCameraZone) "Speed camera. Reduce speed." else "Over the speed limit.", settings)) {
                    playStyle(AlertStyle.CHIME, effectiveVol, if (isCameraZone) settings.cameraToneHz else settings.speedingToneHz)
                }
            }
            else -> playStyle(settings.alertStyle, effectiveVol, if (isCameraZone) settings.cameraToneHz else settings.speedingToneHz)
        }
    }

    fun playTest(settings: SpeedMateSettings) {
        val vol = settings.soundVolume.coerceAtLeast(45)
        if (settings.alertStyle == AlertStyle.VOICE) {
            if (speakLine("Alert test.", settings)) return
        }
        val style = if (settings.alertStyle == AlertStyle.VOICE) AlertStyle.CHIME else settings.alertStyle
        playStyle(style, vol, settings.speedingToneHz)
    }

    private fun speakLine(line: String, settings: SpeedMateSettings): Boolean {
        if (!ttsReady) return false
        setLanguage(settings.speechLanguage.localeTag)
        tts?.speak(line, TextToSpeech.QUEUE_FLUSH, null, "sm_warn")
        return true
    }

    private fun playStyle(style: AlertStyle, volume: Int, hz: Int) {
        val gain = (volume / 100.0).coerceIn(0.05, 1.0)
        val pitch = hz.coerceIn(220, 2400)
        val samples = when (style) {
            AlertStyle.DOUBLE -> tone(pitch, 0.08, gain, square = true) + silence(0.07) + tone(pitch, 0.12, gain * 0.85, square = true)
            AlertStyle.PULSE -> tick(gain) + silence(0.08) + tick(gain) + silence(0.08) + tick(gain * 0.8)
            AlertStyle.BELL -> bell(gain)
            AlertStyle.TONE -> tone(pitch, 0.32, gain)
            AlertStyle.CHIME, AlertStyle.VOICE -> tone(523, 0.14, gain * 0.8) + silence(0.03) + tone(784, 0.32, gain * 0.7)
        }
        playPcm(samples)
    }

    private fun tone(freq: Int, seconds: Double, gain: Double, square: Boolean = false): ShortArray {
        val n = (44100 * seconds).toInt().coerceAtLeast(1)
        return ShortArray(n) { i ->
            val env = (1.0 - i.toDouble() / n).coerceIn(0.0, 1.0)
            val phase = 2.0 * PI * freq * i / 44100.0
            val wave = if (square) (if (sin(phase) >= 0) 1.0 else -1.0) else sin(phase)
            (wave * gain * env * 22000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun tick(gain: Double): ShortArray = tone(1480, 0.04, gain, square = true)

    private fun bell(gain: Double): ShortArray {
        val n = (44100 * 0.7).toInt()
        return ShortArray(n) { i ->
            val t = i / 44100.0
            val env = exp(-t * 5.5)
            val wave = sin(2.0 * PI * 698 * t) * 0.7 +
                sin(2.0 * PI * 1397 * t) * 0.25 +
                sin(2.0 * PI * 2093 * t) * 0.12
            (wave * env * gain * 22000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun silence(seconds: Double): ShortArray = ShortArray((44100 * seconds).toInt().coerceAtLeast(1))

    private fun playPcm(samples: ShortArray) {
        try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(44100)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(samples.size * 2)
                .build()
            track.write(samples, 0, samples.size)
            track.setVolume(1f)
            track.play()
            track.setNotificationMarkerPosition(samples.size)
            track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(t: AudioTrack) { t.release() }
                override fun onPeriodicNotification(t: AudioTrack) {}
            })
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
