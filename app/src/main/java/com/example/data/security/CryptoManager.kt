package com.example.data.security

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class EncryptedBackupEnvelope(
    val format: String = "MY_PERSONAL_HISAB_ENC_V1",
    val saltBase64: String,
    val ivBase64: String,
    val ciphertextBase64: String,
    val iterations: Int = 100_000
)

object Base64Compat {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private val DECODE_TABLE = IntArray(256) { -1 }.apply {
        for (i in ALPHABET.indices) {
            this[ALPHABET[i].code] = i
        }
    }

    fun encode(input: ByteArray): String {
        val sb = StringBuilder(((input.size + 2) / 3) * 4)
        var i = 0
        while (i < input.size) {
            val b0 = input[i].toInt() and 0xFF
            val b1 = if (i + 1 < input.size) input[i + 1].toInt() and 0xFF else -1
            val b2 = if (i + 2 < input.size) input[i + 2].toInt() and 0xFF else -1

            sb.append(ALPHABET[b0 shr 2])
            if (b1 != -1) {
                sb.append(ALPHABET[((b0 and 0x03) shl 4) or (b1 shr 4)])
                if (b2 != -1) {
                    sb.append(ALPHABET[((b1 and 0x0F) shl 2) or (b2 shr 6)])
                    sb.append(ALPHABET[b2 and 0x3F])
                } else {
                    sb.append(ALPHABET[(b1 and 0x0F) shl 2])
                    sb.append('=')
                }
            } else {
                sb.append(ALPHABET[(b0 and 0x03) shl 4])
                sb.append("==")
            }
            i += 3
        }
        return sb.toString()
    }

    fun decode(input: String): ByteArray {
        val out = ByteArrayOutputStream((input.length * 3) / 4)
        var buffer = 0
        var bitsCollected = 0
        for (ch in input) {
            if (ch == '=' || ch.isWhitespace()) continue
            val code = ch.code
            if (code >= 256) continue
            val value = DECODE_TABLE[code]
            if (value == -1) continue
            buffer = (buffer shl 6) or value
            bitsCollected += 6
            if (bitsCollected >= 8) {
                bitsCollected -= 8
                out.write((buffer shr bitsCollected) and 0xFF)
            }
        }
        return out.toByteArray()
    }
}

object CryptoManager {

    private const val PBKDF2_ALGO = "PBKDF2WithHmacSHA256"
    private const val PIN_ITERATIONS = 65_536
    private const val BACKUP_ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    private const val GCM_TAG_BITS = 128

    private val secureRandom = SecureRandom()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun generateSaltBase64(bytes: Int = 16): String {
        val salt = ByteArray(bytes)
        secureRandom.nextBytes(salt)
        return Base64Compat.encode(salt)
    }

    fun hashSecret(secret: String, saltBase64: String, iterations: Int = PIN_ITERATIONS): String {
        val salt = Base64Compat.decode(saltBase64)
        val spec = PBEKeySpec(secret.trim().toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance(PBKDF2_ALGO)
        val derived = factory.generateSecret(spec).encoded
        return Base64Compat.encode(derived)
    }

    fun verifySecret(
        candidate: String,
        expectedHashBase64: String,
        saltBase64: String,
        iterations: Int = PIN_ITERATIONS
    ): Boolean {
        if (expectedHashBase64.isBlank() || saltBase64.isBlank()) return false
        val actual = hashSecret(candidate, saltBase64, iterations)
        return MessageDigest.isEqual(
            actual.toByteArray(Charsets.UTF_8),
            expectedHashBase64.toByteArray(Charsets.UTF_8)
        )
    }

    fun encryptBackup(plaintextJson: String, passphrase: String): String {
        require(passphrase.isNotBlank()) { "Encryption passphrase cannot be empty" }
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(12).also { secureRandom.nextBytes(it) }
        val key = deriveAesKey(passphrase, salt, BACKUP_ITERATIONS)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val encrypted = cipher.doFinal(plaintextJson.toByteArray(Charsets.UTF_8))

        val envelope = EncryptedBackupEnvelope(
            saltBase64 = Base64Compat.encode(salt),
            ivBase64 = Base64Compat.encode(iv),
            ciphertextBase64 = Base64Compat.encode(encrypted),
            iterations = BACKUP_ITERATIONS
        )
        return json.encodeToString(EncryptedBackupEnvelope.serializer(), envelope)
    }

    fun decryptBackup(envelopeJson: String, passphrase: String): String {
        require(passphrase.isNotBlank()) { "Decryption passphrase cannot be empty" }
        val envelope = json.decodeFromString(EncryptedBackupEnvelope.serializer(), envelopeJson)
        require(envelope.format == "MY_PERSONAL_HISAB_ENC_V1") { "Unsupported backup file format" }

        val salt = Base64Compat.decode(envelope.saltBase64)
        val iv = Base64Compat.decode(envelope.ivBase64)
        val ciphertext = Base64Compat.decode(envelope.ciphertextBase64)
        val key = deriveAesKey(passphrase, salt, envelope.iterations)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val decrypted = cipher.doFinal(ciphertext)
        return String(decrypted, Charsets.UTF_8)
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance(PBKDF2_ALGO)
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }
}
