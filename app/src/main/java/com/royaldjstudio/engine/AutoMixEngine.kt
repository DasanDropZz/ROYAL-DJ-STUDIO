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
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.abs
import kotlin.math.ln

/**
 * Phrase-aware two-deck DJ mixer with conservative tempo matching,
 * equal-power crossfades, loudness compensation, and bass handoff.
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
            onStatus("AUTO DJ • analyzing $label before playback")
            val pcm = withContext(Dispatchers.IO) { AudioPcmDecoder.decode(context, uri) }
            val grid = withContext(Dispatchers.Default) {
                BeatAnalyzer.analyze(pcm.samples, pcm.sampleRate)
                    ?: error("Could not detect a reliable beat in $label")
            }
            val rms = withContext(Dispatchers.Default) {
                sqrt(pcm.samples.fold(0.0) { sum, sample ->
                    sum + sample.toDouble() * sample.toDouble()
                } / pcm.samples.size.coerceAtLeast(1)).coerceAtLeast(0.0001)
            }
            return TrackAnalysis(grid, rms)
        }

        suspend fun load(player: ExoPlayer, uri: Uri, label: String) {
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            onStatus("AUTO DJ • preparing $label")
            withTimeout(30_000L) {
                while (player.playbackState != Player.STATE_READY) delay(100)
            }
        }

        // Analyze the full queue before starting playback so long decodes cannot
        // consume the outgoing song while its next track is being prepared.
        val analyses = tracks.mapIndexed { index, uri -> analyze(uri, "track ${index + 1}") }
        // Keep the user's first selection as the opener, then arrange the rest
        // by nearest BPM with a small loudness-continuity penalty.
        val orderedIndices = mutableListOf(0)
        val remaining = (1 until tracks.size).toMutableList()
        while (remaining.isNotEmpty()) {
            val current = analyses[orderedIndices.last()]
            val chosen = remaining.minByOrNull { candidate ->
                val candidateAnalysis = analyses[candidate]
                val tempoDistance = abs(candidateAnalysis.grid.bpm - current.grid.bpm) /
                    current.grid.bpm.coerceAtLeast(1.0)
                val loudnessDistance = abs(ln(candidateAnalysis.rms / current.rms))
                tempoDistance + 0.12 * loudnessDistance
            } ?: break
            orderedIndices.add(chosen)
            remaining.remove(chosen)
        }
        val orderedTracks = orderedIndices.map { tracks[it] }
        val orderedAnalyses = orderedIndices.map { analyses[it] }
        var outgoingGrid = orderedAnalyses.first().grid
        var outgoingRms = orderedAnalyses.first().rms
        var outgoingGain = 1f

        load(outgoing, orderedTracks.first(), "track 1")
        outgoing.volume = outgoingGain
        outgoingEffects?.setBass(baseBass)
        outgoing.play()

        var nextIndex = 1
        onStatus("AUTO DJ • smart playlist arranged • continuous mode ready")
        while (true) {
            val index = nextIndex
            load(incoming, orderedTracks[index], "track ${index + 1}")
            val next = orderedAnalyses[index]
            val incomingGain = (outgoingRms / next.rms).coerceIn(0.65, 1.35).toFloat()
            mixOnce(
                outgoing, incoming,
                outgoingGrid.bpm, next.grid.bpm,
                outgoingGrid.firstBeatSeconds, next.grid.firstBeatSeconds,
                outgoingGain, incomingGain,
                outgoingEffects, incomingEffects, baseBass,
                onStatus
            )
            val oldOutgoing = outgoing
            outgoing = incoming
            incoming = oldOutgoing
            val oldEffects = outgoingEffects
            outgoingEffects = incomingEffects
            incomingEffects = oldEffects
            outgoingGrid = next.grid
            outgoingRms = next.rms
            outgoingGain = incomingGain
            nextIndex = (nextIndex + 1) % orderedTracks.size
            onStatus("AUTO DJ • continuous mix • next track selected by tempo + loudness")
        }
    }

    suspend fun mixOnce(
        deckA: ExoPlayer,
        deckB: ExoPlayer,
        bpmA: Double,
        bpmB: Double,
        firstBeatASeconds: Double,
        firstBeatBSeconds: Double,
        outgoingGain: Float = 1f,
        incomingGain: Float = 1f,
        outgoingEffects: DeckAudioEffects? = null,
        incomingEffects: DeckAudioEffects? = null,
        baseBass: Float = 0.5f,
        onStatus: (String) -> Unit
    ) {
        require(bpmA in 60.0..200.0 && bpmB in 60.0..200.0)
        if (deckA.duration <= 0L || deckB.mediaItemCount == 0) {
            onStatus("Load and prepare both tracks before Auto DJ")
            return
        }

        val tempoRatio = (bpmA / bpmB).coerceIn(0.92, 1.08)
        deckB.playbackParameters = PlaybackParameters(tempoRatio.toFloat())
        deckA.volume = outgoingGain.coerceIn(0f, 1f)
        deckB.volume = 0f
        outgoingEffects?.setBass(baseBass)
        incomingEffects?.setBass(baseBass)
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

        val incomingStart = (firstBeatBSeconds * 1000.0).toLong().coerceAtLeast(0L)
        deckB.seekTo(incomingStart)
        deckB.volume = 0f
        deckB.play()
        onStatus("AUTO DJ • phrase-aligned transition • loudness + bass handoff")

        val steps = 80
        repeat(steps + 1) { step ->
            val progress = step.toFloat() / steps
            val outCurve = cos(progress * PI / 2.0).toFloat().coerceIn(0f, 1f)
            val inCurve = sin(progress * PI / 2.0).toFloat().coerceIn(0f, 1f)
            deckA.volume = (outgoingGain * outCurve).coerceIn(0f, 1f)
            deckB.volume = (incomingGain * inCurve).coerceIn(0f, 1f)
            outgoingEffects?.setBass((baseBass * (1f - progress)).coerceIn(0f, 1f))
            incomingEffects?.setBass((baseBass + (1f - baseBass) * progress).coerceIn(0f, 1f))
            delay(fadeMs / steps)
        }
        deckA.pause()
        deckA.volume = 0f
        deckB.volume = incomingGain.coerceIn(0f, 1f)
        incomingEffects?.setBass(1f)
        onStatus("AUTO DJ • transition complete • next deck playing")
    }
}
