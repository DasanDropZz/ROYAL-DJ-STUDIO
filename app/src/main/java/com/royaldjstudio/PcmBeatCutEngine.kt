package com.royaldjstudio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Native PCM beat loop. Decodes the requested beat-length slice and repeats it with
 * AudioTrack MODE_STATIC, so loop boundaries are handled by the audio output layer
 * rather than UI-thread seek polling. Each deck owns its own engine instance.
 */
class PcmBeatCutEngine(private val context: Context) {
    @Volatile private var track: AudioTrack? = null
    @Volatile private var worker: Thread? = null
    private val cancelled = AtomicBoolean(false)

    fun start(uri: Uri, startMs: Long, loopMs: Long, onReady: () -> Unit, onError: (String) -> Unit) {
        stop()
        cancelled.set(false)
        worker = Thread({
            var extractor: MediaExtractor? = null
            var decoder: MediaCodec? = null
            try {
                extractor = MediaExtractor()
                if (uri.scheme == "http" || uri.scheme == "https") extractor.setDataSource(uri.toString()) else extractor.setDataSource(context, uri, null)
                var trackIndex = -1
                var inputFormat: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val f = extractor.getTrackFormat(i)
                    if ((f.getString(MediaFormat.KEY_MIME) ?: "").startsWith("audio/")) {
                        trackIndex = i
                        inputFormat = f
                        break
                    }
                }
                require(trackIndex >= 0 && inputFormat != null) { "No audio stream found for beat cut" }
                extractor.selectTrack(trackIndex)
                val mime = inputFormat.getString(MediaFormat.KEY_MIME)!!
                decoder = MediaCodec.createDecoderByType(mime)
                decoder.configure(inputFormat, null, null, 0)
                decoder.start()
                extractor.seekTo(startMs * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

                var sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                var channels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)
                var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT
                val pcm = ByteArrayOutputStream()
                val info = MediaCodec.BufferInfo()
                var inputDone = false
                var outputDone = false
                val endUs = (startMs + loopMs) * 1000L
                var loopsCollected = 0
                var guard = 0

                while (!outputDone && !cancelled.get() && guard++ < 200_000) {
                    if (!inputDone) {
                        val inputIndex = decoder.dequeueInputBuffer(10_000)
                        if (inputIndex >= 0) {
                            val input = decoder.getInputBuffer(inputIndex)!!
                            input.clear()
                            val size = extractor.readSampleData(input, 0)
                            if (size < 0) {
                                decoder.queueInputBuffer(inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(inputIndex, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }

                    when (val outIndex = decoder.dequeueOutputBuffer(info, 10_000)) {
                        MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val f = decoder.outputFormat
                            sampleRate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)
                            pcmEncoding = try { f.getInteger(MediaFormat.KEY_PCM_ENCODING) } catch (_: Exception) { AudioFormat.ENCODING_PCM_16BIT }
                        }
                        MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                        else -> if (outIndex >= 0) {
                            if (info.size > 0 && info.presentationTimeUs < endUs) {
                                val buffer = decoder.getOutputBuffer(outIndex)!!
                                buffer.position(info.offset)
                                buffer.limit(info.offset + info.size)
                                val bytesPerFrame = channels * 2
                                val block = if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                                    val floats = buffer.slice().order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
                                    val converted = ByteBuffer.allocate(floats.remaining() * 2).order(ByteOrder.LITTLE_ENDIAN)
                                    while (floats.hasRemaining()) converted.putShort((floats.get().coerceIn(-1f, 1f) * 32767f).toInt().toShort())
                                    converted.array()
                                } else {
                                    require(pcmEncoding == AudioFormat.ENCODING_PCM_16BIT) { "Unsupported PCM output encoding: $pcmEncoding" }
                                    ByteArray(buffer.remaining()).also { buffer.get(it) }
                                }
                                val blockFrames = block.size / bytesPerFrame
                                val blockDurationUs = blockFrames * 1_000_000L / sampleRate
                                val blockStartUs = info.presentationTimeUs
                                val wantedStartUs = startMs * 1000L
                                val trimFrames = if (blockStartUs < wantedStartUs) {
                                    (((wantedStartUs - blockStartUs) * sampleRate) / 1_000_000L).toInt().coerceIn(0, blockFrames)
                                } else 0
                                val wantedEndFrames = if (blockStartUs + blockDurationUs > endUs) {
                                    (((endUs - blockStartUs).coerceAtLeast(0L) * sampleRate) / 1_000_000L).toInt().coerceIn(0, blockFrames)
                                } else blockFrames
                                val from = trimFrames * bytesPerFrame
                                val to = maxOf(from, wantedEndFrames * bytesPerFrame)
                                if (to > from) pcm.write(block, from, to - from)
                                if (blockStartUs + blockDurationUs >= endUs) loopsCollected++
                            }
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                            decoder.releaseOutputBuffer(outIndex, false)
                            if (loopsCollected > 0) outputDone = true
                        }
                    }
                }
                check(!cancelled.get()) { "Beat cut cancelled" }
                val decodedBytes = pcm.toByteArray()
                val frameBytes = channels * 2
                val alignedSize = decodedBytes.size - (decodedBytes.size % frameBytes)
                require(alignedSize >= frameBytes * 64) { "Could not decode enough audio for this beat slice" }
                // Crossfade the tail into the head, then loop from the first post-fade frame.
                // This removes the hard discontinuity that caused an audible click/chop at every wrap.
                val fadeFrames = (sampleRate * 0.012).toInt().coerceAtLeast(1).coerceAtMost(alignedSize / frameBytes / 4)
                val pcmBytes = ByteArrayOutputStream(alignedSize)
                val inputPcm = ByteBuffer.wrap(decodedBytes, 0, alignedSize).order(ByteOrder.LITTLE_ENDIAN)
                val samples = ShortArray(alignedSize / 2)
                for (i in samples.indices) samples[i] = inputPcm.short
                for (frame in fadeFrames until (alignedSize / frameBytes - fadeFrames)) {
                    for (channel in 0 until channels) {
                        val sample = samples[frame * channels + channel]
                        pcmBytes.write(sample.toInt() and 0xFF)
                        pcmBytes.write((sample.toInt() shr 8) and 0xFF)
                    }
                }
                for (i in 0 until fadeFrames) {
                    val theta = (i + 1).toDouble() / (fadeFrames + 1) * (Math.PI / 2.0)
                    val tailGain = kotlin.math.cos(theta)
                    val headGain = kotlin.math.sin(theta)
                    for (channel in 0 until channels) {
                        val tail = samples[(alignedSize / frameBytes - fadeFrames + i) * channels + channel].toDouble()
                        val head = samples[i * channels + channel].toDouble()
                        val mixed = (tail * tailGain + head * headGain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        pcmBytes.write(mixed and 0xFF)
                        pcmBytes.write((mixed shr 8) and 0xFF)
                    }
                }
                val bytes = pcmBytes.toByteArray()
                val loopAlignedSize = bytes.size - (bytes.size % frameBytes)
                val audioFormat = if (channels == 1) AudioFormat.CHANNEL_OUT_MONO else AudioFormat.CHANNEL_OUT_STEREO
                val audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(sampleRate).setChannelMask(audioFormat).build())
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(loopAlignedSize)
                    .build()
                val written = audioTrack.write(bytes, 0, loopAlignedSize, AudioTrack.WRITE_BLOCKING)
                require(written == loopAlignedSize) { "Audio output buffer write was incomplete" }
                val frames = loopAlignedSize / frameBytes
                check(audioTrack.setLoopPoints(0, frames, -1) == AudioTrack.SUCCESS) { "Device audio output does not support static looping" }
                if (cancelled.get()) {
                    audioTrack.release()
                } else {
                    track = audioTrack
                    audioTrack.play()
                    onReady()
                }
            } catch (e: Exception) {
                if (!cancelled.get()) onError(e.message ?: "PCM beat loop failed")
            } finally {
                try { decoder?.stop() } catch (_: Exception) {}
                try { decoder?.release() } catch (_: Exception) {}
                try { extractor?.release() } catch (_: Exception) {}
            }
        }, "RoyalPcmBeatCut").also { it.start() }
    }

    fun stop() {
        cancelled.set(true)
        val old = track
        track = null
        try { old?.pause() } catch (_: Exception) {}
        try { old?.flush() } catch (_: Exception) {}
        try { old?.release() } catch (_: Exception) {}
        worker?.interrupt()
        worker = null
    }
}
