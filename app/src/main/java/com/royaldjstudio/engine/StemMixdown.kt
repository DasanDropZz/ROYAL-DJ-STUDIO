package com.royaldjstudio.engine

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Builds a stereo instrumental mix from the five non-vocal HTDemucs WAV stems. */
object StemMixdown {
    private val instrumentalNames = listOf("drums", "bass", "other", "guitar", "piano")

    fun createInstrumental(stemFiles: Map<String, File>, destination: File): File {
        val files = instrumentalNames.map { name ->
            stemFiles[name]?.takeIf { it.isFile } ?: error("Missing instrumental stem: " + name)
        }
        val streams = files.map { BufferedInputStream(FileInputStream(it), 64 * 1024) }
        try {
            val dataSizes = streams.map { stream ->
                val header = ByteArray(44)
                var offset = 0
                while (offset < header.size) {
                    val count = stream.read(header, offset, header.size - offset)
                    check(count > 0) { "Invalid stem WAV header" }
                    offset += count
                }
                check(String(header, 0, 4, Charsets.US_ASCII) == "RIFF" &&
                    String(header, 8, 4, Charsets.US_ASCII) == "WAVE" &&
                    ByteBuffer.wrap(header, 20, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() == 1 &&
                    ByteBuffer.wrap(header, 22, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() == 2 &&
                    ByteBuffer.wrap(header, 34, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() == 16) {
                    "Expected 16-bit stereo PCM WAV stems"
                }
                ByteBuffer.wrap(header, 40, 4).order(ByteOrder.LITTLE_ENDIAN).int
            }
            val dataSize = dataSizes.minOrNull() ?: error("No instrumental stems")
            require(dataSize > 0 && dataSize % 4 == 0) { "Invalid WAV data size" }
            val sampleBytes = ByteArray(8192)
            val outputBuffer = ByteBuffer.allocate(8192).order(ByteOrder.LITTLE_ENDIAN)
            BufferedOutputStream(FileOutputStream(destination), 128 * 1024).use { out ->
                val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
                header.put("RIFF".toByteArray(Charsets.US_ASCII))
                header.putInt(36 + dataSize)
                header.put("WAVE".toByteArray(Charsets.US_ASCII))
                header.put("fmt ".toByteArray(Charsets.US_ASCII))
                header.putInt(16)
                header.putShort(1)
                header.putShort(2)
                header.putInt(44100)
                header.putInt(44100 * 2 * 2)
                header.putShort(4)
                header.putShort(16)
                header.put("data".toByteArray(Charsets.US_ASCII))
                header.putInt(dataSize)
                out.write(header.array())

                var remaining = dataSize
                while (remaining > 0) {
                    val bytes = minOf(sampleBytes.size, remaining)
                    val aligned = bytes - (bytes % 4)
                    val decoded = Array(streams.size) { index ->
                        val block = ByteArray(aligned)
                        var offset = 0
                        while (offset < aligned) {
                            val count = streams[index].read(block, offset, aligned - offset)
                            check(count > 0) { "Unexpected end of stem WAV" }
                            offset += count
                        }
                        ByteBuffer.wrap(block).order(ByteOrder.LITTLE_ENDIAN)
                    }
                    outputBuffer.clear()
                    for (i in 0 until aligned / 2) {
                        var mixed = 0
                        for (source in decoded) mixed += source.short.toInt()
                        outputBuffer.putShort(mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                    }
                    out.write(outputBuffer.array(), 0, aligned)
                    remaining -= aligned
                }
            }
            return destination
        } finally {
            streams.forEach { runCatching { it.close() } }
        }
    }
}
