package com.ar1325.sonicrypt.audio

import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FrequencyAnalysisTest {
    @Test fun analyzerFindsEnergyInUltrasonicBandWhenNyquistAllowsIt() {
        val sampleRate = 48_000
        val samples = ShortArray(12_000) { index ->
            (sin(2.0 * PI * 22_000.0 * index / sampleRate) * 20_000).toInt().toShort()
        }
        val audio = PcmAudio(
            samples, sampleRate, 1, "audio/raw",
            AudioStatistics(0.5, 0.0, 0, FloatArray(100))
        )

        val report = HighFrequencyAnalyzer.analyze(audio)
        assertTrue(report.energyAbove20kPercent != null)
        assertTrue((report.energyAbove20kPercent ?: 0.0) > 80.0)
        assertTrue(report.nyquistHz == 24_000.0)
    }

    @Test fun analyzerDoesNotCallNyquistAbove20kWhenSamplingRateCannotRepresentIt() {
        val sampleRate = 32_000
        val samples = ShortArray(8_192) { index ->
            (sin(2.0 * PI * 1_000.0 * index / sampleRate) * 18_000).toInt().toShort()
        }
        val audio = PcmAudio(
            samples, sampleRate, 1, "audio/raw",
            AudioStatistics(0.5, 0.0, 0, FloatArray(100))
        )

        val report = HighFrequencyAnalyzer.analyze(audio)
        assertNull(report.energyAbove20kPercent)
        assertNull(report.energy16To20kPercent)
    }

    @Test fun analyzerReportsSmallUltrasonicEnergyForLowFrequencyTone() {
        val sampleRate = 48_000
        val samples = ShortArray(8_192) { index ->
            (sin(2.0 * PI * 1_000.0 * index / sampleRate) * 18_000).toInt().toShort()
        }
        val audio = PcmAudio(
            samples, sampleRate, 1, "audio/raw",
            AudioStatistics(0.5, 0.0, 0, FloatArray(100))
        )

        val report = HighFrequencyAnalyzer.analyze(audio)
        assertTrue((report.energyAbove20kPercent ?: 100.0) < 0.1)
    }
}
