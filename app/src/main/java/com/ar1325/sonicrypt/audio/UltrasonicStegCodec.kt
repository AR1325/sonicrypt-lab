package com.ar1325.sonicrypt.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.CodingErrorAction
import java.util.zip.CRC32
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Experimental frequency-domain payload using two high-frequency carriers.
 * It is deliberately separate from the sample-LSB codec.
 */
object UltrasonicStegCodec {
    private val MAGIC = byteArrayOf('S'.code.toByte(), 'C'.code.toByte(), 'U'.code.toByte(), '1'.code.toByte())
    private const val HEADER_BYTES = 12
    private const val MIN_SAMPLE_RATE = 48_000
    private const val SYMBOL_MILLIS = 30
    private const val FREQUENCY_ZERO_HZ = 20_500.0
    private const val FREQUENCY_ONE_HZ = 22_500.0
    private const val AMPLITUDE = 0.002
    private const val FADE_MILLIS = 3

    data class Extraction(val message: String?, val detail: String, val payloadBytes: Int = 0)

    fun isSupported(sampleRate: Int, channels: Int): Boolean = sampleRate >= MIN_SAMPLE_RATE && channels in 1..2

    fun symbolSamples(sampleRate: Int): Int = (sampleRate * SYMBOL_MILLIS / 1_000).coerceAtLeast(512)

    fun capacityBytes(sampleCount: Int, sampleRate: Int, channels: Int): Int {
        if (!isSupported(sampleRate, channels) || sampleCount <= 0) return 0
        val frames = sampleCount / channels
        val completeSymbols = frames / symbolSamples(sampleRate)
        return (completeSymbols / 8 - HEADER_BYTES).coerceAtLeast(0)
    }

    fun embed(samples: ShortArray, sampleRate: Int, channels: Int, message: String): ShortArray {
        require(isSupported(sampleRate, channels)) {
            "El modo ultrasónico experimental requiere PCM mono/estéreo y una frecuencia de muestreo de al menos 48 kHz."
        }
        require(samples.isNotEmpty() && samples.size % channels == 0) { "El búfer PCM no tiene una longitud válida para sus canales." }
        val content = message.toByteArray(Charsets.UTF_8)
        require(content.isNotEmpty()) { "Escribe un mensaje antes de ocultarlo." }
        val capacity = capacityBytes(samples.size, sampleRate, channels)
        require(content.size <= capacity) {
            "El audio admite aproximadamente $capacity bytes con la modulación ultrasónica de esta versión."
        }

        val crc = CRC32().apply { update(content) }.value.toInt()
        val header = ByteBuffer.allocate(HEADER_BYTES).order(ByteOrder.BIG_ENDIAN)
            .put(MAGIC)
            .putInt(content.size)
            .putInt(crc)
            .array()
        val payload = header + content
        val output = samples.copyOf()
        val samplesPerSymbol = symbolSamples(sampleRate)
        val fadeSamples = (sampleRate * FADE_MILLIS / 1_000).coerceAtLeast(1)

        for (byteIndex in payload.indices) {
            val byte = payload[byteIndex].toInt() and 0xff
            for (bitIndex in 0..7) {
                val bit = (byte ushr (7 - bitIndex)) and 1
                val symbolIndex = byteIndex * 8 + bitIndex
                val startFrame = symbolIndex * samplesPerSymbol
                val frequency = if (bit == 0) FREQUENCY_ZERO_HZ else FREQUENCY_ONE_HZ
                for (offset in 0 until samplesPerSymbol) {
                    val edge = minOf(1.0, offset.toDouble() / fadeSamples, (samplesPerSymbol - 1 - offset).toDouble() / fadeSamples)
                    val envelope = edge.coerceIn(0.0, 1.0)
                    val phase = 2.0 * PI * frequency * (startFrame + offset) / sampleRate
                    val addition = (sin(phase) * AMPLITUDE * envelope * Short.MAX_VALUE).toInt()
                    val base = (startFrame + offset) * channels
                    for (channel in 0 until channels) {
                        val index = base + channel
                        output[index] = (output[index].toInt() + addition).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                }
            }
        }
        return output
    }

    fun extract(samples: ShortArray, sampleRate: Int, channels: Int): Extraction {
        if (!isSupported(sampleRate, channels)) {
            return Extraction(null, "El análisis ultrasónico requiere PCM mono/estéreo y una frecuencia de muestreo de al menos 48 kHz.")
        }
        if (samples.isEmpty() || samples.size % channels != 0) {
            return Extraction(null, "El búfer PCM no tiene una longitud válida para sus canales.")
        }
        val capacity = capacityBytes(samples.size, sampleRate, channels)
        if (capacity <= 0) {
            return Extraction(null, "El audio no contiene suficientes símbolos para una cabecera ultrasónica completa.")
        }

        val samplesPerSymbol = symbolSamples(sampleRate)
        val fadeSamples = (sampleRate * FADE_MILLIS / 1_000).coerceAtLeast(1)
        val coefficients = CarrierCoefficients(samplesPerSymbol, sampleRate, fadeSamples)
        val header = readBytes(samples, channels, samplesPerSymbol, coefficients, HEADER_BYTES)
            ?: return Extraction(null, "No se pudo leer una cabecera ultrasónica completa.")
        if (!header.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
            return Extraction(null, "No se encontró la firma ultrasónica SoniCrypt SCU1. Esto no descarta otros métodos de ocultamiento.")
        }

        val headerBuffer = ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN)
        headerBuffer.position(MAGIC.size)
        val length = headerBuffer.int
        val expectedCrc = headerBuffer.int
        if (length <= 0 || length > capacity) {
            return Extraction(null, "La cabecera ultrasónica indica una longitud inválida o superior a la capacidad del audio.")
        }
        val payload = readBytes(samples, channels, samplesPerSymbol, coefficients, HEADER_BYTES + length)
            ?: return Extraction(null, "El audio no contiene todos los símbolos del mensaje indicado.")
        val content = payload.copyOfRange(HEADER_BYTES, payload.size)
        val actualCrc = CRC32().apply { update(content) }.value.toInt()
        if (actualCrc != expectedCrc) {
            return Extraction(null, "Se encontró la firma SCU1, pero falló el CRC-32. El audio pudo alterarse, filtrarse o recomprimirse.")
        }
        val decoded = decodeStrictUtf8(content)
            ?: return Extraction(null, "Los datos recuperados no forman texto UTF-8 válido.")
        return Extraction(decoded, "Mensaje recuperado mediante modulación de tonos altos; CRC-32 correcto.", length)
    }

