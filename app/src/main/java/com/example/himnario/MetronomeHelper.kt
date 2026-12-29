package com.example.himnario

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object MetronomePrefs {
    private const val PREFS_NAME = "himnario_prefs"
    private const val KEY_SOUND_ENABLED = "metronome_sound_enabled"

    fun isSoundEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SOUND_ENABLED, false)
    }

    fun setSoundEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SOUND_ENABLED, enabled)
            .apply()
    }
}

object MetronomeUtils {
    private val BPM_REGEX = Regex("(\\d{2,3})")

    /**
     * Extrae el valor numérico de BPM desde textos como "72", "72 BPM", "120bpm" o "♩=96".
     * Devuelve null si el himno no tiene tempo o está fuera de un rango musical válido.
     */
    fun parseBpm(tempoText: String): Int? {
        val match = BPM_REGEX.find(tempoText.trim()) ?: return null
        val bpm = match.groupValues[1].toIntOrNull() ?: return null
        return bpm.takeIf { it in 30..240 }
    }
}

/**
 * Generador de "tic-tac" ligero con AudioTrack (100 % offline, sin archivos de audio).
 */
class MetronomeClickPlayer {

    private val sampleRate = 22050
    private val normalClick: ShortArray = synthesizeClick(frequencyHz = 950.0, amplitude = 0.65)
    private val accentClick: ShortArray = synthesizeClick(frequencyHz = 1320.0, amplitude = 0.85)

    fun playBeat(isFourthBeat: Boolean) {
        val samples = if (isFourthBeat) accentClick else normalClick
        try {
            val bufferBytes = samples.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(bufferBytes)
                .build()

            track.write(samples, 0, samples.size)
            track.setNotificationMarkerPosition(samples.size)
            track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(t: AudioTrack?) {
                    try {
                        t?.stop()
                        t?.release()
                    } catch (_: Exception) {
                    }
                }

                override fun onPeriodicNotification(t: AudioTrack?) = Unit
            })
            track.play()
        } catch (_: Exception) {
            // Silencioso si el dispositivo bloquea audio en ese instante
        }
    }

    private fun synthesizeClick(frequencyHz: Double, amplitude: Double): ShortArray {
        val durationMs = 35
        val count = (sampleRate * durationMs) / 1000
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val envelope = exp(-t * 95.0)
            val wave = sin(2.0 * PI * frequencyHz * t) * envelope * amplitude
            (wave * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }
}
