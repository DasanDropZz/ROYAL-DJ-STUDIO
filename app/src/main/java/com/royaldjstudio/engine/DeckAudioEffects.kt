package com.royaldjstudio.engine

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer

/**
 * Best-effort device DSP controls. Android audio-effect implementations vary by
 * manufacturer; callers can safely use this class when an effect is unavailable.
 */
class DeckAudioEffects(audioSessionId: Int) {
    private val equalizer: Equalizer? = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
    private val bassBoost: BassBoost? = runCatching { BassBoost(0, audioSessionId) }.getOrNull()

    init {
        runCatching { equalizer?.enabled = true }
        runCatching { bassBoost?.enabled = true }
    }

    fun setBass(value: Float) {
        runCatching { bassBoost?.setStrength((value.coerceIn(0f, 1f) * 1000).toInt().toShort()) }
        runCatching {
            val eq = equalizer ?: return@runCatching
            if (eq.numberOfBands > 0) {
                val range = eq.bandLevelRange
                val level = (range[0] + (range[1] - range[0]) * value.coerceIn(0f, 1f) * 0.65f).toInt()
                eq.setBandLevel(0, level.coerceIn(range[0].toInt(), range[1].toInt()).toShort())
            }
        }
    }

    fun setTreble(value: Float) {
        runCatching {
            val eq = equalizer ?: return@runCatching
            if (eq.numberOfBands > 0) {
                val band = (eq.numberOfBands - 1).toShort()
                val range = eq.bandLevelRange
                val level = (range[0] + (range[1] - range[0]) * value.coerceIn(0f, 1f) * 0.65f).toInt()
                eq.setBandLevel(band, level.coerceIn(range[0].toInt(), range[1].toInt()).toShort())
            }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
    }
}
