package com.ar1325.sonicrypt.crypto

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.net.URLDecoder
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Educational classical ciphers plus authenticated password-based encryption. */
object CryptoEngine {
    private const val AES_PREFIX = "SCL-AES2:"
    private const val LEGACY_AES_PREFIX = "SCL-AES1:"
    private const val XOR_PREFIX = "SCL-XOR1:"
    private const val PBKDF2_ITERATIONS = 600_000
    private const val LEGACY_PBKDF2_ITERATIONS = 210_000
    private const val MIN_ACCEPTED_PBKDF2_ITERATIONS = 100_000
    private const val MAX_ACCEPTED_PBKDF2_ITERATIONS = 1_000_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12

    fun caesar(input: String, shift: Int, decrypt: Boolean = false): String {
        val normalized = Math.floorMod(if (decrypt) -shift else shift, 26)
        return shiftLetters(input, normalized)
    }

    /** ROT47 rotates the 94 visible ASCII characters and is its own inverse. */
    fun rot47(input: String): String = input.map { ch ->
        if (ch.code in 33..126) ((ch.code - 33 + 47) % 94 + 33).toChar() else ch
    }.joinToString("")

    /** Rail Fence transposition; all UTF-16 characters, including spaces, are preserved. */
    fun railFence(input: String, rails: Int, decrypt: Boolean = false): String {
        require(rails in 2..12) { "El número de rieles debe estar entre 2 y 12." }
        if (input.length < 2 || rails >= input.length) return input
        val pattern = IntArray(input.length)
        var rail = 0
        var direction = 1
        for (index in input.indices) {
            pattern[index] = rail
            if (rail == 0) direction = 1 else if (rail == rails - 1) direction = -1
            rail += direction
        }
        if (!decrypt) {
            val rows = Array(rails) { StringBuilder() }
            input.forEachIndexed { index, ch -> rows[pattern[index]].append(ch) }
            return rows.joinToString("")
        }
        val counts = IntArray(rails)
        pattern.forEach { counts[it]++ }
        val rows = Array(rails) { StringBuilder(counts[it]) }
        var cursor = 0
        for (row in 0 until rails) {
            repeat(counts[row]) { rows[row].append(input[cursor++]) }
        }
        val positions = IntArray(rails)
        return buildString(input.length) {
            pattern.forEach { row -> append(rows[row][positions[row]++]) }
        }
    }

    fun atbash(input: String): String = input.map { ch ->
        when (ch) {
            in 'A'..'Z' -> ('Z'.code - (ch.code - 'A'.code)).toChar()
            in 'a'..'z' -> ('z'.code - (ch.code - 'a'.code)).toChar()
            else -> ch
        }
    }.joinToString("")

    fun affine(input: String, a: Int, b: Int, decrypt: Boolean = false): String {
        require(gcd(a, 26) == 1) { "El parámetro a debe ser coprimo con 26 (por ejemplo 5, 7, 11 o 17)." }
        val normalizedA = Math.floorMod(a, 26)
        val normalizedB = Math.floorMod(b, 26)
        val inverse = modularInverse(normalizedA, 26)
        return buildString(input.length) {
            input.forEach { ch ->
                if (ch in 'A'..'Z' || ch in 'a'..'z') {
                    val base = if (ch.isUpperCase()) 'A'.code else 'a'.code
                    val x = ch.code - base
                    val transformed = if (decrypt) {
                        Math.floorMod(inverse * (x - normalizedB), 26)
                    } else {
                        Math.floorMod(normalizedA * x + normalizedB, 26)
                    }
                    append((base + transformed).toChar())
                } else append(ch)
            }
        }
    }

    fun xorEncrypt(input: String, key: String): String {
        val keyBytes = key.toByteArray(Charsets.UTF_8)
        require(keyBytes.isNotEmpty()) { "La clave XOR no puede estar vacía." }
        val plain = input.toByteArray(Charsets.UTF_8)
        val cipher = ByteArray(plain.size) { index -> (plain[index].toInt() xor keyBytes[index % keyBytes.size].toInt()).toByte() }
        return XOR_PREFIX + java.util.Base64.getEncoder().encodeToString(cipher)
    }

