package com.royaldjstudio.engine

import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Two-deck automatic transition. Uses the analyzed BPM estimates to tempo-match
 * within a conservative range, then waits for a four-beat phrase boundary near
 * the end of deck A before starting deck B and performing an equal-power fade.
 *
 * This is a practical first-generation mixer: it does not claim vocal/source
 * separation or spectral phrase detection.
 */
object AutoMixEngine {
    suspend fun mixOnce(
        deckA: ExoPlayer,
        deckB: ExoPlayer,
        bpmA: Double,
        bpmB: Double,
        onStatus: (String) -> Unit
    ) {
        require(bpmA in 60.0..200.0 && bpmB in 60.0..200.0)
        if (deckA.duration <= 0L) {
            onStatus("Deck A duration unavailable")
            return
        }
        val ratio = (bpmA / bpmB).coerceIn(0.92, 1.08)
        deckB.playbackParameters = PlaybackParameters(ratio.toFloat())
        deckA.volume = 1f
        deckB.volume = 0f
        if (!deckA.isPlaying) deckA.play()
        onStatus("AUTO DJ • tempo matched • waiting for phrase")
        val beatMs = (60_000.0 / bpmA).toLong().coerceAtLeast(200L)
        val phraseMs = beatMs * 4L
        val fadeMs = 8_000L
        while (deckA.isPlaying && deckA.duration - deckA.currentPosition > fadeMs + phraseMs) {
            delay(200)
        }
        if (deckA.duration <= 0L) return
        val remaining = (deckA.duration - deckA.currentPosition).coerceAtLeast(0L)
        val waitToPhrase = if (remaining > fadeMs) {
            ((remaining - fadeMs) % phraseMs)
        } else 0L
        if (waitToPhrase > 0L) delay(waitToPhrase)
        deckB.seekTo(0L)
        deckB.volume = 0f
        deckB.play()
        onStatus("AUTO DJ • 4-beat transition • mixing")
        val steps = 40
        repeat(steps + 1) { step ->
            val progress = step.toDouble() / steps
            deckA.volume = cos(progress * PI / 2.0).toFloat().coerceIn(0f, 1f)
            deckB.volume = sin(progress * PI / 2.0).toFloat().coerceIn(0f, 1f)
            delay(fadeMs / steps)
        }
        deckA.pause()
        deckA.volume = 0f
        deckB.volume = 1f
        onStatus("AUTO DJ • transition complete • Deck B playing")
    }
}
