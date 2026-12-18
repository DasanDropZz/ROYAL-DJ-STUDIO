package com.royaldjstudio.engine

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Two-deck offline DJ mixer: BPM matching, bar-aligned starts and beat-length
 * equal-power crossfades. Analysis is signal processing, not neural AI.
 */
object AutoMixEngine {
    private data class TrackAnalysis(val grid: BeatGrid, val rms: Double)

    suspend fun mixQueue(
        context: Context,
        deckA: ExoPlayer,
        deckB: ExoPlayer,
        tracks: List<Uri>,
        effectsA: DeckAudioEffects? = null,
        effectsB: DeckAudioEffects? = null,
        baseBass: Float = 0.5f,
        onStatus: (String) -> Unit
    ) {
        require(tracks.size >= 2) { "Add at least two songs to the queue" }
        var outgoing = deckA
        var incoming = deckB
        var outgoingEffects = effectsA
        var incomingEffects = effectsB

        suspend fun analyze(uri: Uri, label: String): TrackAnalysis {
            onStatus("AUTO DJ • analyzing $label")
            val pcm = withContext(Dispatchers.IO) { AudioPcmDecoder.decode(context, uri) }
            val grid = withContext(Dispatchers.Default) {
                BeatAnalyzer.analyze(pcm.samples, pcm.sampleRate)
                    ?: error("Beat detection failed for $label. Try a clear music track.")
            }
            val rms = withContext(Dispatchers.Default) {
                sqrt(pcm.samples.fold(0.0) { sum, sample ->
                    sum + sample.toDouble() * sample.toDouble()
                } / pcm.samples.size.coerceAtLeast(1)).coerceAtLeast(0.0001)
            }
            return TrackAnalysis(grid, rms)
        }

        suspend fun load(player: ExoPlayer, uri: Uri, label: String) {
            player.stop()
            player.clearMediaItems()
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            onStatus("AUTO DJ • loading $label")
            withTimeout(45_000L) {
                while (player.playbackState != Player.STATE_READY) {
                    if (player.playbackState == Player.STATE_IDLE) delay(50)
                    else if (player.playbackState == Player.STATE_ENDED) error("Could not prepare $label")
                    else delay(50)
                }
            }
        }

        // Analyze the queue before playback so decoding never stalls a live transition.
        val analyses = tracks.mapIndexed { index, uri -> analyze(uri, "track ${index + 1}") }
        val orderedIndices = mutableListOf(0)
        val remaining = (1 until tracks.size).toMutableList()
        while (remaining.isNotEmpty()) {
            val current = analyses[orderedIndices.last()]
            val chosen = remaining.minByOrNull { candidate ->
                val next = analyses[candidate]
                val tempoDistance = abs(next.grid.bpm - current.grid.bpm) /
                    current.grid.bpm.coerceAtLeast(1.0)
                val loudnessDistance = abs(ln(next.rms / current.rms))
                tempoDistance + 0.10 * loudnessDistance
            } ?: break
            orderedIndices.add(chosen)
            remaining.remove(chosen)
        }
        val orderedTracks = orderedIndices.map { tracks[it] }
        val orderedAnalyses = orderedIndices.map { analyses[it] }

        var outgoingGrid = orderedAnalyses.first().grid
        var targetRms = orderedAnalyses.first().rms
        var outgoingGain = 1f

        load(outgoing, orderedTracks.first(), "track 1")
        outgoing.volume = 1f
        outgoingEffects?.setBass(baseBass)
        outgoing.play()

        var nextIndex = 1
        onStatus("AUTO DJ • BPM analysis ready • beat-synced mode")
        while (true) {
            val index = nextIndex
            load(incoming, orderedTracks[index], "track ${index + 1}")
            val next = orderedAnalyses[index]
            val matchedBpm = next.grid.bpm.coerceIn(outgoingGrid.bpm * 0.92, outgoingGrid.bpm * 1.08)
            val tempoRatio = (matchedBpm / next.grid.bpm).toFloat()
            incoming.playbackParameters = PlaybackParameters(tempoRatio)
            val incomingGain = (targetRms / next.rms).coerceIn(0.55, 1.0).toFloat()

            mixOnce(
                outgoing, incoming,
                outgoingGrid, next.grid,
                outgoingGain, incomingGain,
                outgoingEffects, incomingEffects, baseBass,
                onStatus
            )

            outgoing = incoming.also { incoming = outgoing }
            outgoingEffects = incomingEffects.also { incomingEffects = outgoingEffects }
            outgoingGrid = next.grid.copy(bpm = matchedBpm, beatPeriodSeconds = 60.0 / matchedBpm)
            targetRms = next.rms * incomingGain
            outgoingGain = incomingGain
            nextIndex = (nextIndex + 1) % orderedTracks.size
            onStatus("AUTO DJ • transition complete • next track queued")
        }
    }

