package com.mizan.os

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.VibrationEffect
import android.os.Vibrator
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class ClickSoundEngine(context: Context) {
    private val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    private var audioTrack: AudioTrack? = null
    private var lastTickMs = 0L
    var soundEnabled = true

    init {
        buildCrispTikBuffer()
    }

    private fun buildCrispTikBuffer() {
        try {
            val sampleRate = 44100
            val numSamples = (sampleRate * 0.006).toInt()
            val pcm = ShortArray(numSamples)
            for (i in 0 until numSamples) {
                val t = i.toDouble() / sampleRate
                val env = exp(-i.toDouble() / (numSamples * 0.24))
                val ping = sin(2.0 * PI * (3100.0 - i * 4.5) * t) * 0.65
                val transientNoise = (Random.nextDouble() * 2.0 - 1.0) * 0.35
                val sample = ((ping + transientNoise) * env * 14000.0).toInt().coerceIn(-32767, 32767)
                pcm[i] = sample.toShort()
            }

            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val format = AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()

            audioTrack = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build().apply {
                    write(pcm, 0, pcm.size)
                }
        } catch (_: Exception) {
            audioTrack = null
        }
    }

    fun playTick() {
        val now = System.currentTimeMillis()
        if (now - lastTickMs < 24L) return
        lastTickMs = now

        try {
            vibrator?.vibrate(VibrationEffect.createOneShot(5L, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Exception) {}

        if (!soundEnabled) return
        try {
            audioTrack?.let { track ->
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.reloadStaticData()
                track.play()
            }
        } catch (_: Exception) {}
    }

    fun release() {
        try {
            audioTrack?.release()
            audioTrack = null
        } catch (_: Exception) {}
    }
}
