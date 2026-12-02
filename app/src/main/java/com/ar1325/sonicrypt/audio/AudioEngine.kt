package com.ar1325.sonicrypt.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Decodes the selected audio locally to interleaved signed 16-bit PCM. */
data class AudioStatistics(
    val lsbOneRatio: Double,
    val clippingRatio: Double,
    val dcOffset: Int,
    /** Precomputed peak envelope, normalized to 0..1, so Compose never scans the full PCM buffer. */
    val waveformEnvelope: FloatArray
)

data class PcmAudio(
    val samples: ShortArray,
    val sampleRate: Int,
    val channels: Int,
    val sourceMime: String,
    val statistics: AudioStatistics
) {
    val frames: Int get() = samples.size / channels.coerceAtLeast(1)
    val durationSeconds: Double get() = frames.toDouble() / sampleRate.coerceAtLeast(1)
}

object AudioDecoder {
    private const val MAX_OUTPUT_SAMPLES = 12_000_000

    fun decode(context: Context, uri: Uri): PcmAudio {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        val collector = ShortCollector(MAX_OUTPUT_SAMPLES + 1)
        var sampleRate = 0
        var channels = 0
        var mime = "audio/unknown"
        var decodingComplete = false

        try {
            val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
                ?: error("Android no pudo abrir el archivo seleccionado.")
            descriptor.use { pfd ->
                extractor.setDataSource(pfd.fileDescriptor)
                var audioTrack = -1
                var inputFormat: MediaFormat? = null
                for (index in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(index)
                    val trackMime = format.getString(MediaFormat.KEY_MIME) ?: continue
                    if (trackMime.startsWith("audio/")) {
                        audioTrack = index
                        inputFormat = format
                        mime = trackMime
                        break
                    }
                }
                require(audioTrack >= 0 && inputFormat != null) { "No se encontró una pista de audio compatible." }
                val selectedFormat = requireNotNull(inputFormat)
                extractor.selectTrack(audioTrack)
                sampleRate = selectedFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                channels = selectedFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

                codec = MediaCodec.createDecoderByType(mime)
                codec!!.configure(selectedFormat, null, null, 0)
                codec!!.start()
                val info = MediaCodec.BufferInfo()
                var inputDone = false
                var outputDone = false
                var outputEncoding = AudioFormat.ENCODING_PCM_16BIT

                while (!outputDone && collector.size <= MAX_OUTPUT_SAMPLES) {
                    if (!inputDone) {
                        val inputIndex = codec!!.dequeueInputBuffer(10_000)
                        if (inputIndex >= 0) {
                            val inputBuffer = codec!!.getInputBuffer(inputIndex)
                                ?: error("El decodificador no proporcionó un búfer de entrada.")
                            inputBuffer.clear()
                            val size = extractor.readSampleData(inputBuffer, 0)
                            if (size < 0) {
                                codec!!.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec!!.queueInputBuffer(inputIndex, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }

                    when (val outputIndex = codec!!.dequeueOutputBuffer(info, 10_000)) {
                        MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outputFormat = codec!!.outputFormat
                            sampleRate = outputFormat.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, sampleRate)
                            channels = outputFormat.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, channels)
                            outputEncoding = outputFormat.getIntegerOrDefault(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                        }
                        MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                        else -> if (outputIndex >= 0) {
                            val output = codec!!.getOutputBuffer(outputIndex)
                            if (output != null && info.size > 0) {
                                val slice = output.duplicate().order(ByteOrder.LITTLE_ENDIAN)
                                slice.position(info.offset)
                                slice.limit(info.offset + info.size)
                                appendPcm(slice.slice().order(ByteOrder.LITTLE_ENDIAN), outputEncoding, collector)
                            }
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                            codec!!.releaseOutputBuffer(outputIndex, false)
                        }
                    }
                }
                decodingComplete = outputDone
            }
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }

        require(decodingComplete && collector.size <= MAX_OUTPUT_SAMPLES) {
            "El audio supera el límite de ${MAX_OUTPUT_SAMPLES} muestras PCM de esta versión. No se exportó una pista truncada; usa un archivo más corto."
        }
        require(collector.size > 0) { "No se pudo decodificar audio PCM del archivo." }
        require(sampleRate > 0 && channels > 0) { "El archivo no informa una frecuencia o cantidad de canales válidos." }
        val decodedSamples = collector.toArray()
        val statistics = calculateStatistics(decodedSamples, channels)
        return PcmAudio(decodedSamples, sampleRate, channels, mime, statistics)
    }

    /** Called on the decoder worker thread; expensive metrics are not calculated during UI drawing. */
    private fun calculateStatistics(samples: ShortArray, channels: Int): AudioStatistics {
        if (samples.isEmpty()) return AudioStatistics(0.0, 0.0, 0, FloatArray(0))
        val safeChannels = channels.coerceAtLeast(1)
        val frames = samples.size / safeChannels
        val bucketCount = min(1_200, frames).coerceAtLeast(1)
        val envelope = FloatArray(bucketCount)
        var lsbOnes = 0L
        var clipped = 0L
        var sum = 0L

        for (index in samples.indices) {
            val value = samples[index].toInt()
            if ((value and 1) != 0) lsbOnes++
            if (kotlin.math.abs(value) >= 32_760) clipped++
            sum += value
        }

        for (frame in 0 until frames) {
            var peak = 0
            val base = frame * safeChannels
            for (channel in 0 until safeChannels) {
                peak = max(peak, kotlin.math.abs(samples[base + channel].toInt()))
            }
            val bucket = (frame.toLong() * bucketCount / frames).toInt().coerceIn(0, bucketCount - 1)
            envelope[bucket] = max(envelope[bucket], peak / 32_768f)
        }

        return AudioStatistics(
            lsbOneRatio = lsbOnes.toDouble() / samples.size,
            clippingRatio = clipped.toDouble() / samples.size,
            dcOffset = (sum.toDouble() / samples.size).toInt(),
            waveformEnvelope = envelope
        )
    }

    private fun appendPcm(buffer: ByteBuffer, encoding: Int, collector: ShortCollector) {
        when (encoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> while (buffer.remaining() >= 4 && !collector.isFull) {
                val value = buffer.float.coerceIn(-1f, 1f)
                collector.add((value * 32767f).toInt().toShort())
            }
            AudioFormat.ENCODING_PCM_8BIT -> while (buffer.remaining() >= 1 && !collector.isFull) {
                collector.add((((buffer.get().toInt() and 0xff) - 128) shl 8).toShort())
            }
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> while (buffer.remaining() >= 3 && !collector.isFull) {
                val b0 = buffer.get().toInt() and 0xff
                val b1 = buffer.get().toInt() and 0xff
                val b2 = buffer.get().toInt()
                val value = (b0 or (b1 shl 8) or (b2 shl 16)) shl 8 shr 16
                collector.add(value.toShort())
            }
            AudioFormat.ENCODING_PCM_32BIT -> while (buffer.remaining() >= 4 && !collector.isFull) {
                collector.add((buffer.int shr 16).toShort())
            }
            else -> while (buffer.remaining() >= 2 && !collector.isFull) {
                collector.add(buffer.short)
            }
        }
    }

    private fun MediaFormat.getIntegerOrDefault(key: String, fallback: Int): Int =
        if (containsKey(key)) getInteger(key) else fallback

    private class ShortCollector(private val maximum: Int) {
        private var values = ShortArray(min(65_536, maximum))
        var size: Int = 0
            private set
        val isFull: Boolean get() = size >= maximum

        fun add(value: Short) {
            if (isFull) return
            if (size == values.size) values = values.copyOf(min(maximum, values.size * 2))
            values[size++] = value
        }

        fun toArray(): ShortArray = values.copyOf(size)
    }
}

data class SpectrogramData(val width: Int, val height: Int, val values: FloatArray)

object SpectrogramEngine {
    fun compute(audio: PcmAudio, channelIndex: Int = 0, height: Int = 256, maxColumns: Int = 420): SpectrogramData {
        val monoFrames = audio.frames
        val fftSize = 2048
        require(monoFrames >= fftSize) { "El audio es demasiado corto para generar un espectrograma de 2048 puntos." }
        val channels = audio.channels
        require(channelIndex in 0 until channels) { "El canal seleccionado no existe en este audio." }
        val sampleLimit = min(monoFrames, audio.sampleRate * 75)
        val hop = max(256, ((sampleLimit - fftSize).toDouble() / maxColumns).roundToInt())
        val columns = min(maxColumns, 1 + (sampleLimit - fftSize) / hop).coerceAtLeast(1)
        val output = FloatArray(columns * height)
        val real = DoubleArray(fftSize)
        val imag = DoubleArray(fftSize)
        val nyquist = audio.sampleRate / 2.0
        val minFrequency = 25.0
        val logRange = ln(max(nyquist, minFrequency + 1.0) / minFrequency)

        for (column in 0 until columns) {
            val startFrame = column * hop
            for (i in 0 until fftSize) {
                val sample = audio.samples[(startFrame + i) * channels + channelIndex].toDouble() / 32768.0
                val hann = 0.5 - 0.5 * cos(2.0 * PI * i / (fftSize - 1))
                real[i] = sample * hann
                imag[i] = 0.0
            }
            fft(real, imag)
            for (row in 0 until height) {
                val normalizedY = 1.0 - row.toDouble() / (height - 1).coerceAtLeast(1)
                val frequency = minFrequency * exp(logRange * normalizedY)
                val bin = ((frequency / audio.sampleRate) * fftSize).roundToInt().coerceIn(1, fftSize / 2 - 1)
                val magnitude = sqrt(real[bin] * real[bin] + imag[bin] * imag[bin]) / fftSize
                val db = 20.0 * log10(max(magnitude, 1e-8))
                output[row * columns + column] = ((db + 82.0) / 72.0).toFloat().coerceIn(0f, 1f)
            }
        }
        return SpectrogramData(columns, height, output)
    }