    suspend fun mixOnce(
        deckA: ExoPlayer,
        deckB: ExoPlayer,
        gridA: BeatGrid,
        gridB: BeatGrid,
        outgoingGain: Float = 1f,
        incomingGain: Float = 1f,
        outgoingEffects: DeckAudioEffects? = null,
        incomingEffects: DeckAudioEffects? = null,
        baseBass: Float = 0.5f,
        onStatus: (String) -> Unit
    ) {
        if (deckA.mediaItemCount == 0 || deckB.mediaItemCount == 0) {
            error("Load one song on each DJ deck before starting Auto DJ")
        }

        suspend fun awaitReady(player: ExoPlayer, label: String) {
            onStatus("AUTO DJ • preparing $label")
            withTimeout(45_000L) {
                while (player.playbackState != Player.STATE_READY) {
                    if (player.playbackState == Player.STATE_ENDED) error("$label ended before it was ready")
                    delay(25L)
                }
            }
            if (player.duration <= 0L) error("$label has no readable duration")
        }

        // A transition is not scheduled until both decks have a decoded, ready source.
        awaitReady(deckA, "Deck A")
        awaitReady(deckB, "Deck B")

        // If the user manually started both decks before enabling Auto DJ,
        // park the incoming deck silently until its quantized transition point.
        deckB.pause()
        deckB.volume = 0f

        val bpmA = gridA.bpm
        val bpmB = gridB.bpm
        if (!bpmA.isFinite() || !bpmB.isFinite() || bpmA <= 0.0 || bpmB <= 0.0) {
            error("Beat analysis returned an invalid BPM")
        }

        val matchedBpm = bpmB.coerceIn(bpmA * 0.92, bpmA * 1.08)
        deckB.playbackParameters = PlaybackParameters((matchedBpm / bpmB).toFloat())

        val beatMs = 60_000.0 / bpmA
        val fadeMs = (beatMs * 16.0).toLong().coerceAtLeast(1_000L)
        val barMs = (beatMs * 4.0).toLong().coerceAtLeast(1L)
        val firstBeatMs = (gridA.firstBeatSeconds * 1000.0).toLong().coerceAtLeast(0L)
        val latestStart = (deckA.duration - fadeMs).coerceAtLeast(0L)
        val phraseStart = if (latestStart <= firstBeatMs) {
            latestStart
        } else {
            firstBeatMs + ((latestStart - firstBeatMs) / barMs) * barMs
        }

        deckA.volume = outgoingGain.coerceIn(0f, 1f)
        deckB.volume = 0f
        outgoingEffects?.setBass(baseBass)
        incomingEffects?.setBass(0f)
        if (!deckA.isPlaying) deckA.play()

        onStatus("AUTO DJ • Deck A playing • waiting for 4-bar transition")
        while (deckA.isPlaying && deckA.currentPosition + 30L < phraseStart) delay(10L)

        if (deckA.playbackState == Player.STATE_ENDED || !deckA.isPlaying) {
            deckB.seekTo((gridB.firstBeatSeconds * 1000.0).toLong().coerceAtLeast(0L))
            deckB.volume = incomingGain.coerceIn(0f, 1f)
            deckB.play()
            onStatus("AUTO DJ • Deck A ended • Deck B started")
            return
        }

        val incomingStart = (gridB.firstBeatSeconds * 1000.0).toLong()
            .coerceIn(0L, (deckB.duration - 1L).coerceAtLeast(0L))
        deckB.seekTo(incomingStart)
        deckB.volume = 0f
        deckB.play()
        onStatus("AUTO DJ • both decks playing • 16-beat crossfade")

        val steps = 160
        repeat(steps + 1) { step ->
            val progress = step.toFloat() / steps
            val outCurve = cos(progress * PI / 2.0).toFloat().coerceIn(0f, 1f)
            val inCurve = sin(progress * PI / 2.0).toFloat().coerceIn(0f, 1f)
            deckA.volume = (outgoingGain * outCurve).coerceIn(0f, 1f)
            deckB.volume = (incomingGain * inCurve).coerceIn(0f, 1f)
            outgoingEffects?.setBass((baseBass * (1f - progress)).coerceIn(0f, 1f))
            incomingEffects?.setBass((baseBass + (1f - baseBass) * progress).coerceIn(0f, 1f))
            delay((fadeMs / steps).coerceAtLeast(10L))
        }

        deckA.pause()
        deckA.volume = 0f
        deckB.volume = incomingGain.coerceIn(0f, 1f)
        incomingEffects?.setBass(1f)
        onStatus("AUTO DJ • crossfade complete • Deck B is live")
    }
}
