package com.royaldjstudio.engine

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Full-track stereo PCM -> on-device HTDemucs-6s separation. */
object StemSeparationManager {
    data class Result(val directory: File, val stems: Map<String, File>, val durationSeconds: Double)
    private val nativeMutex = Mutex()

    suspend fun separateTrack(context: Context, uri: Uri, deck: String, onProgress: (String) -> Unit = {}): Result =
        withContext(Dispatchers.IO) {
            require(deck == "A" || deck == "B") { "Deck must be A or B" }
            val job = currentCoroutineContext()[Job]
            val root = File(context.cacheDir, "royal_rave_stems/deck_" + deck).apply { mkdirs() }
            val raw = File(root, "source_stereo_f32.raw")
            val prepared = File(root, "prepared_44100_stereo_f32.raw")
            val output = File(root, "stems").apply { mkdirs() }
            try {
                currentCoroutineContext().ensureActive()
                onProgress("Checking Demucs AI model")
                val model = DemucsModelManager.ensureModel(context) { downloaded, total ->
                    if (total > 0) onProgress("Downloading AI model " + (downloaded * 100 / total) + "%")
                    else onProgress("Downloading AI model")
                }
                currentCoroutineContext().ensureActive()
                onProgress("Decoding full stereo audio")
                val sourceRate = decodeStereoFloat32(context, uri, raw) { job?.isActive != false }
                currentCoroutineContext().ensureActive()
                require(sourceRate.second > 0.5) { "Audio file is too short or could not be decoded" }

                nativeMutex.withLock {
                    currentCoroutineContext().ensureActive()
                    onProgress("Loading HTDemucs-6s model")
                    NativeEngine.loadModel(model.absolutePath)
                    onProgress("Preparing 44.1 kHz stereo audio")
                    NativeEngine.prepareInput(
                        raw.absolutePath, sourceRate.first, 2, prepared.absolutePath,
                        NativeEngine.ProgressListener { fraction, stage ->
                            onProgress("Preparing audio " + (fraction * 100).toInt() + "% • " + stage)
                            job?.isActive != false
                        }
                    )
                    currentCoroutineContext().ensureActive()
                    onProgress("Separating six audio stems")
                    NativeEngine.separate(
                        prepared = prepared.absolutePath,
                        outDir = output.absolutePath,
                        selected = NativeEngine.SOURCES.toSet(),
                        threads = 1,
                        computeThreads = 4,
                        gpu = true,
                        listener = NativeEngine.ProgressListener { fraction, stage ->
                            onProgress("AI separation " + (fraction * 100).toInt() + "% • " + stage)
                            job?.isActive != false
                        }
                    )
                }
                currentCoroutineContext().ensureActive()
                val stems = NativeEngine.SOURCES.associateWith { name ->
                    File(output, name + ".wav").also { check(it.isFile && it.length() > 44L) { "Missing output stem: " + name } }
                }
                onProgress("Six stems ready")
                Result(output, stems, sourceRate.second)
            } catch (error: Throwable) {
                output.listFiles()?.forEach { it.delete() }
                throw error
            } finally {
                raw.delete()
                prepared.delete()
            }
        }

    /** Decode to interleaved stereo float32 little-endian; native engine resamples to 44.1 kHz. */
    private fun decodeStereoFloat32(
        context: Context, uri: Uri, destination: File, keepGoing: () -> Boolean
    ): Pair<Int, Double> {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var sampleRate = 0
        var totalFrames = 0L
        try {
            extractor.setDataSource(context, uri, null)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (index in 0 until extractor.trackCount) {
                val candidate = extractor.getTrackFormat(index)
                if (candidate.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    trackIndex = index
                    format = candidate
                    break
                }
            }
            require(trackIndex >= 0 && format != null) { "No supported audio track" }
            sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            extractor.selectTrack(trackIndex)
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(format, null, null, 0)
            codec.start()

            BufferedOutputStream(FileOutputStream(destination), 1024 * 1024).use { output ->
                var inputDone = false
                var outputDone = false
                var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                var encoding = AudioFormat.ENCODING_PCM_16BIT
                val info = MediaCodec.BufferInfo()
                while (!outputDone) {
                    if (!keepGoing()) throw kotlinx.coroutines.CancellationException("Stem separation cancelled")
                    if (!inputDone) {
                        val inputIndex = codec.dequeueInputBuffer(10_000)
                        if (inputIndex >= 0) {
                            val inputBuffer = codec.getInputBuffer(inputIndex)!!
                            inputBuffer.clear()
                            val size = extractor.readSampleData(inputBuffer, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inputIndex, 0, size, extractor.sampleTime.coerceAtLeast(0L), 0)
                                extractor.advance()
                            }
                        }
                    }
                    when (val outputIndex = codec.dequeueOutputBuffer(info, 10_000)) {
                        MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFormat = codec.outputFormat
                            sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            channels = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            encoding = if (outFormat.containsKey(MediaFormat.KEY_PCM_ENCODING))
                                outFormat.getInteger(MediaFormat.KEY_PCM_ENCODING) else AudioFormat.ENCODING_PCM_16BIT
                        }
                        MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                        else -> if (outputIndex >= 0) {
                            val buffer = codec.getOutputBuffer(outputIndex)
                            if (buffer != null && info.size > 0) {
                                buffer.position(info.offset)
                                buffer.limit(info.offset + info.size)
                                val pcm = buffer.slice().order(ByteOrder.nativeOrder())
                                val bytesPerSample = if (encoding == AudioFormat.ENCODING_PCM_FLOAT) 4 else 2
                                val channelCount = channels.coerceAtLeast(1)
                                val frames = info.size / (bytesPerSample * channelCount)
                                val out = ByteBuffer.allocate(frames * 8).order(ByteOrder.LITTLE_ENDIAN)
                                repeat(frames) {
                                    var left = 0f
                                    var right = 0f
                                    repeat(channelCount) { channel ->
                                        val value = if (encoding == AudioFormat.ENCODING_PCM_FLOAT)
                                            pcm.float.coerceIn(-1f, 1f) else (pcm.short / 32768f).coerceIn(-1f, 1f)
                                        if (channel == 0) left = value
                                        if (channel == 1) right = value
                                    }
                                    if (channelCount == 1) right = left
                                    out.putFloat(left)
                                    out.putFloat(right)
                                }
                                output.write(out.array())
                                totalFrames += frames
                            }
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                            codec.releaseOutputBuffer(outputIndex, false)
                        }
                    }
                }
            }
            return sampleRate to (totalFrames.toDouble() / sampleRate.coerceAtLeast(1))
        } finally {
            runCatching { codec?.stop() }
            codec?.release()
            extractor.release()
        }
    }
}
