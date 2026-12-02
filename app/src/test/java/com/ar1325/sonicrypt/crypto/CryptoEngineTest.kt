package com.ar1325.sonicrypt.crypto

import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CryptoEngineTest {
    @Test fun caesarRoundTrip() {
        val original = "Hola, Checo!"
        assertEquals(original, CryptoEngine.caesar(CryptoEngine.caesar(original, 3), 3, decrypt = true))
    }

    @Test fun atbashIsItsOwnInverse() {
        val original = "SoniCrypt 2026"
        assertEquals(original, CryptoEngine.atbash(CryptoEngine.atbash(original)))
    }

    @Test fun vigenereRoundTrip() {
        val original = "Attack at dawn"
        assertEquals(original, CryptoEngine.vigenere(CryptoEngine.vigenere(original, "LEMON"), "LEMON", decrypt = true))
    }

    @Test fun aesGcmRoundTripAndAuthentication() {
        val encrypted = CryptoEngine.aesEncrypt("mensaje secreto", "contraseña-larga")
        assertEquals("mensaje secreto", CryptoEngine.aesDecrypt(encrypted, "contraseña-larga"))
        assertTrue(encrypted.startsWith("SCL-AES2:"))
    }

    @Test fun aesGcmRejectsWrongPassword() {
        val encrypted = CryptoEngine.aesEncrypt("mensaje secreto", "contraseña-larga")
        assertTrue(runCatching { CryptoEngine.aesDecrypt(encrypted, "otra contraseña") }.isFailure)
    }

    @Test fun aesGcmReadsLegacyFormat() {
        val password = "clave heredada"
        val salt = ByteArray(16) { (it + 1).toByte() }
        val iv = ByteArray(12) { (it + 11).toByte() }
        val spec = PBEKeySpec(password.toCharArray(), salt, 210_000, 256)
        val keyBytes = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal("mensaje legado".toByteArray(Charsets.UTF_8))
        val legacyPayload = salt + iv + ciphertext
        val legacyEnvelope = "SCL-AES1:" + Base64.getEncoder().encodeToString(legacyPayload)

        assertEquals("mensaje legado", CryptoEngine.aesDecrypt(legacyEnvelope, password))
    }

    @Test fun base64RoundTripSupportsUnicode() {
        val original = "Panamá: ñandú y audio 🔬"
        assertEquals(original, CryptoEngine.base64Decode(CryptoEngine.base64Encode(original)))
    }

    @Test fun affineRoundTrip() {
        val original = "Mensaje afín 123"
        assertEquals(original, CryptoEngine.affine(CryptoEngine.affine(original, 5, 8), 5, 8, decrypt = true))
    }

    @Test fun xorRoundTrip() {
        val original = "texto XOR: ñandú 🔐"
        val encrypted = CryptoEngine.xorEncrypt(original, "llave")
        assertEquals(original, CryptoEngine.xorDecrypt(encrypted, "llave"))
    }

    @Test fun analyzerFindsCaesarCandidate() {
        val results = Cryptanalysis.analyze("Krod pxqgr")
        assertTrue(results.any { it.plaintext.equals("Hola mundo", ignoreCase = true) })
    }

    @Test fun analyzerFindsAffineCipher() {
        val plain = "the quick brown fox jumps over the lazy dog and this message has common words"
        val encrypted = CryptoEngine.affine(plain, 5, 8)
        assertTrue(Cryptanalysis.analyze(encrypted).any { it.plaintext == plain })
    }

    @Test fun analyzerEstimatesLongVigenereKey() {
        val plain = ("the quick brown fox jumps over the lazy dog and this is a message for testing the vigenere cipher. ").repeat(8).trim()
        val encrypted = CryptoEngine.vigenere(plain, "LEMON")
        assertTrue(Cryptanalysis.analyze(encrypted).any { it.plaintext == plain })
    }

    @Test fun analyzerEstimatesSpanishVigenereKey() {
        val plain = ("la informacion es poder y este mensaje sirve para probar el cifrado vigenere y analizar la frecuencia de las letras. ").repeat(10).trim()
        val encrypted = CryptoEngine.vigenere(plain, "LUNA")
        assertTrue(Cryptanalysis.analyze(encrypted).any { it.plaintext == plain })
    }

    @Test fun analyzerRecognizesAesWithoutClaimingToBreakIt() {
        val encrypted = CryptoEngine.aesEncrypt("secreto", "contraseña-larga")
        val result = Cryptanalysis.analyze(encrypted)
        assertTrue(result.single().method.contains("AES-256-GCM"))
        assertEquals("", result.single().plaintext)
    }
    @Test fun rot47IsItsOwnInverse() {
        val original = "Hola, SoniCrypt! 123"
        assertEquals(original, CryptoEngine.rot47(CryptoEngine.rot47(original)))
    }

    @Test fun railFenceRoundTripPreservesSpacesAndUnicode() {
        val original = "señal oculta al amanecer 🔬"
        val encrypted = CryptoEngine.railFence(original, 4)
        assertEquals(original, CryptoEngine.railFence(encrypted, 4, decrypt = true))
    }

    @Test fun analyzerFindsRailFenceTransposition() {
        val original = "the quick brown fox jumps over the lazy dog and this message is a test"
        val encrypted = CryptoEngine.railFence(original, 3)
        assertTrue(Cryptanalysis.analyze(encrypted).any { it.plaintext == original })
    }

    @Test fun analyzerFindsUrlEncodedText() {
        val encoded = "Hola%20desde%20Panam%C3%A1"
        assertTrue(Cryptanalysis.analyze(encoded).any { it.plaintext == "Hola desde Panamá" })
    }

    @Test fun analyzerTriesRot47AndReversedText() {
        val rot47Plain = "the secret message is hidden"
        val rot47Cipher = CryptoEngine.rot47(rot47Plain)
        assertTrue(Cryptanalysis.analyze(rot47Cipher).any { it.plaintext == rot47Plain })

        val reversedPlain = "this message is written backwards"
        assertTrue(Cryptanalysis.analyze(reversedPlain.reversed()).any { it.plaintext == reversedPlain })
    }

}
