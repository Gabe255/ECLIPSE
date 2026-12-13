package com.eclipse.launcher.feature.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * A short tone for each intro, made on the device (soft sine notes with a gentle fade). ECLIPSE's own sounds: no
 * console's real startup sound is used. Plays at media volume, only when Intro sounds is on.
 */
object IntroChime {
    private const val RATE = 22050

    /** Notes as (frequency Hz, start s, length s). */
    private fun notes(style: IntroStyle): List<Triple<Double, Double, Double>> = when (style) {
        IntroStyle.CUBE -> listOf(Triple(392.0, 0.0, 0.18), Triple(523.3, 0.16, 0.18), Triple(659.3, 0.32, 0.18), Triple(784.0, 0.5, 0.9))
        IntroStyle.TOWERS -> listOf(Triple(146.8, 0.0, 1.6), Triple(220.0, 0.25, 1.4), Triple(293.7, 0.55, 1.2))
        IntroStyle.SHARDS -> listOf(Triple(880.0, 0.0, 0.25), Triple(1318.5, 0.5, 1.0))
        IntroStyle.WAVE, IntroStyle.RAYS -> listOf(Triple(261.6, 0.0, 1.4), Triple(392.0, 0.2, 1.2), Triple(523.3, 0.45, 1.0))
        IntroStyle.BUBBLES -> listOf(Triple(784.0, 0.0, 0.2), Triple(987.8, 0.14, 0.2), Triple(1174.7, 0.28, 0.5))
        IntroStyle.RINGS -> listOf(Triple(659.3, 0.0, 0.5), Triple(987.8, 0.12, 0.9))
        IntroStyle.SNAP -> listOf(Triple(1046.5, 0.0, 0.05), Triple(1568.0, 0.07, 0.08))
        IntroStyle.SPLIT -> listOf(Triple(1046.5, 0.0, 0.15), Triple(1396.9, 0.18, 0.4))
        IntroStyle.QUAD -> listOf(Triple(329.6, 0.0, 0.2), Triple(415.3, 0.15, 0.2), Triple(493.9, 0.3, 0.2), Triple(659.3, 0.45, 0.7))
        IntroStyle.SCROLL -> listOf(Triple(1046.5, 0.95, 0.08), Triple(2093.0, 1.03, 0.5))
        IntroStyle.BAND, IntroStyle.METAL -> listOf(Triple(587.3, 0.0, 0.15), Triple(880.0, 0.12, 0.6))
        IntroStyle.SPIRAL -> listOf(Triple(493.9, 0.0, 0.3), Triple(740.0, 0.22, 0.9))
        IntroStyle.ORB -> listOf(Triple(110.0, 0.0, 1.3), Triple(220.0, 0.1, 1.1))
        IntroStyle.LINE -> listOf(Triple(523.3, 0.0, 0.6))
    }

    suspend fun play(context: Context, style: IntroStyle) = withContext(Dispatchers.Default) {
        runCatching {
            val ns = notes(style)
            val total = ns.maxOf { it.second + it.third } + 0.1
            val pcm = ShortArray((total * RATE).toInt())
            for ((f, start, len) in ns) {
                val s0 = (start * RATE).toInt(); val n = (len * RATE).toInt()
                for (i in 0 until n) {
                    val idx = s0 + i; if (idx >= pcm.size) break
                    val tt = i.toDouble() / RATE
                    val env = (1 - exp(-tt * 60)) * exp(-tt * 3.2 / len.coerceAtLeast(0.2))
                    val v = (sin(2 * PI * f * tt) * 0.8 + sin(4 * PI * f * tt) * 0.12) * env * 0.22
                    pcm[idx] = (pcm[idx] + v * Short.MAX_VALUE).coerceIn(-32000.0, 32000.0).toInt().toShort()
                }
            }
            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(pcm.size * 2).setTransferMode(AudioTrack.MODE_STATIC).build()
            track.write(pcm, 0, pcm.size)
            track.play()
            kotlinx.coroutines.delay((total * 1000).toLong() + 200)
            track.release()
        }
    }
}
