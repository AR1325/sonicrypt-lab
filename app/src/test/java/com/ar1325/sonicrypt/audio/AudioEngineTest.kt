package com.ar1325.sonicrypt.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioEngineTest {
    @Test fun spectrogramProducesBoundedLogFrequencyMatrix() {
        val sampleRate = 48_000
        val samples = ShortArray(sampleRate) { index ->
            (sin(2.0 * PI * 1_000.0 * index / sampleRate) * 20_000).toInt().toShort()
        }
        val audio = PcmAudio(
            samples = samples,
            sampleRate = sampleRate,
            channels = 1,
            sourceMime = "audio/raw",
            statistics = AudioStatistics(0.5, 0.0, 0, FloatArray(100))
        )

        val spectrum = SpectrogramEngine.compute(audio)
        assertTrue(spectrum.width in 1..420)
        assertEquals(256, spectrum.height)
        assertEquals(spectrum.width * spectrum.height, spectrum.values.size)
        assertTrue(spectrum.values.all { it in 0f..1f })
    }

    @Test fun spectrogramCanInspectTheRightChannelIndependently() {
        val sampleRate = 48_000
        val frames = 12_000
        val samples = ShortArray(frames * 2)
        for (frame in 0 until frames) {
            samples[frame * 2] = (sin(2.0 * PI * 440.0 * frame / sampleRate) * 20_000).toInt().toShort()
            samples[frame * 2 + 1] = (sin(2.0 * PI * 5_000.0 * frame / sampleRate) * 20_000).toInt().toShort()
        }
        val audio = PcmAudio(
            samples, sampleRate, 2, "audio/raw",
            AudioStatistics(0.5, 0.0, 0, FloatArray(200))
        )

        val left = SpectrogramEngine.compute(audio, channelIndex = 0)
        val right = SpectrogramEngine.compute(audio, channelIndex = 1)
        assertTrue(!left.values.contentEquals(right.values))
        assertTrue(runCatching { SpectrogramEngine.compute(audio, channelIndex = 2) }.isFailure)
    }

    @Test fun shortAudioIsRejectedInsteadOfReadingPastTheBuffer() {
        val audio = PcmAudio(
            ShortArray(1_024), 48_000, 1, "audio/raw",
            AudioStatistics(0.5, 0.0, 0, FloatArray(10))
        )
        assertTrue(runCatching { SpectrogramEngine.compute(audio) }.isFailure)
    }

    @Test fun wavWriterCreatesValidPcm16Header() {
        val samples = shortArrayOf(0, 1, -1, 32_767, -32_768)
        val output = WavWriter.toWav(samples, sampleRate = 44_100, channels = 1)
        val buffer = ByteBuffer.wrap(output).order(ByteOrder.LITTLE_ENDIAN)
        val riff = ByteArray(4).also(buffer::get).toString(Charsets.US_ASCII)
        val fileSize = buffer.int
        val wave = ByteArray(4).also(buffer::get).toString(Charsets.US_ASCII)
        assertEquals("RIFF", riff)
        assertEquals("WAVE", wave)
        assertEquals(output.size - 8, fileSize)
        buffer.position(24)
        assertEquals(44_100, buffer.int)
        buffer.position(34)
        assertEquals(16.toShort(), buffer.short)
        assertEquals(44 + samples.size * 2, output.size)
    }
}
