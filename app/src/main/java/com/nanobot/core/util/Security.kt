package com.nanobot.core.util

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * On-device credential helpers. Nano Bot never sends passwords anywhere:
 * they are salted + hashed with PBKDF2 and stored in the local Room database.
 */
object Security {

    private const val ITERATIONS = 60_000
    private const val KEY_LENGTH = 256
    private val RANDOM = SecureRandom()

    fun newSalt(): String {
        val bytes = ByteArray(16)
        RANDOM.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun hashPassword(password: String, salt: String): String {
        val spec = PBEKeySpec(
            password.toCharArray(),
            salt.toByteArray(),
            ITERATIONS,
            KEY_LENGTH
        )
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec)
        return Base64.encodeToString(key.encoded, Base64.NO_WRAP)
    }

    fun verifyPassword(password: String, salt: String, expectedHash: String): Boolean {
        return hashPassword(password, salt) == expectedHash
    }

    /** 8-digit verification code, e.g. "48150267". */
    fun generateEightDigitCode(): String {
        return (10_000_000 + RANDOM.nextInt(90_000_000)).toString()
    }

    fun randomId(prefix: String = "id"): String {
        val bytes = ByteArray(8)
        RANDOM.nextBytes(bytes)
        return "${prefix}_${Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.URL_SAFE)}"
    }
}