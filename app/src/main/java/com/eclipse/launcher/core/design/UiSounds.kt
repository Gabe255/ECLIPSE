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
class UiSounds(context: Context) {
    enum class Kind { MOVE, SELECT, BACK }

    @Volatile var enabled = true
    private val pool = SoundPool.Builder().setMaxStreams(3)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .build()
    private val ids = mapOf(
        Kind.MOVE to pool.load(context, R.raw.ui_move, 1),
        Kind.SELECT to pool.load(context, R.raw.ui_select, 1),
        Kind.BACK to pool.load(context, R.raw.ui_back, 1),
    )
    private var lastMove = 0L

    fun play(kind: Kind) {
        if (!enabled) return
        if (kind == Kind.MOVE) { val now = System.currentTimeMillis(); if (now - lastMove < 45) return; lastMove = now }
        ids[kind]?.let { pool.play(it, 1f, 1f, 1, 0, 1f) }
    }
}

/** Null in previews and tests, so nothing plays there. */
val LocalUiSounds = staticCompositionLocalOf<UiSounds?> { null }
