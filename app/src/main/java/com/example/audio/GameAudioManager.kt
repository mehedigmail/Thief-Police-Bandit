package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Lightweight procedural sound effects & background melody player.
 * Fails gracefully in headless/Robolectric environments without audio hardware.
 */
class GameAudioManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var musicJob: Job? = null
    private var toneGen: ToneGenerator? = null

    @Volatile
    var sfxEnabled: Boolean = true

    @Volatile
    var musicEnabled: Boolean = true
        set(value) {
            field = value
            if (value) startMusicIfNeeded() else stopMusic()
        }

    private fun getToneGenerator(): ToneGenerator? {
        if (toneGen == null) {
            toneGen = runCatching {
                ToneGenerator(AudioManager.STREAM_MUSIC, 65)
            }.getOrNull()
        }
        return toneGen
    }

    fun playClick() {
        if (!sfxEnabled) return
        scope.launch {
            runCatching { getToneGenerator()?.startTone(ToneGenerator.TONE_PROP_BEEP, 55) }
        }
    }

    fun playStealSuccess() {
        if (!sfxEnabled) return
        scope.launch {
            playSynthTone(659.25, 90, 0.28f)
            playSynthTone(880.0, 140, 0.32f)
        }
    }

    fun playStealBlocked() {
        if (!sfxEnabled) return
        scope.launch {
            playSynthTone(220.0, 140, 0.28f)
        }
    }

    fun playTimerTick() {
        if (!sfxEnabled) return
        scope.launch {
            playSynthTone(1046.5, 55, 0.18f)
        }
    }

    fun playCaptureFanfare() {
        if (!sfxEnabled) return
        scope.launch {
            val notes = listOf(523.25, 659.25, 783.99, 1046.5)
            for (n in notes) {
                playSynthTone(n, 110, 0.30f)
                delay(30)
            }
        }
    }

    fun playLevelUpFanfare() {
        if (!sfxEnabled) return
        scope.launch {
            val notes = listOf(523.25, 659.25, 783.99, 1046.5, 1318.5)
            for (n in notes) {
                playSynthTone(n, 120, 0.34f)
                delay(25)
            }
        }
    }

    fun startMusicIfNeeded() {
        if (!musicEnabled || musicJob?.isActive == true) return
        musicJob = scope.launch {
            val melody = listOf(
                392.0 to 220, 440.0 to 220, 493.88 to 220, 587.33 to 300,
                523.25 to 220, 493.88 to 220, 440.0 to 220, 392.0 to 320,
                329.63 to 220, 392.0 to 220, 440.0 to 220, 523.25 to 300,
                493.88 to 220, 440.0 to 220, 392.0 to 380
            )
            var idx = 0
            while (isActive && musicEnabled) {
                val (freq, dur) = melody[idx % melody.size]
                playSynthTone(freq, dur, 0.06f)
                delay(160L)
                idx++
            }
        }
    }

    fun stopMusic() {
        musicJob?.cancel()
        musicJob = null
    }

    fun release() {
        stopMusic()
        runCatching { toneGen?.release() }
        toneGen = null
    }

    private fun playSynthTone(freqHz: Double, durationMs: Int, volume: Float) {
        runCatching {
            val sampleRate = 22050
            val numSamples = (sampleRate * durationMs) / 1000
            if (numSamples <= 0) return
            val buffer = ShortArray(numSamples)
            for (i in 0 until numSamples) {
                val env = when {
                    i < numSamples / 10 -> i.toFloat() / (numSamples / 10f).coerceAtLeast(1f)
                    i > numSamples * 0.7 -> (numSamples - i).toFloat() / (numSamples * 0.3f).coerceAtLeast(1f)
                    else -> 1f
                }
                val sample = sin(2.0 * PI * i * freqHz / sampleRate) * volume * env
                buffer[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuf, buffer.size * 2))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(buffer, 0, buffer.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 20L)
            track.stop()
            track.release()
        }
    }
}
