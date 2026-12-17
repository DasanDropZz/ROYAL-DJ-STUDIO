package com.royaldjstudio.engine

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Lightweight offline beat-grid estimator.
 *
 * Feed normalized mono PCM samples and their sample rate. This class is deliberately
 * independent of Android APIs so it can be unit-tested. It is a first-pass estimator,
 * not a replacement for a full spectral-flux / neural beat tracker.
 */
data class BeatGrid(
    val bpm: Double,
    val beatPeriodSeconds: Double,
    val firstBeatSeconds: Double,
    val confidence: Double
)

data class TransitionPlan(
    val outgoingStartSeconds: Double,
    val incomingStartSeconds: Double,
    val durationBeats: Int,
    val durationSeconds: Double,
    val outgoingBpm: Double,
    val incomingBpm: Double
)

object BeatAnalyzer {
    fun analyze(samples: FloatArray, sampleRate: Int): BeatGrid? {
        if (sampleRate <= 0 || samples.size < sampleRate * 8) return null

        // Build a 100 ms RMS envelope. This suppresses waveform polarity and keeps
        // the analysis inexpensive on mobile devices.
        val window = (sampleRate / 10).coerceAtLeast(1)
        val count = samples.size / window
        if (count < 80) return null
        val envelope = DoubleArray(count)
        for (i in 0 until count) {
            var energy = 0.0
            val start = i * window
            for (j in start until start + window) {
                val v = samples[j].toDouble()
                energy += v * v
            }
            envelope[i] = sqrt(energy / window)
        }

        // Positive energy changes approximate percussive onsets.
        val onset = DoubleArray(count)
        for (i in 1 until count) onset[i] = (envelope[i] - envelope[i - 1]).coerceAtLeast(0.0)
        val mean = onset.average()
        for (i in onset.indices) onset[i] -= mean

        val framesPerSecond = sampleRate.toDouble() / window
        val minLag = (framesPerSecond * 60.0 / 180.0).toInt().coerceAtLeast(1)
        val maxLag = (framesPerSecond * 60.0 / 70.0).toInt().coerceAtMost(count / 2)
        if (maxLag <= minLag) return null

        var bestLag = -1
        var bestScore = Double.NEGATIVE_INFINITY
        val scores = DoubleArray(maxLag + 1)
        for (lag in minLag..maxLag) {
            var score = 0.0
            var normA = 0.0
            var normB = 0.0
            for (i in lag until count) {
                val a = onset[i]
                val b = onset[i - lag]
                score += a * b
                normA += a * a
                normB += b * b
            }
            val normalized = if (normA > 0.0 && normB > 0.0) score / sqrt(normA * normB) else 0.0
            scores[lag] = normalized
            if (normalized > bestScore) {
                bestScore = normalized
                bestLag = lag
            }
        }
        if (bestLag <= 0 || bestScore < 0.05) return null

        // Resolve common half/double-time ambiguity into the DJ-friendly 70–180 BPM range.
        var bpm = 60.0 * framesPerSecond / bestLag
        while (bpm < 70.0) bpm *= 2.0
        while (bpm > 180.0) bpm /= 2.0

        // Find a plausible first beat by choosing the strongest onset in the first bar.
        val beatFrames = (framesPerSecond * 60.0 / bpm).toInt().coerceAtLeast(1)
        val searchFrames = (beatFrames * 4).coerceAtMost(onset.size)
        var first = 0
        for (i in 1 until searchFrames) if (onset[i] > onset[first]) first = i

        return BeatGrid(
            bpm = bpm,
            beatPeriodSeconds = 60.0 / bpm,
            firstBeatSeconds = first / framesPerSecond,
            confidence = bestScore.coerceIn(0.0, 1.0)
        )
    }

    fun planTransition(
        outgoing: BeatGrid,
        incoming: BeatGrid,
        outgoingPositionSeconds: Double,
        bars: Int = 4
    ): TransitionPlan {
        val beatCount = bars.coerceIn(1, 8) * 4
        val outgoingBeat = outgoing.beatPeriodSeconds
        val incomingBeat = incoming.beatPeriodSeconds

        // Pick the next outgoing bar boundary rather than cutting mid-phrase.
        val beatsElapsed = ((outgoingPositionSeconds - outgoing.firstBeatSeconds) / outgoingBeat)
            .coerceAtLeast(0.0)
        val nextBarBeat = kotlin.math.ceil(beatsElapsed / 4.0) * 4.0
        val start = outgoing.firstBeatSeconds + nextBarBeat * outgoingBeat

        // The incoming track starts on its detected first beat. Playback-rate matching
        // is calculated separately and clamped to a conservative ±8%.
        val matchedIncomingBpm = incoming.bpm.coerceIn(outgoing.bpm * 0.92, outgoing.bpm * 1.08)
        val rate = matchedIncomingBpm / incoming.bpm
        val duration = beatCount * outgoingBeat

        return TransitionPlan(
            outgoingStartSeconds = start,
            incomingStartSeconds = incoming.firstBeatSeconds,
            durationBeats = beatCount,
            durationSeconds = duration / rate.coerceAtLeast(0.01),
            outgoingBpm = outgoing.bpm,
            incomingBpm = matchedIncomingBpm
        )
    }
}
