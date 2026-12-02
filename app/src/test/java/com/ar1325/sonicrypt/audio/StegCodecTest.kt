package com.ar1325.sonicrypt.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StegCodecTest {
    @Test fun messageRoundTrip() {
        val carrier = ShortArray(20_000) { ((it * 31) % 20_000 - 10_000).toShort() }
        val encoded = StegCodec.embed(carrier, "mensaje oculto: hola")
        val result = StegCodec.extract(encoded)
        assertEquals("mensaje oculto: hola", result.message)
        assertTrue(result.detail.contains("CRC-32 correcta"))
    }

    @Test fun changedPayloadFailsIntegrityCheck() {
        val carrier = ShortArray(20_000) { it.toShort() }
        val encoded = StegCodec.embed(carrier, "integridad")
        val damaged = encoded.copyOf()
        damaged[120] = (damaged[120].toInt() xor 1).toShort()
        val result = StegCodec.extract(damaged)
        assertNull(result.message) // bit 120 belongs to the payload; CRC detects the change
        assertTrue(result.detail.contains("integridad falló"))
    }

    @Test fun messageCannotExceedCarrierCapacity() {
        val carrier = ShortArray(1024)
        assertTrue(runCatching { StegCodec.embed(carrier, "x".repeat(200)) }.isFailure)
    }

    @Test fun noSignatureIsNotReportedAsMessage() {
        val result = StegCodec.extract(ShortArray(4096))
        assertNull(result.message)
    }
    @Test fun genericProbeFindsPlainTextHiddenInRightStereoChannel() {
        val message = "este es un mensaje oculto de prueba en el canal derecho del audio"
        val bytes = message.toByteArray(Charsets.UTF_8)
        val frames = bytes.size * 8
        val channels = 2
        val samples = ShortArray(frames * channels) { index -> if ((index / channels) % 2 == 0) 12_000 else -12_000 }
        var bitPosition = 0
        for (byte in bytes) {
            for (bit in 0..7) {
                val frame = bitPosition / 1
                val index = frame * channels + 1
                val value = (byte.toInt() ushr bit) and 1
                samples[index] = ((samples[index].toInt() and 0xFFFE) or value).toShort()
                bitPosition++
            }
        }

        val candidates = StegCodec.probeText(samples, channels)
        assertTrue(candidates.any { it.source == "Canal 2" && it.text.contains(message) })
    }

    @Test fun genericProbeDoesNotReportSilenceAsText() {
        val samples = ShortArray(16_000)
        assertTrue(StegCodec.probeText(samples, channels = 1).isEmpty())
    }

    @Test fun genericProbeFindsMsbFirstPayloadWithBitOffset() {
        val message = "señal oculta con bits alineados desde un desplazamiento"
        val bytes = message.toByteArray(Charsets.UTF_8)
        val bitOffset = 3
        val samples = ShortArray(bitOffset + bytes.size * 8) { index -> (index * 17).toShort() }
        var sampleIndex = bitOffset
        for (byte in bytes) {
            for (bit in 7 downTo 0) {
                val value = (byte.toInt() ushr bit) and 1
                samples[sampleIndex] = ((samples[sampleIndex].toInt() and 0xFFFE) or value).toShort()
                sampleIndex++
            }
        }
        val candidates = StegCodec.probeText(samples)
        assertTrue(candidates.any { it.sampleOffset == bitOffset && it.bitOrder == "MSB primero" && it.text.contains(message) })
    }

    @Test fun genericProbeFindsTextAfterStartingSampleOffset() {
        val message = "mensaje escondido que comienza bastante despues del inicio del audio"
        val bytes = message.toByteArray(Charsets.UTF_8)
        val startOffset = 37
        val samples = ShortArray(startOffset + bytes.size * 8) { index -> (index * 29 - 4_000).toShort() }
        var sampleIndex = startOffset
        for (byte in bytes) {
            for (bit in 0..7) {
                val value = (byte.toInt() ushr bit) and 1
                samples[sampleIndex] = ((samples[sampleIndex].toInt() and 0xFFFE) or value).toShort()
                sampleIndex++
            }
        }

        val candidates = StegCodec.probeText(samples, maxStartSampleOffset = 64)
        assertTrue(candidates.any { it.sampleOffset == startOffset && it.text.contains(message) })
    }

    @Test fun genericProbeHonoursStartOffsetSearchLimit() {
        val message = "texto oculto situado fuera del rango configurado"
        val bytes = message.toByteArray(Charsets.UTF_8)
        val startOffset = 37
        val samples = ShortArray(startOffset + bytes.size * 8) { index -> (index * 13).toShort() }
        var sampleIndex = startOffset
        for (byte in bytes) {
            for (bit in 0..7) {
                val value = (byte.toInt() ushr bit) and 1
                samples[sampleIndex] = ((samples[sampleIndex].toInt() and 0xFFFE) or value).toShort()
                sampleIndex++
            }
        }

        val candidates = StegCodec.probeText(samples, maxStartSampleOffset = 16)
        assertTrue(candidates.none { it.sampleOffset == startOffset && it.text == message })
    }

    @Test fun genericProbeFindsTextBeforeUnrelatedRandomAudioBits() {
        val message = "mensaje legible oculto al principio y seguido por muestras aleatorias"
        val bytes = message.toByteArray(Charsets.UTF_8)
        val startOffset = 19
        val random = java.util.Random(7)
        val samples = ShortArray(8_000) { random.nextInt().toShort() }
        var sampleIndex = startOffset
        for (byte in bytes) {
            for (bit in 0..7) {
                val value = (byte.toInt() ushr bit) and 1
                samples[sampleIndex] = ((samples[sampleIndex].toInt() and 0xFFFE) or value).toShort()
                sampleIndex++
            }
        }

        val candidates = StegCodec.probeText(samples, maxStartSampleOffset = 64)
        assertTrue(candidates.any { it.sampleOffset == startOffset && it.text.startsWith(message) })
    }

}
