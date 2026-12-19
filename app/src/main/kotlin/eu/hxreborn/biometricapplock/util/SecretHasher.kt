package eu.hxreborn.biometricapplock.util

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object SecretHasher {
    private const val ITERATIONS = 100_000
    private const val KEY_LENGTH = 256
    private const val SALT_BYTES = 16
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"

    private val random = SecureRandom()

    fun randomSalt(): String {
        val bytes = ByteArray(SALT_BYTES)
        random.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun hash(
        secret: String,
        salt: String,
    ): String {
        val spec =
            PBEKeySpec(
                secret.toCharArray(),
                Base64.decode(salt, Base64.NO_WRAP),
                ITERATIONS,
                KEY_LENGTH,
            )
        val factory = SecretKeyFactory.getInstance(ALGORITHM)
        val key = factory.generateSecret(spec).encoded
        return Base64.encodeToString(key, Base64.NO_WRAP)
    }

    fun verify(
        secret: String,
        expectedHash: String,
        salt: String,
    ): Boolean {
        val actual = hash(secret, salt)
        return constantTimeEquals(actual, expectedHash)
    }

    private fun constantTimeEquals(
        a: String,
        b: String,
    ): Boolean {
        if (a.length != b.length) return false
        var result = 0
        for (i in a.indices) {
            result = result or (a[i].code xor b[i].code)
        }
        return result == 0
    }
}
