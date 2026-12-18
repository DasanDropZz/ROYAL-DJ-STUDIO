package com.royaldjstudio.engine

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * Offline beat-grid estimator using a 20 ms RMS/onset envelope.
 * This is deterministic signal analysis, not a cloud/neural AI model.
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

        // 20 ms envelope: substantially finer tempo resolution than the old 100 ms grid.
        val window = (sampleRate / 50).coerceAtLeast(1)
        val count = samples.size / window
        if (count < 200) return null

        val envelope = DoubleArray(count)
        for (i in 0 until count) {
            var energy = 0.0
            val start = i * window
            for (j in start until start + window) {
                val value = samples[j].toDouble()
                energy += value * value
            }
            envelope[i] = sqrt(energy / window)
        }

        val onset = DoubleArray(count)
        for (i in 1 until count) {
            onset[i] = (envelope[i] - envelope[i - 1]).coerceAtLeast(0.0)
        }
        val mean = onset.average()
        for (i in onset.indices) onset[i] = (onset[i] - mean).coerceAtLeast(0.0)

        val framesPerSecond = sampleRate.toDouble() / window
        val minLag = (framesPerSecond * 60.0 / 180.0).toInt().coerceAtLeast(1)
        val maxLag = (framesPerSecond * 60.0 / 60.0).toInt().coerceAtMost(count / 2)
        if (maxLag <= minLag) return null

        val scores = DoubleArray(maxLag + 1)
        var bestLag = -1
        var bestScore = Double.NEGATIVE_INFINITY
        for (lag in minLag..maxLag) {
            var dot = 0.0
            var normA = 0.0
            var normB = 0.0
            for (i in lag until count) {
                val a = onset[i]
                val b = onset[i - lag]
                dot += a * b
                normA += a * a
                normB += b * b
            }
            val score = if (normA > 0.0 && normB > 0.0) dot / sqrt(normA * normB) else 0.0
            scores[lag] = score
            if (score > bestScore) {
                bestScore = score
                bestLag = lag
            }
        }
        if (bestLag <= 0 || bestScore < 0.035) return null

        // Parabolic interpolation reduces integer-frame BPM quantization.
        val left = scores.getOrElse(bestLag - 1) { scores[bestLag] }
        val center = scores[bestLag]
        val right = scores.getOrElse(bestLag + 1) { scores[bestLag] }
        val denominator = left - 2.0 * center + right
        val correction = if (abs(denominator) > 1e-9) {
            (0.5 * (left - right) / denominator).coerceIn(-0.5, 0.5)
        } else 0.0
        val refinedLag = (bestLag + correction).coerceAtLeast(1.0)
        val bpm = (60.0 * framesPerSecond / refinedLag).coerceIn(60.0, 180.0)
        val beatFrames = framesPerSecond * 60.0 / bpm

        // Estimate beat phase from repeated onset energy, not one isolated loud transient.
        val phaseLimit = ceil(beatFrames).toInt().coerceAtLeast(1)
        var bestPhase = 0
        var bestPhaseScore = Double.NEGATIVE_INFINITY
        for (phase in 0 until phaseLimit) {
            var phaseScore = 0.0
            var frame = phase.toDouble()
            while (frame < count) {
                phaseScore += onset[frame.toInt().coerceIn(0, count - 1)]
                frame += beatFrames
            }
            if (phaseScore > bestPhaseScore) {
                bestPhaseScore = phaseScore
                bestPhase = phase
            }
        }

        return BeatGrid(
            bpm = bpm,
            beatPeriodSeconds = 60.0 / bpm,
            firstBeatSeconds = bestPhase / framesPerSecond,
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
        val beatsElapsed = ((outgoingPositionSeconds - outgoing.firstBeatSeconds) / outgoingBeat)
            .coerceAtLeast(0.0)
        val nextBarBeat = ceil(beatsElapsed / 4.0) * 4.0
        val start = outgoing.firstBeatSeconds + nextBarBeat * outgoingBeat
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