    fun xorDecrypt(encoded: String, key: String): String {
        require(encoded.startsWith(XOR_PREFIX)) { "El texto no tiene el formato SoniCrypt XOR." }
        val keyBytes = key.toByteArray(Charsets.UTF_8)
        require(keyBytes.isNotEmpty()) { "La clave XOR no puede estar vacía." }
        val cipher = java.util.Base64.getDecoder().decode(encoded.removePrefix(XOR_PREFIX).trim())
        val plain = ByteArray(cipher.size) { index -> (cipher[index].toInt() xor keyBytes[index % keyBytes.size].toInt()).toByte() }
        return String(plain, Charsets.UTF_8)
    }

    fun isSoniCryptXor(input: String): Boolean = input.trim().startsWith(XOR_PREFIX)

    fun vigenere(input: String, key: String, decrypt: Boolean = false): String {
        val shifts = key.filter { it.isLetter() && it.code < 128 }
            .map { it.uppercaseChar().code - 'A'.code }
        require(shifts.isNotEmpty()) { "La clave debe contener al menos una letra A-Z." }
        var index = 0
        return buildString(input.length) {
            input.forEach { ch ->
                if (ch in 'A'..'Z' || ch in 'a'..'z') {
                    val shift = shifts[index % shifts.size] * if (decrypt) -1 else 1
                    append(shiftChar(ch, shift))
                    index++
                } else append(ch)
            }
        }
    }

    fun base64Encode(input: String): String =
        java.util.Base64.getEncoder().encodeToString(input.toByteArray(Charsets.UTF_8))

    fun base64Decode(input: String): String =
        String(java.util.Base64.getMimeDecoder().decode(input.filterNot(Char::isWhitespace)), Charsets.UTF_8)

