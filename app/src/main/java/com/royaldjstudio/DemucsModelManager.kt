package com.royaldjstudio

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Downloads the official exported HT-Demucs ONNX graph once.
 * The graph and its sidecar are kept in app-private storage and are usable offline afterwards.
 */
object DemucsModelManager {
    private const val BASE = "https://huggingface.co/HRSadeghi/demucs-onnx/resolve/main/"
    private const val MODEL = "htdemucs_fp16"
    private const val MODEL_FILE = "$MODEL.onnx"
    private const val SIDECAR_FILE = "$MODEL.json"

    fun modelFile(context: Context): File = File(File(context.filesDir, "demucs"), MODEL_FILE)

    fun ensureModel(context: Context, progress: (Long, Long) -> Unit = { _, _ -> }): File {
        val directory = File(context.filesDir, "demucs")
        if (!directory.exists() && !directory.mkdirs()) error("Cannot create model directory")
        val model = File(directory, MODEL_FILE)
        val sidecar = File(directory, SIDECAR_FILE)
        if (model.isFile && model.length() > 50_000_000L && sidecar.isFile && sidecar.length() > 100L) return model
        download(BASE + MODEL_FILE, model, progress)
        download(BASE + SIDECAR_FILE, sidecar) { _, _ -> }
        return model
    }

    private fun download(url: String, destination: File, progress: (Long, Long) -> Unit) {
        val temp = File(destination.parentFile, destination.name + ".download")
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 60000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "ROYAL-DJ-STUDIO/1.0")
        }
        try {
            connection.connect()
            if (connection.responseCode !in 200..299) error("Model download failed: HTTP ${connection.responseCode}")
            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                temp.outputStream().buffered().use { output ->
                    val buffer = ByteArray(1024 * 1024)
                    var received = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        received += count
                        progress(received, total)
                    }
                }
            }
            if (temp.length() < 100L) error("Downloaded model file is incomplete")
            if (destination.exists()) destination.delete()
            if (!temp.renameTo(destination)) error("Cannot save downloaded model")
        } finally {
            connection.disconnect()
            if (temp.exists()) temp.delete()
        }
    }
}
