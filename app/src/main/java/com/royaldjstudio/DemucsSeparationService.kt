package com.royaldjstudio

import android.content.Context
import io.github.hsadeghi.demucs.Separator
import io.github.hsadeghi.demucs.SessionFactory
import io.github.hsadeghi.demucs.audio.AudioBuffer
import io.github.hsadeghi.demucs.audio.SincResampler
import io.github.hsadeghi.demucs.audio.WavFile
import io.github.hsadeghi.demucs.audio.WavWriter
import java.io.File

/**
 * Offline four-stem HT-Demucs runner. Input is currently PCM WAV; compressed audio decoding
 * is deliberately kept outside this DSP layer so it can be supplied by Android MediaCodec.
 */
object DemucsSeparationService {
    data class Result(val files: Map<String, File>, val sampleRate: Int, val channels: Int)

    fun separateWav(
        context: Context,
        input: File,
        outputDirectory: File,
        progress: (Int, Int) -> Unit = { _, _ -> }
    ): Result {
        require(input.isFile) { "Choose an existing WAV file" }
        // Always validate both the ONNX graph and its matching sidecar before opening a session.
        // This also repairs an interrupted / partial first-time model download.
        val model = DemucsModelManager.ensureModel(context)
        val audio = WavFile.read(input.toPath())
        require(audio.frames() > 0) { "Audio file is empty" }

        val options = Separator.Options().apply {
            session.device = SessionFactory.Device.CPU
            batch = 1
            pipeline = false
        }
        if (!outputDirectory.exists() && !outputDirectory.mkdirs()) error("Cannot create output folder")
        val outputs = linkedMapOf<String, File>()
        val writers = mutableListOf<WavWriter>()
        try {
            Separator(model.toPath(), options).use { separator ->
                val config = separator.config()
                val prepared: AudioBuffer = SincResampler.resample(audio, config.sampleRate()).remix(config.channels())
                val sources = config.sources()
                for (source in sources) {
                    val safeName = source.lowercase().replace(Regex("[^a-z0-9_-]"), "_")
                    val file = File(outputDirectory, "${input.nameWithoutExtension}_${safeName}.wav")
                    outputs[source] = file
                    writers += WavWriter(file.toPath(), config.sampleRate(), config.channels(), WavWriter.Format.INT16)
                }
                separator.separate(prepared.samples(), prepared.frames(),
                    { _, count, block ->
                        val channels = config.channels()
                        for (stem in sources.indices) {
                            writers[stem].write(block, stem * channels * count, count, count)
                        }
                    },
                    { done, total -> progress(done, total) }
                )
                return Result(outputs, config.sampleRate(), config.channels())
            }
        } finally {
            writers.forEach { try { it.close() } catch (_: Exception) {} }
        }
    }
}
