package com.royaldjstudio

import io.github.hsadeghi.demucs.audio.WavFile
import java.io.File
import kotlin.math.abs
import kotlin.math.max

/**
 * Lightweight onset-envelope BPM estimate for PCM WAV files.
 * This is an estimate, not a guaranteed beat-grid/downbeat detector.
 */
object BpmAnalyzer {
    data class Result(val bpm: Float, val firstBeatMs: Long)

    fun analyze(file: File): Result {
        val audio = WavFile.read(file.toPath())
        require(audio.frames() > audio.sampleRate() * 8) { "Use a WAV track longer than 8 seconds for BPM analysis" }
        val rate = audio.sampleRate()
        val framesPerHop = max(1, rate / 100) // 10 ms envelope
        val envelope = ArrayList<Float>()
        val samples = audio.samples()
        val frames = audio.frames()
        val channels = audio.channels()
        var frame = 0
        while (frame + framesPerHop <= frames) {
            var energy = 0.0
            for (i in frame until frame + framesPerHop) {
                var mono = 0.0
                for (c in 0 until channels) mono += samples[c * frames + i]
                mono /= channels
                energy += mono * mono
            }
            envelope.add((energy / framesPerHop).toFloat())
            frame += framesPerHop
        }
        require(envelope.size > 800) { "Not enough audio for BPM analysis" }

        // Positive spectral-flux-like energy changes emphasize drum attacks.
        val onset = FloatArray(envelope.size)
        var mean = 0.0
        for (i in 1 until envelope.size) {
            onset[i] = max(0f, envelope[i] - envelope[i - 1])
            mean += onset[i]
        }
        mean /= onset.size
        for (i in onset.indices) onset[i] = (onset[i] - mean.toFloat()).coerceAtLeast(0f)

        val minLag = 33  // 180 BPM at 100 Hz
        val maxLag = 100 // 60 BPM at 100 Hz
        var bestLag = minLag
        var bestScore = Double.NEGATIVE_INFINITY
        for (lag in minLag..maxLag) {
            var score = 0.0
            var normA = 0.0
            var normB = 0.0
            for (i in lag until onset.size) {
                val a = onset[i].toDouble()
                val b = onset[i - lag].toDouble()
                score += a * b
                normA += a * a
                normB += b * b
            }
            val normalized = score / (kotlin.math.sqrt(normA * normB) + 1e-12)
            if (normalized > bestScore) {
                bestScore = normalized
                bestLag = lag
            }
        }
        var bpm = 6000f / bestLag
        // Prefer common DJ tempo range while retaining half/double-time alternatives.
        while (bpm < 70f) bpm *= 2f
        while (bpm > 150f) bpm /= 2f

        val period = bestLag
        var first = 0
        var firstStrength = 0f
        for (i in 0 until minOf(onset.size, period * 2)) {
            if (onset[i] > firstStrength) {
                firstStrength = onset[i]
                first = i
            }
        }
        return Result(bpm, first * 10L)
    }
}