    private fun fft(real: DoubleArray, imag: DoubleArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }
        var length = 2
        while (length <= n) {
            val angle = -2.0 * PI / length
            val wLenR = kotlin.math.cos(angle)
            val wLenI = kotlin.math.sin(angle)
            var start = 0
            while (start < n) {
                var wr = 1.0
                var wi = 0.0
                for (k in 0 until length / 2) {
                    val even = start + k
                    val odd = even + length / 2
                    val vr = real[odd] * wr - imag[odd] * wi
                    val vi = real[odd] * wi + imag[odd] * wr
                    real[odd] = real[even] - vr
                    imag[odd] = imag[even] - vi
                    real[even] += vr
                    imag[even] += vi
                    val nextWr = wr * wLenR - wi * wLenI
                    wi = wr * wLenI + wi * wLenR
                    wr = nextWr
                }
                start += length
            }
            length = length shl 1
        }
    }
}

object WavWriter {
    fun toWav(samples: ShortArray, sampleRate: Int, channels: Int): ByteArray {
        require(channels in 1..8) { "El WAV de salida admite de 1 a 8 canales en esta versión." }
        require(sampleRate > 0) { "Frecuencia de muestreo inválida." }
        val dataSize = samples.size * 2
        val byteRate = sampleRate * channels * 2
        val out = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        out.put("RIFF".toByteArray(Charsets.US_ASCII))
        out.putInt(36 + dataSize)
        out.put("WAVE".toByteArray(Charsets.US_ASCII))
        out.put("fmt ".toByteArray(Charsets.US_ASCII))
        out.putInt(16)
        out.putShort(1)
        out.putShort(channels.toShort())
        out.putInt(sampleRate)
        out.putInt(byteRate)
        out.putShort((channels * 2).toShort())
        out.putShort(16)
        out.put("data".toByteArray(Charsets.US_ASCII))
        out.putInt(dataSize)
        samples.forEach(out::putShort)
        return out.array()
    }
}