    fun aesEncrypt(plaintext: String, password: String): String {
        require(password.length >= 8) { "Usa una contraseña de al menos 8 caracteres." }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val key = deriveKey(password, salt, PBKDF2_ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val payload = ByteBuffer.allocate(4 + salt.size + iv.size + encrypted.size)
            .order(ByteOrder.BIG_ENDIAN)
            .putInt(PBKDF2_ITERATIONS)
            .put(salt)
            .put(iv)
            .put(encrypted)
            .array()
        return AES_PREFIX + java.util.Base64.getEncoder().encodeToString(payload)
    }

    fun aesDecrypt(encoded: String, password: String): String {
        val value = encoded.trim()
        val isCurrentFormat = value.startsWith(AES_PREFIX)
        val isLegacyFormat = value.startsWith(LEGACY_AES_PREFIX)
        require(isCurrentFormat || isLegacyFormat) { "El texto no tiene el formato SoniCrypt AES-GCM." }
        val prefix = if (isCurrentFormat) AES_PREFIX else LEGACY_AES_PREFIX
        val payload = java.util.Base64.getDecoder().decode(value.removePrefix(prefix).trim())
        val minimumBytes = (if (isCurrentFormat) 4 else 0) + SALT_BYTES + IV_BYTES + 16
        require(payload.size >= minimumBytes) { "El bloque cifrado está incompleto." }
        val buffer = ByteBuffer.wrap(payload).order(ByteOrder.BIG_ENDIAN)
        val iterations = if (isCurrentFormat) buffer.int else LEGACY_PBKDF2_ITERATIONS
        require(iterations in MIN_ACCEPTED_PBKDF2_ITERATIONS..MAX_ACCEPTED_PBKDF2_ITERATIONS) {
            "El bloque indica un costo PBKDF2 fuera del rango aceptado."
        }
        val salt = ByteArray(SALT_BYTES).also(buffer::get)
        val iv = ByteArray(IV_BYTES).also(buffer::get)
        val ciphertext = ByteArray(buffer.remaining()).also(buffer::get)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt, iterations), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    fun isSoniCryptAes(input: String): Boolean =
        input.trim().let { it.startsWith(AES_PREFIX) || it.startsWith(LEGACY_AES_PREFIX) }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        return try {
            val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            SecretKeySpec(raw, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun gcd(a: Int, b: Int): Int {
        var x = kotlin.math.abs(a)
        var y = kotlin.math.abs(b)
        while (y != 0) { val remainder = x % y; x = y; y = remainder }
        return x
    }

    private fun modularInverse(value: Int, modulus: Int): Int {
        for (candidate in 1 until modulus) if ((value * candidate) % modulus == 1) return candidate
        error("No existe inverso modular para esta clave.")
    }

    private fun shiftLetters(input: String, shift: Int): String = buildString(input.length) {
        input.forEach { ch ->
            if (ch in 'A'..'Z' || ch in 'a'..'z') append(shiftChar(ch, shift)) else append(ch)
        }
    }

    private fun shiftChar(ch: Char, shift: Int): Char {
        val base = if (ch.isUpperCase()) 'A' else 'a'
        return (base.code + Math.floorMod(ch.code - base.code + shift, 26)).toChar()
    }
}

data class CipherCandidate(
    val method: String,
    val plaintext: String,
    val score: Int,
    val explanation: String
)

object Cryptanalysis {
    private val commonWords = listOf(
        " que ", " de ", " la ", " el ", " y ", " en ", " los ", " las ", " un ", " una ",
        " por ", " para ", " con ", " no ", " es ", " del ", " se ", " mi ", " te ", " mensaje ",
        " a ", " al ", " como ", " pero ", " más ", " este ", " esta ", " sus ", " su ", " qué ",
        " hola ", " desde ", " panamá ", " panama ", " audio ", " frecuencia ", " señal ",
        " the ", " and ", " you ", " that ", " this ", " of ", " to ", " is ", " in ", " a ",
        " it ", " for ", " with ", " from ", " have ", " are ", " was ", " be ", " on ", " as ", " by ", " not ",
        " hello ", " world ", " secret ", " hidden ", " written ", " backwards ", " message "
    )
    private val commonWordSet = commonWords.map { it.trim() }.toSet()
    private val wordSplitter = Regex("[^\\p{L}]+")
    private val languageProfiles = listOf(
        "español" to doubleArrayOf(
            12.53, 1.42, 4.68, 5.86, 13.68, 0.69, 1.01, 0.70, 6.25, 0.44, 0.02, 4.97, 3.15,
            6.71, 8.68, 2.51, 0.88, 6.87, 7.98, 4.63, 3.93, 0.90, 0.01, 0.22, 0.90, 0.52
        ),
        "inglés" to doubleArrayOf(
            8.167, 1.492, 2.782, 4.253, 12.702, 2.228, 2.015, 6.094, 6.966, 0.153, 0.772, 4.025, 2.406,
            6.749, 7.507, 1.929, 0.095, 5.987, 6.327, 9.056, 2.758, 0.978, 2.360, 0.150, 1.974, 0.074
        )
    )

    fun analyze(raw: String): List<CipherCandidate> {
        val input = raw.trim()
        if (input.isEmpty()) return emptyList()
        require(input.length <= 20_000) { "El texto supera el límite de 20 000 caracteres para el análisis local." }
        val candidates = mutableListOf<CipherCandidate>()

        if (CryptoEngine.isSoniCryptAes(input)) {
            return listOf(CipherCandidate(
                "AES-256-GCM detectado", "", 100,
                "Este formato requiere la contraseña correcta. No es viable romper AES por fuerza bruta desde el teléfono."
            ))
        }
        if (CryptoEngine.isSoniCryptXor(input)) {
            return listOf(CipherCandidate(
                "XOR repetitivo detectado", "", 100,
                "Se reconoce el sobre SoniCrypt XOR, pero hace falta la clave usada para recuperar el texto."
            ))
        }

        runCatching { CryptoEngine.base64Decode(input) }.getOrNull()?.let { decoded ->
            if (isReadable(decoded) && decoded != input) {
                candidates += candidate("Posible Base64", decoded, "Se decodificó Base64; esto es codificación, no cifrado.")
            }
        }

        if ('%' in input) {
            runCatching { URLDecoder.decode(input.replace("+", "%2B"), Charsets.UTF_8.name()) }
                .getOrNull()?.let { decoded ->
                    if (decoded != input && isReadable(decoded)) {
                        candidates += candidate("Posible URL encoding", decoded, "Se decodificaron secuencias porcentuales UTF-8; no es cifrado.")
                    }
                }
        }

        val rot47 = CryptoEngine.rot47(input)
        if (rot47 != input) candidates += candidate("ROT47", rot47, "Se probó el desplazamiento ROT47 sobre caracteres ASCII visibles.")

        val reversed = input.reversed()
        if (reversed != input && isReadable(reversed)) {
            candidates += candidate("Texto invertido", reversed, "Se invirtió el orden de los caracteres; es una transformación simple, no un cifrado fuerte.")
        }

        if (input.length in 8..20_000) {
            for (rails in 2..minOf(8, input.length - 1)) {
                val decoded = CryptoEngine.railFence(input, rails, decrypt = true)
                if (decoded != input) candidates += candidate("Rail Fence · $rails rieles", decoded, "Se probó una transposición Rail Fence con $rails rieles.")
            }
        }

        val compact = input.filterNot(Char::isWhitespace)
        if (compact.length >= 2 && compact.length % 2 == 0 && compact.matches(Regex("[0-9a-fA-F]+"))) {
            runCatching {
                val bytes = compact.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
                String(bytes, Charsets.UTF_8)
            }.getOrNull()?.let { decoded ->
                if (isReadable(decoded) && decoded != input) {
                    candidates += candidate("Posible hexadecimal", decoded, "Se interpretaron pares hexadecimales como bytes UTF-8.")
                }
            }
        }

        if (compact.length >= 8 && compact.matches(Regex("[01]+")) && compact.length % 8 == 0) {
            val bytes = compact.chunked(8).map { it.toInt(2).toByte() }.toByteArray()
            val decoded = String(bytes, Charsets.UTF_8)
            if (isReadable(decoded)) candidates += candidate("Posible binario", decoded, "Se agruparon los bits en bytes de 8 bits.")
        }

        for (shift in 1..25) {
            val decoded = CryptoEngine.caesar(input, shift, decrypt = true)
            if (decoded != input) candidates += candidate("César / ROT-$shift", decoded, "Se probó un desplazamiento de $shift posiciones.")
        }
        val atbash = CryptoEngine.atbash(input)
        if (atbash != input) candidates += candidate("Atbash", atbash, "Se aplicó el alfabeto invertido; Atbash es reversible sin clave.")

        val validAffineMultipliers = intArrayOf(1, 3, 5, 7, 9, 11, 15, 17, 19, 21, 23, 25)
        for (a in validAffineMultipliers) {
            for (b in 0..25) {
                val decoded = CryptoEngine.affine(input, a, b, decrypt = true)
                if (decoded != input) {
                    candidates += candidate("Afín · a=$a, b=$b", decoded, "Se probó una de las 312 combinaciones válidas del cifrado afín.")
                }
            }
        }

        val letterCount = input.count { it in 'A'..'Z' || it in 'a'..'z' }
        if (letterCount >= 60) {
            for (keyLength in 2..8) {
                for ((language, profile) in languageProfiles) {
                    val estimatedKey = estimateVigenereKey(input, keyLength, profile)
                    if (estimatedKey != null) {
                        val decoded = CryptoEngine.vigenere(input, estimatedKey, decrypt = true)
                        candidates += candidate(
                            "Vigenère · clave estimada ($estimatedKey, $language)",
                            decoded,
                            "Estimación estadística por columnas y frecuencias aproximadas del $language. En textos cortos, mixtos o con clave larga puede producir falsos positivos."
                        )
                    }
                }
            }
        }

        return candidates
            .distinctBy { it.plaintext }
            .sortedByDescending { it.score }
            .take(12)
    }

    private fun estimateVigenereKey(input: String, keyLength: Int, frequencyProfile: DoubleArray): String? {
        val letters = input.filter { it in 'A'..'Z' || it in 'a'..'z' }.map(Char::uppercaseChar)
        if (letters.size < keyLength * 8) return null
        val expectedTotal = frequencyProfile.sum()
        return buildString(keyLength) {
            for (columnIndex in 0 until keyLength) {
                val column = letters.filterIndexed { index, _ -> index % keyLength == columnIndex }
                var bestShift = 0
                var bestChiSquare = Double.POSITIVE_INFINITY
                for (shift in 0..25) {
                    val counts = IntArray(26)
                    column.forEach { char -> counts[Math.floorMod(char.code - 'A'.code - shift, 26)]++ }
                    var chiSquare = 0.0
                    for (letterIndex in 0 until 26) {
                        val expected = column.size * frequencyProfile[letterIndex] / expectedTotal
                        if (expected > 0.0) {
                            val difference = counts[letterIndex] - expected
                            chiSquare += difference * difference / expected
                        }
                    }
                    if (chiSquare < bestChiSquare) {
                        bestChiSquare = chiSquare
                        bestShift = shift
                    }
                }
                append(('A'.code + bestShift).toChar())
            }
        }
    }

    fun frequencyTable(input: String): List<Pair<Char, Int>> {
        val letters = input.filter { it in 'A'..'Z' || it in 'a'..'z' }.map(Char::uppercaseChar)
        if (letters.isEmpty()) return emptyList()
        return letters.groupingBy { it }.eachCount().entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }
    }

    private fun candidate(method: String, plaintext: String, explanation: String): CipherCandidate =
        CipherCandidate(method, plaintext, score(plaintext), explanation)

    private fun score(text: String): Int {
        if (text.isEmpty()) return 0
        val lower = text.lowercase()
        val printable = text.count { it == '\n' || it == '\r' || it == '\t' || it.isLetterOrDigit() || it.isWhitespace() || it in ".,;:!?¿¡'\"-()áéíóúüñÁÉÍÓÚÜÑ" }.toDouble() / text.length
        val tokens = wordSplitter.split(lower).filter(String::isNotBlank)
        val commonWordRatio = if (tokens.isEmpty()) 0.0 else tokens.count { it in commonWordSet }.toDouble() / tokens.size
        val letters = text.filter(Char::isLetter)
        val letterRatio = letters.length.toDouble() / text.length
        val vowelRatio = if (letters.isEmpty()) 0.0 else letters.count { it.lowercaseChar() in "aeiouáéíóúü" }.toDouble() / letters.length
        val vowelFit = (1.0 - kotlin.math.abs(vowelRatio - 0.43) / 0.28).coerceIn(0.0, 1.0)
        val naturalWordScore = (commonWordRatio / 0.34).coerceIn(0.0, 1.0)
        val raw = printable * 20.0 + letterRatio.coerceAtMost(0.9) / 0.9 * 10.0 + vowelFit * 20.0 + naturalWordScore * 50.0
        return raw.toInt().coerceIn(0, 100)
    }

    private fun isReadable(text: String): Boolean {
        if (text.isBlank()) return false
        val allowed = text.count { it == '\n' || it == '\r' || it == '\t' || it.isLetterOrDigit() || it.isWhitespace() || it in ".,;:!?¿¡'\"-()áéíóúüñÁÉÍÓÚÜÑ" }
        return allowed.toDouble() / text.length >= 0.82
    }
}
