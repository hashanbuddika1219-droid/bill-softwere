package com.example.security

import java.security.MessageDigest
import java.security.SecureRandom
import android.util.Base64

/**
 * Cryptographic PIN hashing using SHA-256 + per-user random salt and key stretching.
 * Plaintext PINs or passwords are NEVER persisted.
 */
object PinSecurity {
    private const val SALT_BYTES = 16
    private const val ITERATIONS = 10_000
    private val random = SecureRandom()

    data class HashedPin(
        val hash: String,
        val salt: String
    )

    fun isValidPinFormat(pin: String): Boolean {
        val clean = pin.trim()
        return clean.length in 4..8 && clean.all { it.isDigit() }
    }

    fun hashPin(pin: String, existingSaltBase64: String? = null): HashedPin {
        val clean = pin.trim()
        require(isValidPinFormat(clean)) { "PIN must be 4 to 8 digits." }
        val saltBytes = if (!existingSaltBase64.isNullOrBlank()) {
            decodeBase64(existingSaltBase64)
        } else {
            ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        }
        val digestBytes = computeStretchedDigest(clean, saltBytes)
        return HashedPin(
            hash = encodeBase64(digestBytes),
            salt = encodeBase64(saltBytes)
        )
    }

    fun verifyPin(enteredPin: String, expectedHashBase64: String, saltBase64: String): Boolean {
        if (enteredPin.isBlank() || expectedHashBase64.isBlank() || saltBase64.isBlank()) return false
        return try {
            val saltBytes = decodeBase64(saltBase64)
            val expectedBytes = decodeBase64(expectedHashBase64)
            val actualBytes = computeStretchedDigest(enteredPin.trim(), saltBytes)
            MessageDigest.isEqual(actualBytes, expectedBytes)
        } catch (_: Exception) {
            false
        }
    }

    private fun computeStretchedDigest(pin: String, salt: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        md.update(pin.toByteArray(Charsets.UTF_8))
        var hash = md.digest()
        repeat(ITERATIONS - 1) {
            md.reset()
            md.update(hash)
            md.update(salt)
            hash = md.digest()
        }
        return hash
    }

    // JVM-safe Base64 fallback so unit tests run cleanly without Android stubs
    private fun encodeBase64(bytes: ByteArray): String = try {
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    } catch (_: RuntimeException) {
        java.util.Base64.getEncoder().encodeToString(bytes)
    }

    private fun decodeBase64(value: String): ByteArray = try {
        Base64.decode(value, Base64.NO_WRAP)
    } catch (_: RuntimeException) {
        java.util.Base64.getDecoder().decode(value)
    }
}
