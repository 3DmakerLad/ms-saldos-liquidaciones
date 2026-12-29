package com.mssaldos.liquidaciones.data.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hash de contraseñas con PBKDF2-HMAC-SHA256 + salt aleatorio.
 * `java.util.Base64` y PBKDF2WithHmacSHA256 están disponibles desde API 26 (minSdk de la app).
 */
@Singleton
class PasswordHasher @Inject constructor() {

    private val random = SecureRandom()

    fun newSalt(): String {
        val bytes = ByteArray(SALT_BYTES)
        random.nextBytes(bytes)
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun hash(password: String, saltBase64: String): String {
        val salt = Base64.getDecoder().decode(saltBase64)
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(ALGORITHM)
            val encoded = factory.generateSecret(spec).encoded
            Base64.getEncoder().encodeToString(encoded)
        } finally {
            spec.clearPassword()
        }
    }

    fun verify(password: String, saltBase64: String, expectedHashBase64: String): Boolean {
        val actual = hash(password, saltBase64)
        return MessageDigest.isEqual(
            actual.toByteArray(Charsets.UTF_8),
            expectedHashBase64.toByteArray(Charsets.UTF_8)
        )
    }

    companion object {
        private const val ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val ITERATIONS = 120_000
        private const val KEY_LENGTH_BITS = 256
        private const val SALT_BYTES = 16
    }
}