    private fun readBytes(
        samples: ShortArray,
        channels: Int,
        samplesPerSymbol: Int,
        coefficients: CarrierCoefficients,
        byteCount: Int
    ): ByteArray? {
        val requiredSymbols = byteCount.toLong() * 8L
        val availableFrames = samples.size / channels
        if (requiredSymbols * samplesPerSymbol > availableFrames) return null
        val result = ByteArray(byteCount)
        for (byteIndex in 0 until byteCount) {
            var value = 0
            for (bitIndex in 0..7) {
                val symbolIndex = byteIndex * 8 + bitIndex
                val startFrame = symbolIndex * samplesPerSymbol
                var realZero = 0.0
                var imagZero = 0.0
                var realOne = 0.0
                var imagOne = 0.0
                for (offset in coefficients.fadeSamples until (samplesPerSymbol - coefficients.fadeSamples)) {
                    val base = (startFrame + offset) * channels
                    var sample = 0.0
                    for (channel in 0 until channels) sample += samples[base + channel].toDouble() / (Short.MAX_VALUE.toDouble() * channels)
                    realZero += sample * coefficients.cosZero[offset]
                    imagZero += sample * coefficients.sinZero[offset]
                    realOne += sample * coefficients.cosOne[offset]
                    imagOne += sample * coefficients.sinOne[offset]
                }
                val zeroPower = realZero * realZero + imagZero * imagZero
                val onePower = realOne * realOne + imagOne * imagOne
                val bit = if (onePower > zeroPower) 1 else 0
                value = (value shl 1) or bit
            }
            result[byteIndex] = value.toByte()
        }
        return result
    }

    private class CarrierCoefficients(samplesPerSymbol: Int, sampleRate: Int, val fadeSamples: Int) {
        val cosZero = DoubleArray(samplesPerSymbol)
        val sinZero = DoubleArray(samplesPerSymbol)
        val cosOne = DoubleArray(samplesPerSymbol)
        val sinOne = DoubleArray(samplesPerSymbol)

        init {
            for (index in 0 until samplesPerSymbol) {
                val zeroPhase = 2.0 * PI * FREQUENCY_ZERO_HZ * index / sampleRate
                val onePhase = 2.0 * PI * FREQUENCY_ONE_HZ * index / sampleRate
                cosZero[index] = cos(zeroPhase)
                sinZero[index] = sin(zeroPhase)
                cosOne[index] = cos(onePhase)
                sinOne[index] = sin(onePhase)
            }
        }
    }

    private fun decodeStrictUtf8(bytes: ByteArray): String? = runCatching {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    }.getOrNull()
}
