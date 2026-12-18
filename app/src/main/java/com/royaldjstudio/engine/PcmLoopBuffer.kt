package com.royaldjstudio.engine

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Sample-frame loop renderer for interleaved Float PCM.
 *
 * The source buffer is immutable. The renderer writes into a caller-owned output
 * buffer and performs an equal-power tail-to-head crossfade at each loop boundary.
 * It is deliberately independent of Android so the DSP can be verified before it
 * is connected to the live AudioTrack transport.
 */
class PcmLoopBuffer(
    private val pcm: FloatArray,
    private val channels: Int,
    val loopStartFrame: Int,
    val loopEndFrameExclusive: Int,
    crossfadeFrames: Int
) {
    private val loopLength: Int
    private val fadeFrames: Int
    private var cursorFrame: Int = loopStartFrame

    init {
        require(channels > 0) { "channels must be positive" }
        require(pcm.isNotEmpty() && pcm.size % channels == 0) { "PCM must contain complete frames" }
        val totalFrames = pcm.size / channels
        require(loopStartFrame >= 0 && loopEndFrameExclusive <= totalFrames &&
            loopEndFrameExclusive > loopStartFrame) { "Invalid loop frame range" }
        loopLength = loopEndFrameExclusive - loopStartFrame
        fadeFrames = crossfadeFrames.coerceIn(0, loopLength / 2)
    }

    val positionFrame: Int get() = cursorFrame

    fun reset() {
        cursorFrame = loopStartFrame
    }

    /**
     * Fills [output] with exactly [frameCount] frames. Output must be interleaved
     * using the same channel count as the source. No allocation occurs per frame.
     */
    fun render(output: FloatArray, frameCount: Int) {
        require(frameCount >= 0 && output.size >= frameCount * channels) {
            "Output buffer is too small"
        }
        repeat(frameCount) { outFrame ->
            val framesToEnd = loopEndFrameExclusive - cursorFrame
            val fading = fadeFrames > 0 && framesToEnd <= fadeFrames
            val fadeIndex = if (fading) fadeFrames - framesToEnd else 0
            val progress = if (fading) (fadeIndex + 0.5) / fadeFrames else 0.0
            val tailGain = if (fading) cos(progress * PI / 2.0).toFloat() else 1f
            val headGain = if (fading) sin(progress * PI / 2.0).toFloat() else 0f
            val headFrame = loopStartFrame + fadeIndex

            for (channel in 0 until channels) {
                val tail = pcm[cursorFrame * channels + channel]
                output[outFrame * channels + channel] = if (fading) {
                    val head = pcm[headFrame * channels + channel]
                    (tail * tailGain + head * headGain).coerceIn(-1f, 1f)
                } else tail
            }

            cursorFrame++
            if (cursorFrame >= loopEndFrameExclusive) {
                cursorFrame = loopStartFrame + fadeFrames
            }
        }
    }
}
