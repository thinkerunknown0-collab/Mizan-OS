package com.mizan.os

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class ClickSoundEngine(private val context: Context) {
    var enabled: Boolean = true
    private val sampleRate = 22050
    private val clickSamples: ShortArray = generateClickSamples()

    private fun generateClickSamples(): ShortArray {
        val numSamples = (sampleRate * 0.006).toInt()
        val out = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 650.0)
            val wave = sin(2.0 * PI * 1900.0 * t) * 0.65 + sin(2.0 * PI * 3800.0 * t) * 0.35
            out[i] = (wave * env * Short.MAX_VALUE * 0.45).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    fun playDetentClick() {
        if (!enabled) return
        vibrateMs(5L)
        Thread {
            try {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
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
                    .setBufferSizeInBytes(clickSamples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(clickSamples, 0, clickSamples.size)
                track.play()
                Thread.sleep(20)
                track.release()
            } catch (_: Exception) {
            }
        }.start()
    }

    private fun vibrateMs(ms: Long) {
        try {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, 70))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(ms)
            }
        } catch (_: Exception) {
        }
    }
}
