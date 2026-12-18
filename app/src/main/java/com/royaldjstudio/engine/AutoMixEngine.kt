package com.royaldjstudio.engine

import android.content.Context
import android.net.Uri
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Two-deck phrase-aware transition. BPM and detected first-beat offsets are
 * supplied by the offline analyzer. Tempo correction is limited to +/-8%.
 */
object AutoMixEngine {
    /**
     * Automatically mixes every item in a queue using alternating decks.
     * Each track is decoded/analyzed before its transition; the queue runs
     * sequentially and stops after the final track.
     */
    suspend fun mixQueue(
        context: Context,
        deckA: ExoPlayer,
        deckB: ExoPlayer,
        tracks: List<Uri>,
        onStatus: (String) -> Unit
    ) {
        require(tracks.size >= 2) { "Add at least two songs to the queue" }
        var outgoing = deckA
        var incoming = deckB

        suspend fun loadAndAnalyze(player: ExoPlayer, uri: Uri, label: String): BeatGrid {
            player.setMediaItem(androidx.media3.common.MediaItem.fromUri(uri))
            player.prepare()
            onStatus("AUTO DJ • loading and analyzing $label")
            withTimeout(30_000L) {
                while (player.playbackState != Player.STATE_READY) {
                    if (player.playbackState == Player.STATE_IDLE) delay(100)
                    else delay(100)
                }
            }
            val pcm = withContext(Dispatchers.IO) { AudioPcmDecoder.decode(context, uri) }
            return withContext(Dispatchers.Default) {
                BeatAnalyzer.analyze(pcm.samples, pcm.sampleRate)
                    ?: error("Could not detect a reliable beat in $label")
            }
        }

        var outgoingGrid = loadAndAnalyze(outgoing, tracks.first(), "track 1")
        outgoing.volume = 1f
        outgoing.play()
        for (index in 1 until tracks.size) {
            val incomingGrid = loadAndAnalyze(incoming, tracks[index], "track ${index + 1}")
            mixOnce(
                outgoing, incoming,
                outgoingGrid.bpm, incomingGrid.bpm,
                outgoingGrid.firstBeatSeconds, incomingGrid.firstBeatSeconds,
                onStatus
            )
            val oldOutgoing = outgoing
            outgoing = incoming
            incoming = oldOutgoing
            outgoingGrid = incomingGrid
        }
        onStatus("AUTO DJ • queue complete • final track playing")
    }

    suspend fun mixOnce(
        deckA: ExoPlayer,
        deckB: ExoPlayer,
        bpmA: Double,
        bpmB: Double,
        firstBeatASeconds: Double,
        firstBeatBSeconds: Double,
        onStatus: (String) -> Unit
    ) {
        require(bpmA in 60.0..200.0 && bpmB in 60.0..200.0)
        if (deckA.duration <= 0L || deckB.mediaItemCount == 0) {
            onStatus("Load and prepare both tracks before Auto DJ")
            return
        }

        val tempoRatio = (bpmA / bpmB).coerceIn(0.92, 1.08)
        deckB.playbackParameters = PlaybackParameters(tempoRatio.toFloat())
        deckA.volume = 1f
        deckB.volume = 0f
        if (!deckA.isPlaying) deckA.play()

        val beatMs = (60_000.0 / bpmA).toLong().coerceAtLeast(200L)
        val phraseMs = beatMs * 4L
        val fadeMs = 8_000L
        val firstBeatMs = (firstBeatASeconds * 1000.0).toLong().coerceAtLeast(0L)
        val latestStart = (deckA.duration - fadeMs).coerceAtLeast(0L)
        val barsAvailable = ((latestStart - firstBeatMs).coerceAtLeast(0L) / phraseMs)
        val phraseStart = firstBeatMs + barsAvailable * phraseMs

        onStatus("AUTO DJ • BPM matched • waiting for 4-beat phrase")
        while (deckA.isPlaying && deckA.currentPosition < phraseStart) delay(80)
        if (deckA.duration <= 0L) return

        // Start the incoming track on its detected first beat, not an arbitrary sample.
        val incomingStart = (firstBeatBSeconds * 1000.0).toLong().coerceAtLeast(0L)
        deckB.seekTo(incomingStart)
        deckB.volume = 0f
        deckB.play()
        onStatus("AUTO DJ • phrase-aligned transition • mixing")

        val steps = 80
        repeat(steps + 1) { step ->
            val progress = step.toDouble() / steps
            // Equal-power curves preserve perceived loudness through the handoff.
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
