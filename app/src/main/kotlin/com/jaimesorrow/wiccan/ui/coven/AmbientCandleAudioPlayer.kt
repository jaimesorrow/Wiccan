package com.jaimesorrow.wiccan.ui.coven

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.tanh
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Self-contained ambient candle flame audio generator using Android [AudioTrack].
 * Produces a gentle warm brown-noise hearth bed with occasional subtle wick crackles
 * so no unverified third-party audio asset is needed. Fails safely to a no-op in
 * headless/JVM test environments and guarantees native resource cleanup in [release].
 */
internal class AmbientCandleAudioPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playbackJob: Job? = null

    @Volatile
    private var volume: Float = 0.6f

    fun setVolume(level: Float) {
        volume = level.coerceIn(0f, 1f)
    }

    fun setPlaying(playing: Boolean) {
        if (playing) {
            start()
        } else {
            stop()
        }
    }

    private fun start() {
        if (playbackJob?.isActive == true) return
        playbackJob = scope.launch {
            val sampleRate = 22_050
            val minBuf = runCatching {
                AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
            }.getOrDefault(-1)
            if (minBuf <= 0) return@launch

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            try {
                track.play()
                val buffer = ShortArray(1024)
                var lastBrown = 0f
                var crackleDecay = 0f
                val random = Random(System.nanoTime())
                while (isActive) {
                    val gain = volume
                    for (i in buffer.indices) {
                        val white = random.nextFloat() * 2f - 1f
                        lastBrown = (lastBrown + 0.025f * white) / 1.025f
                        if (random.nextFloat() < 0.00035f) {
                            crackleDecay = (0.35f + random.nextFloat() * 0.45f) *
                                if (random.nextBoolean()) 1f else -1f
                        }
                        val sample = tanh(((lastBrown * 3.2f) + (crackleDecay * 0.6f)) * gain)
                        crackleDecay *= 0.92f
                        buffer[i] = (sample * Short.MAX_VALUE * 0.35f).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            .toShort()
                    }
                    track.write(buffer, 0, buffer.size)
                }
            } catch (_: Throwable) {
                // Gracefully stop if audio output becomes unavailable.
            } finally {
                runCatching {
                    track.pause()
                    track.flush()
                    track.release()
                }
            }
        }
    }

    fun stop() {
        playbackJob?.cancel()
        playbackJob = null
    }

    fun release() {
        stop()
        scope.cancel()
    }
}
