package com.ar1325.sonicrypt.audio

import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UltrasonicStegCodecTest {
    private fun carrier(seconds: Double = 4.5, sampleRate: Int = 48_000): ShortArray {
        val frames = (seconds * sampleRate).toInt()
        return ShortArray(frames) { index ->
            (sin(2.0 * PI * 1_000.0 * index / sampleRate) * 2_000).toInt().toShort()
        }
    }

    @Test fun messageRoundTripOnSupportedPcm() {
        val sampleRate = 48_000
        val original = carrier(seconds = 5.0, sampleRate = sampleRate)
        val encoded = UltrasonicStegCodec.embed(original, sampleRate, 1, "hola A55")
        val result = UltrasonicStegCodec.extract(encoded, sampleRate, 1)
        assertEquals("hola A55", result.message)
        assertTrue(result.detail.contains("CRC-32 correcto"))
    }

    @Test fun rejectsSampleRatesBelowNyquistRequirement() {
        val samples = carrier(seconds = 5.0, sampleRate = 44_100)
        assertTrue(runCatching { UltrasonicStegCodec.embed(samples, 44_100, 1, "hola") }.isFailure)
        assertNull(UltrasonicStegCodec.extract(samples, 44_100, 1).message)
    }

    @Test fun stereoRoundTrip() {
        val sampleRate = 48_000
        val mono = carrier(seconds = 5.0, sampleRate = sampleRate)
        val stereo = ShortArray(mono.size * 2) { index -> mono[index / 2] }
        val encoded = UltrasonicStegCodec.embed(stereo, sampleRate, 2, "stereo")
        val result = UltrasonicStegCodec.extract(encoded, sampleRate, 2)
        assertEquals("stereo", result.message)
    }

    @Test fun utf8AccentsAndEmojiRoundTrip() {
        val sampleRate = 48_000
        val original = carrier(seconds = 14.0, sampleRate = sampleRate)
        val message = "señal oculta · Panamá 🔬"
        val encoded = UltrasonicStegCodec.embed(original, sampleRate, 1, message)
        assertEquals(message, UltrasonicStegCodec.extract(encoded, sampleRate, 1).message)
    }

    @Test fun channelCountsAboveStereoAreRejected() {
        val samples = carrier(seconds = 5.0, sampleRate = 48_000)
        assertTrue(runCatching { UltrasonicStegCodec.embed(samples, 48_000, 3, "hola") }.isFailure)
        assertNull(UltrasonicStegCodec.extract(samples, 48_000, 3).message)
    }

    @Test fun noSignatureIsNotReportedAsMessage() {
        val result = UltrasonicStegCodec.extract(carrier(), 48_000, 1)
        assertNull(result.message)
        assertTrue(result.detail.contains("No se encontró la firma"))
    }

    @Test fun largeLeadingOffsetCanBreakCurrentFrameZeroSynchronization() {
        val sampleRate = 48_000
        val source = carrier(seconds = 5.0, sampleRate = sampleRate)
        val encoded = UltrasonicStegCodec.embed(source, sampleRate, 1, "offset")
        val offsetFrames = UltrasonicStegCodec.symbolSamples(sampleRate) + 160
        val shifted = ShortArray(encoded.size + offsetFrames) { index ->
            if (index < offsetFrames) 0 else encoded[index - offsetFrames]
        }
        val result = UltrasonicStegCodec.extract(shifted, sampleRate, 1)
        assertNull(result.message)
    }

    @Test fun corruptedPayloadFailsCrc() {
        val sampleRate = 48_000
        val original = carrier(seconds = 5.0, sampleRate = sampleRate)
        val encoded = UltrasonicStegCodec.embed(original, sampleRate, 1, "A").copyOf()
        val samplesPerSymbol = UltrasonicStegCodec.symbolSamples(sampleRate)
        val payloadBitSymbol = (12 * 8) + 7 // last bit in ASCII 'A' is set
        val start = payloadBitSymbol * samplesPerSymbol
        for (i in start until (start + samplesPerSymbol)) encoded[i] = original[i]
        val result = UltrasonicStegCodec.extract(encoded, sampleRate, 1)
        assertNull(result.message)
        assertTrue(result.detail.contains("falló el CRC-32"))
    }
}
