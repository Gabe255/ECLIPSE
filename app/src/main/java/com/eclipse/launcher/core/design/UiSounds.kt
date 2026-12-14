package com.eclipse.launcher.core.design

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.staticCompositionLocalOf
import com.eclipse.launcher.R

/**
 * Interface sounds: a soft tick when focus moves, a rising tone to open, a falling tone to go back. The sounds are
 * ECLIPSE's own (generated tones, no third-party audio). Off when Settings → Appearance → Sound effects is off.
 * They play at the media volume (like a game), not the system-sounds volume, which handhelds often keep muted.
 */
class UiSounds(private val context: Context) {
    enum class Kind { MOVE, SELECT, BACK, LAUNCH }

    @Volatile var enabled = true
    @Volatile private var volume = 0.7f
    @Volatile private var off: Set<String> = emptySet()
    private var pack = ""
    private val pool = SoundPool.Builder().setMaxStreams(4)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .build()
    private var ids: Map<Kind, Int> = emptyMap()
    private var lastMove = 0L

    init { configure("soft", 70, emptySet()) }

    /** Applies the user's choices from Settings → Look & feel → Sounds. */
    fun configure(pack: String, volumePercent: Int, offKinds: Set<String>) {
        volume = volumePercent.coerceIn(0, 100) / 100f
        off = offKinds
        if (pack == this.pack) return
        ids.values.forEach { pool.unload(it) }
        this.pack = pack
        ids = if (pack == "soft") mapOf(
            Kind.MOVE to pool.load(context, R.raw.ui_move, 1),
            Kind.SELECT to pool.load(context, R.raw.ui_select, 1),
            Kind.BACK to pool.load(context, R.raw.ui_back, 1),
            Kind.LAUNCH to pool.load(context, R.raw.ui_select, 1),
        ) else Kind.entries.associateWith { k -> pool.load(SoundSynth.file(context, pack, k).absolutePath, 1) }
    }

    fun play(kind: Kind) {
        if (!enabled || kind.name in off || volume <= 0f) return
        if (kind == Kind.MOVE) { val now = System.currentTimeMillis(); if (now - lastMove < 45) return; lastMove = now }
        ids[kind]?.let { pool.play(it, volume, volume, 1, 0, 1f) }
    }
}

/** ECLIPSE's own generated sound packs: short tones written as WAV files once, then cached. */
object SoundSynth {
    val PACKS = listOf("soft" to "Soft", "click" to "Click", "chime" to "Chime", "retro" to "Retro")

    fun file(context: Context, pack: String, kind: UiSounds.Kind): java.io.File {
        val f = java.io.File(context.cacheDir, "sfx/${pack}_${kind.name.lowercase()}.wav")
        if (!f.exists()) { f.parentFile?.mkdirs(); f.writeBytes(wav(render(pack, kind))) }
        return f
    }

    private const val RATE = 44100

    private fun render(pack: String, kind: UiSounds.Kind): ShortArray {
        // (frequency start, frequency end, length in ms) for each kind
        val (f0, f1, ms) = when (kind) {
            UiSounds.Kind.MOVE -> Triple(1400.0, 1400.0, 28)
            UiSounds.Kind.SELECT -> Triple(660.0, 990.0, 110)
            UiSounds.Kind.BACK -> Triple(880.0, 520.0, 110)
            UiSounds.Kind.LAUNCH -> Triple(523.0, 1046.0, 260)
        }
        val n = RATE * ms / 1000
        val out = ShortArray(n)
        val rnd = java.util.Random(7)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i / n.toDouble()
            val f = f0 + (f1 - f0) * t
            phase += 2 * Math.PI * f / RATE
            val env = when (pack) {
                "click" -> Math.exp(-t * 18)
                "chime" -> Math.exp(-t * 4.5) * minOf(1.0, i / 60.0)
                else -> (1 - t) * minOf(1.0, i / 40.0)
            }
            val v = when (pack) {
                "click" -> if (kind == UiSounds.Kind.MOVE) rnd.nextGaussian() * 0.5 else Math.sin(phase) * 0.6 + rnd.nextGaussian() * 0.15
                "chime" -> Math.sin(phase) * 0.55 + Math.sin(phase * 2.01) * 0.25 + Math.sin(phase * 3.98) * 0.12
                "retro" -> if (Math.sin(phase) >= 0) 0.35 else -0.35
                else -> Math.sin(phase) * 0.6
            }
            out[i] = (v * env * 0.6 * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun wav(pcm: ShortArray): ByteArray {
        val data = pcm.size * 2
        val b = java.nio.ByteBuffer.allocate(44 + data).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()); b.putInt(36 + data); b.put("WAVE".toByteArray())
        b.put("fmt ".toByteArray()); b.putInt(16); b.putShort(1); b.putShort(1); b.putInt(RATE); b.putInt(RATE * 2); b.putShort(2); b.putShort(16)
        b.put("data".toByteArray()); b.putInt(data); pcm.forEach { b.putShort(it) }
        return b.array()
    }
}

/** Null in previews and tests, so nothing plays there. */
val LocalUiSounds = staticCompositionLocalOf<UiSounds?> { null }
