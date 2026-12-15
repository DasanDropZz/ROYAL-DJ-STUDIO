package com.royaldjstudio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteOrder

/**
 * Decodes the selected media's audio track through Android MediaCodec into PCM16 WAV.
 * This lets the AI separator accept FLAC, M4A/AAC and MP4 containers when the device
 * has a decoder for the contained audio codec. Video frames are ignored.
 */
object AudioUriDecoder {
    fun decodeToWav(context: Context, uri: Uri, destination: File) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        val raw = File(destination.parentFile ?: context.cacheDir, destination.name + ".pcm.tmp")
        try {
            extractor.setDataSource(context, uri, null)
            var track = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    track = i
                    inputFormat = format
                    break
                }
            }
            require(track >= 0 && inputFormat != null) {
                "No audio track found. MP4 must contain an audio track."
            }
            extractor.selectTrack(track)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME)!!
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(inputFormat, null, null, 0)
            codec.start()

            var sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var pcmEncoding = if (Build.VERSION.SDK_INT >= 24) {
                try { inputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING) } catch (_: Exception) { 2 }
            } else 2
            var inputDone = false
            var outputDone = false
            val info = MediaCodec.BufferInfo()

            raw.outputStream().buffered().use { output ->
                var guard = 0
                while (!outputDone && guard++ < 2_000_000) {
                    if (!inputDone) {
                        val inputIndex = codec.dequeueInputBuffer(10_000)
                        if (inputIndex >= 0) {
                            val inputBuffer = codec.getInputBuffer(inputIndex)!!
                            val size = extractor.readSampleData(inputBuffer, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inputIndex, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }

                    when (val outputIndex = codec.dequeueOutputBuffer(info, 10_000)) {
                        MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val format = codec.outputFormat
                            sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            if (Build.VERSION.SDK_INT >= 24) {
                                pcmEncoding = try { format.getInteger(MediaFormat.KEY_PCM_ENCODING) } catch (_: Exception) { 2 }
                            }
                        }
                        MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                        else -> if (outputIndex >= 0) {
                            if (info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                val buffer = codec.getOutputBuffer(outputIndex)!!
                                buffer.position(info.offset)
                                buffer.limit(info.offset + info.size)
                                if (pcmEncoding == 4) {
                                    val samples = buffer.slice().order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
                                    val bytes = ByteArray(samples.remaining() * 2)
                                    var p = 0
                                    while (samples.hasRemaining()) {
                                        val value = (samples.get().coerceIn(-1f, 1f) * 32767f).toInt()
                                        bytes[p++] = (value and 0xff).toByte()
                                        bytes[p++] = ((value shr 8) and 0xff).toByte()
                                    }
                                    output.write(bytes)
                                } else {
                                    require(pcmEncoding == 2) {
                                        "Unsupported decoder PCM format ($pcmEncoding). Try another audio format."
                                    }
                                    val bytes = ByteArray(info.size)
                                    buffer.get(bytes)
                                    output.write(bytes)
                                }
                            }
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                            codec.releaseOutputBuffer(outputIndex, false)
                        }
                    }
                }
                check(outputDone) { "Audio decoding timed out" }
            }
            require(raw.length() > 44L) { "Decoded audio is empty" }
            writeWaveHeader(raw, destination, sampleRate, channels)
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            extractor.release()
            if (raw.exists()) raw.delete()
        }
    }

    private fun writeWaveHeader(raw: File, wav: File, sampleRate: Int, channels: Int) {
        require(sampleRate > 0 && channels in 1..8) { "Unsupported audio stream format" }
        val dataSize = raw.length()
        require(dataSize <= 0xFFFFFFFFL - 36L) { "Audio is too long for WAV conversion" }
        RandomAccessFile(wav, "rw").use { out ->
            out.setLength(0)
            out.writeBytes("RIFF")
            writeLeInt(out, (36L + dataSize).toInt())
            out.writeBytes("WAVE")
            out.writeBytes("fmt ")
            writeLeInt(out, 16)
            writeLeShort(out, 1)
            writeLeShort(out, channels)
            writeLeInt(out, sampleRate)
            writeLeInt(out, sampleRate * channels * 2)
            writeLeShort(out, channels * 2)
            writeLeShort(out, 16)
            out.writeBytes("data")
            writeLeInt(out, dataSize.toInt())
            raw.inputStream().buffered().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    out.write(buffer, 0, count)
                }
            }
        }
    }

    private fun writeLeShort(out: RandomAccessFile, value: Int) {
        out.write(value and 0xff)
        out.write((value shr 8) and 0xff)
    }

    private fun writeLeInt(out: RandomAccessFile, value: Int) {
        out.write(value and 0xff)
        out.write((value shr 8) and 0xff)
        out.write((value shr 16) and 0xff)
        out.write((value shr 24) and 0xff)
    }
}
