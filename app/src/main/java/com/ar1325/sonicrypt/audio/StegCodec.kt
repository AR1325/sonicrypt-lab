package com.ar1325.sonicrypt.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.CharBuffer
import java.util.zip.CRC32
import java.nio.charset.CodingErrorAction

/** SoniCrypt's own LSB container. Extraction only recognizes this documented signature. */
object StegCodec {
    private val MAGIC = byteArrayOf('S'.code.toByte(), 'C'.code.toByte(), 'L'.code.toByte(), '1'.code.toByte())
    private const val HEADER_BYTES = 12

    data class Extraction(val message: String?, val detail: String, val payloadBytes: Int = 0)

    data class LsbCandidate(
        val source: String,
        /** Starting sample in the selected stream (interleaved PCM or one channel). */
        val sampleOffset: Int,
        val bitOrder: String,
        val text: String,
        val printableRatio: Double,
        val score: Int
    )

    fun capacityBytes(sampleCount: Int): Int = (sampleCount / 8 - HEADER_BYTES).coerceAtLeast(0)

    fun embed(samples: ShortArray, message: String): ShortArray {
        val content = message.toByteArray(Charsets.UTF_8)
        require(content.isNotEmpty()) { "Escribe un mensaje antes de ocultarlo." }
        require(content.size <= capacityBytes(samples.size)) {
            "El mensaje ocupa ${content.size} bytes, pero el audio admite ${capacityBytes(samples.size)} bytes con este método."
        }
        val crc = CRC32().apply { update(content) }.value.toInt()
        val header = ByteBuffer.allocate(HEADER_BYTES).order(ByteOrder.BIG_ENDIAN)
            .put(MAGIC)
            .putInt(content.size)
            .putInt(crc)
            .array()
        val payload = header + content
        val result = samples.copyOf()
        var bitIndex = 0
        for (byte in payload) {
            for (bit in 0..7) {
                val bitValue = (byte.toInt() ushr bit) and 1
                val sample = result[bitIndex]
                result[bitIndex] = ((sample.toInt() and 0xFFFE) or bitValue).toShort()
                bitIndex++
            }
        }
        return result
    }

