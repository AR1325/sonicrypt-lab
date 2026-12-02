package com.ar1325.sonicrypt.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sin

/** Relative spectral energy in the upper audio bands. This is a signal metric, not steganography proof. */
data class HighFrequencyReport(
    val channelIndex: Int,
    val sampleRate: Int,
    val nyquistHz: Double,
    val windowsAnalyzed: Int,
    val energy16To20kPercent: Double?,
    val energyAbove20kPercent: Double?
)

object HighFrequencyAnalyzer {
    private const val FFT_SIZE = 4_096
    private const val MAX_WINDOWS = 48

    /**
     * Estimates how much non-DC spectral energy is found in 16–20 kHz and above 20 kHz.
     * Windows are distributed across the full decoded track to keep work bounded on phones.
     */
    fun analyze(audio: PcmAudio, channelIndex: Int = 0): HighFrequencyReport {
        require(channelIndex in 0 until audio.channels) { "El canal seleccionado no existe en este audio." }
        require(audio.sampleRate > 0) { "La frecuencia de muestreo no es válida." }
        require(audio.frames >= FFT_SIZE) { "Se necesitan al menos ${FFT_SIZE} frames para analizar las bandas altas." }

        val nyquist = audio.sampleRate / 2.0
        val has16kBand = nyquist > 16_000.0
        val hasUltrasonicBand = nyquist > 20_000.0
        val lastStart = audio.frames - FFT_SIZE
        val windows = minOf(MAX_WINDOWS, 1 + lastStart / (FFT_SIZE / 2)).coerceAtLeast(1)
        val hopRange = DoubleArray(windows) { index ->
            if (windows == 1) 0.0 else index.toDouble() * lastStart / (windows - 1)
        }
        val real = DoubleArray(FFT_SIZE)
        val imag = DoubleArray(FFT_SIZE)
        var totalEnergy = 0.0
        var band16To20Energy = 0.0
        var above20Energy = 0.0

        for (windowIndex in 0 until windows) {
            val startFrame = hopRange[windowIndex].toInt()
            for (sampleIndex in 0 until FFT_SIZE) {
                val sample = audio.samples[(startFrame + sampleIndex) * audio.channels + channelIndex] / 32768.0
                val hann = 0.5 - 0.5 * cos(2.0 * PI * sampleIndex / (FFT_SIZE - 1))
                real[sampleIndex] = sample * hann
                imag[sampleIndex] = 0.0
            }
            fft(real, imag)
            for (bin in 1..(FFT_SIZE / 2)) {
                val frequency = bin * audio.sampleRate.toDouble() / FFT_SIZE
                val power = real[bin] * real[bin] + imag[bin] * imag[bin]
                totalEnergy += power
                if (frequency in 16_000.0..<20_000.0) band16To20Energy += power
                if (frequency >= 20_000.0) above20Energy += power
            }
        }

        fun percentage(value: Double): Double =
            if (totalEnergy <= 1e-18) 0.0 else (value / totalEnergy * 100.0).coerceIn(0.0, 100.0)

        return HighFrequencyReport(
            channelIndex = channelIndex,
            sampleRate = audio.sampleRate,
            nyquistHz = nyquist,
            windowsAnalyzed = windows,
            energy16To20kPercent = if (has16kBand) percentage(band16To20Energy) else null,
            energyAbove20kPercent = if (hasUltrasonicBand) percentage(above20Energy) else null
        )
    }

    private fun fft(real: DoubleArray, imag: DoubleArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) {
                val realValue = real[i]; real[i] = real[j]; real[j] = realValue
                val imagValue = imag[i]; imag[i] = imag[j]; imag[j] = imagValue
            }
        }
        var length = 2
        while (length <= n) {
            val angle = -2.0 * PI / length
            val rootReal = cos(angle)
            val rootImag = sin(angle)
            var block = 0
            while (block < n) {
                var factorReal = 1.0
                var factorImag = 0.0
                for (offset in 0 until length / 2) {
                    val even = block + offset
                    val odd = even + length / 2
                    val oddReal = real[odd] * factorReal - imag[odd] * factorImag
                    val oddImag = real[odd] * factorImag + imag[odd] * factorReal
                    real[odd] = real[even] - oddReal
                    imag[odd] = imag[even] - oddImag
                    real[even] += oddReal
                    imag[even] += oddImag
                    val nextReal = factorReal * rootReal - factorImag * rootImag
                    factorImag = factorReal * rootImag + factorImag * rootReal
                    factorReal = nextReal
                }
                block += length
            }
            length = length shl 1
        }
    }
}
