package com.seniorlauncher.data.local

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Resultado de verificar el PIN del Modo Cuidador.
 */
sealed interface PinVerificationResult {
    data object Success : PinVerificationResult
    data class Invalid(val attemptsRemaining: Int) : PinVerificationResult
    data class LockedOut(val remainingSeconds: Int) : PinVerificationResult
    data object NotConfigured : PinVerificationResult
}

/**
 * Utilidad criptográfica pura para almacenar y verificar el PIN de 4 dígitos
 * mediante hash PBKDF2-HMAC-SHA256 con sal aleatoria y bloqueo temporal tras 3 fallos.
 */
object PinSecurityHelper {
    const val PIN_LENGTH = 4
    const val MAX_FAILED_ATTEMPTS = 3
    const val LOCKOUT_DURATION_MS = 30_000L

    private const val SALT_BYTES = 16
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH_BITS = 256
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"

    private val secureRandom = SecureRandom()

    /**
     * Comprueba que el formato del PIN sea exactamente 4 dígitos numéricos.
     */
    fun isValidPinFormat(pin: String): Boolean =
        pin.length == PIN_LENGTH && pin.all { it.isDigit() }

    /**
     * Genera una sal aleatoria codificada en Base64.
     */
    fun generateSalt(): String {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        return Base64.getEncoder().encodeToString(salt)
    }

    /**
     * Genera un código de recuperación aleatorio de 6 dígitos para apuntar en papel.
     */
    fun generateRecoveryCode(): String {
        val number = secureRandom.nextInt(900_000) + 100_000
        return number.toString()
    }

    /**
     * Calcula el hash del PIN concatenado con su sal usando PBKDF2WithHmacSHA256.
     */
    fun hashPin(pin: String, saltBase64: String): String {
        val salt = Base64.getDecoder().decode(saltBase64)
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance(ALGORITHM)
        val hash = factory.generateSecret(spec).encoded
        return Base64.getEncoder().encodeToString(hash)
    }

    /**
     * Verifica en tiempo constante si el PIN introducido coincide con el hash almacenado.
     */
    fun matches(inputPin: String, storedHashBase64: String, saltBase64: String): Boolean {
        if (storedHashBase64.isEmpty() || saltBase64.isEmpty()) return false
        return try {
            val expectedBytes = Base64.getDecoder().decode(storedHashBase64)
            val actualBytes = Base64.getDecoder().decode(hashPin(inputPin, saltBase64))
            MessageDigest.isEqual(expectedBytes, actualBytes)
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    /**
     * Calcula los segundos restantes de bloqueo o 0 si no está bloqueado.
     */
    fun remainingLockoutSeconds(lockoutUntilMillis: Long, nowMillis: Long = System.currentTimeMillis()): Int {
        if (lockoutUntilMillis <= nowMillis) return 0
        val diffMs = lockoutUntilMillis - nowMillis
        return ((diffMs + 999L) / 1000L).toInt().coerceAtLeast(1)
    }
}