    fun extract(samples: ShortArray): Extraction {
        if (samples.size < HEADER_BYTES * 8) {
            return Extraction(null, "No hay suficientes muestras para contener una cabecera SoniCrypt.")
        }
        val header = readBytes(samples, 0, HEADER_BYTES)
        if (!header.copyOfRange(0, 4).contentEquals(MAGIC)) {
            return Extraction(null, "No se encontró la firma LSB de SoniCrypt. Esto no descarta otros métodos de esteganografía.")
        }
        val buffer = ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN)
        buffer.position(4)
        val length = buffer.int
        val expectedCrc = buffer.int
        if (length <= 0 || length > capacityBytes(samples.size)) {
            return Extraction(null, "La cabecera indica una longitud inválida o superior a la capacidad del audio.")
        }
        val payload = readBytes(samples, HEADER_BYTES * 8, length)
        val actualCrc = CRC32().apply { update(payload) }.value.toInt()
        if (actualCrc != expectedCrc) {
            return Extraction(null, "Se detectó la firma, pero la comprobación de integridad falló. El audio pudo alterarse o recomprimirse.")
        }
        val decoded = runCatching { String(payload, Charsets.UTF_8) }.getOrNull()
            ?: return Extraction(null, "Los datos recuperados no forman texto UTF-8 válido.")
        return Extraction(decoded, "Mensaje recuperado y comprobación CRC-32 correcta.", length)
    }


    /**
     * Heuristic probe for plain UTF-8 text stored in PCM least-significant bits.
     * It checks interleaved samples and each individual channel, a bounded range of
     * possible starting sample offsets, and both bit orders. It does not claim to find
     * arbitrary steganographic formats.
     */
    fun probeText(
        samples: ShortArray,
        channels: Int = 1,
        maxBytes: Int = 384,
        maxStartSampleOffset: Int = 255
    ): List<LsbCandidate> {
        if (samples.isEmpty() || channels !in 1..8 || samples.size < channels * 8) return emptyList()
        val boundedMaxBytes = maxBytes.coerceIn(20, 2_048)
        val boundedStartOffset = maxStartSampleOffset.coerceIn(0, 1_024)
        val candidates = mutableListOf<LsbCandidate>()
        val sources = mutableListOf<Pair<String, (Int) -> Short>>()
        sources += "PCM intercalado" to { index -> samples[index] }
        if (channels > 1) {
            val frames = samples.size / channels
            if (frames >= 8) {
                for (channel in 0 until channels) {
                    sources += "Canal ${channel + 1}" to { frame -> samples[frame * channels + channel] }
                }
            }
        }

        for ((sourceName, sampleAt) in sources) {
            val sourceLength = if (sourceName == "PCM intercalado") samples.size else samples.size / channels
            val lastStartOffset = minOf(boundedStartOffset, sourceLength - 20 * 8)
            if (lastStartOffset < 0) continue
            for (sampleOffset in 0..lastStartOffset) {
                val byteCount = minOf(boundedMaxBytes, (sourceLength - sampleOffset) / 8)
                if (byteCount < 20) continue
                for (msbFirst in listOf(false, true)) {
                    val bytes = ByteArray(byteCount)
                    for (byteIndex in 0 until byteCount) {
                        var value = 0
                        for (bitIndex in 0..7) {
                            val bit = sampleAt(sampleOffset + byteIndex * 8 + bitIndex).toInt() and 1
                            val targetBit = if (msbFirst) 7 - bitIndex else bitIndex
                            value = value or (bit shl targetBit)
                        }
                        bytes[byteIndex] = value.toByte()
                    }
                    val decoded = decodeUtf8Prefix(bytes)?.trimEnd('\u0000')?.trim() ?: continue
                    if (decoded.length < 20) continue
                    val printable = decoded.count { it.isLetterOrDigit() || it.isWhitespace() || it in ".,;:!?¿¡'\"-()áéíóúüñÁÉÍÓÚÜÑ" }
                    val printableRatio = printable.toDouble() / decoded.length
                    val letters = decoded.count(Char::isLetter).toDouble() / decoded.length
                    val vowelRatio = decoded.count { it.lowercaseChar() in "aeiouáéíóúü" }.toDouble() / decoded.count(Char::isLetter).coerceAtLeast(1)
                    if (printableRatio < 0.92 || letters < 0.45 || vowelRatio !in 0.12..0.68) continue
                    val score = ((printableRatio * 65.0) + (letters * 20.0) + ((1.0 - kotlin.math.abs(vowelRatio - 0.43) / 0.35).coerceIn(0.0, 1.0) * 15.0)).toInt()
                    candidates += LsbCandidate(sourceName, sampleOffset, if (msbFirst) "MSB primero" else "LSB primero", decoded.take(240), printableRatio, score)
                }
            }
        }
        return candidates.distinctBy { "${it.source}:${it.sampleOffset}:${it.bitOrder}:${it.text}" }
            .sortedWith(compareByDescending<LsbCandidate> { it.score }.thenByDescending { it.text.length })
            .take(8)
    }

    /** Decodes the longest valid UTF-8 prefix, allowing unrelated audio bits after a payload. */
    private fun decodeUtf8Prefix(bytes: ByteArray): String? = runCatching {
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val input = ByteBuffer.wrap(bytes)
        val output = CharBuffer.allocate(bytes.size)
        decoder.decode(input, output, false)
        if (output.position() == 0) null else {
            output.flip()
            output.toString()
        }
    }.getOrNull()

    private fun readBytes(samples: ShortArray, startBit: Int, length: Int): ByteArray {
        val result = ByteArray(length)
        var sampleIndex = startBit
        for (byteIndex in 0 until length) {
            var value = 0
            for (bit in 0..7) {
                value = value or ((samples[sampleIndex].toInt() and 1) shl bit)
                sampleIndex++
            }
            result[byteIndex] = value.toByte()
        }
        return result
    }
}
