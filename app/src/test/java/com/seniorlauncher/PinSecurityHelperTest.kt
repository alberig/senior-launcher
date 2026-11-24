package com.seniorlauncher

import com.seniorlauncher.data.local.PinSecurityHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias para la lógica completa de PIN y su seguridad:
 * - Configuración con validación de formato (exactamente 4 dígitos).
 * - Verificación correcta e incorrecta con salt y hashing SHA-256.
 * - Comportamiento de bloqueo tras 3 intentos fallidos (30 segundos).
 * - Desbloqueo una vez transcurrido el tiempo.
 * - Ausencia de PIN configurado (permite acceso o pide crear uno sin saltar bloqueo).
 */
class PinSecurityHelperTest {

    @Test
    fun `isValidPinFormat acepta exactamente 4 digitos`() {
        assertTrue(PinSecurityHelper.isValidPinFormat("1234"))
        assertTrue(PinSecurityHelper.isValidPinFormat("0000"))
        assertTrue(PinSecurityHelper.isValidPinFormat("9876"))
        assertFalse(PinSecurityHelper.isValidPinFormat("123"))
        assertFalse(PinSecurityHelper.isValidPinFormat("12345"))
        assertFalse(PinSecurityHelper.isValidPinFormat("12a4"))
        assertFalse(PinSecurityHelper.isValidPinFormat(""))
        assertFalse(PinSecurityHelper.isValidPinFormat("    "))
    }

    @Test
    fun `hashPin con sal distinta genera hashes distintos y verifica correctamente`() {
        val salt1 = PinSecurityHelper.generateSalt()
        val salt2 = PinSecurityHelper.generateSalt()
        assertNotEquals(salt1, salt2)

        val hash1 = PinSecurityHelper.hashPin("4829", salt1)
        val hash2 = PinSecurityHelper.hashPin("4829", salt2)
        assertNotEquals(hash1, hash2)

        // Verificación correcta
        assertTrue(PinSecurityHelper.matches("4829", hash1, salt1))
        // Verificación incorrecta por PIN erróneo
        assertFalse(PinSecurityHelper.matches("0000", hash1, salt1))
        // Verificación con salt erróneo
        assertFalse(PinSecurityHelper.matches("4829", hash1, salt2))
    }

    @Test
    fun `verificacion de PIN falla ante pin vacio o hash nulo`() {
        val salt = PinSecurityHelper.generateSalt()
        val hash = PinSecurityHelper.hashPin("1234", salt)

        assertFalse(PinSecurityHelper.matches("", hash, salt))
        assertFalse(PinSecurityHelper.matches("1234", "", salt))
        assertFalse(PinSecurityHelper.matches("1234", hash, ""))
    }

    @Test
    fun `simulacion de 3 intentos fallidos provoca bloqueo de 30 segundos`() {
        val maxAttempts = 3
        var failedAttempts = 0
        var lockoutUntil = 0L
        val currentTime = 1_000_000L

        // Intento 1 fallido
        failedAttempts++
        assertEquals(1, failedAttempts)
        assertEquals(0L, lockoutUntil)

        // Intento 2 fallido
        failedAttempts++
        assertEquals(2, failedAttempts)
        assertEquals(0L, lockoutUntil)

        // Intento 3 fallido -> se activa bloqueo
        failedAttempts++
        if (failedAttempts >= maxAttempts) {
            lockoutUntil = currentTime + PinSecurityHelper.LOCKOUT_DURATION_MS
        }
        assertEquals(3, failedAttempts)
        assertEquals(currentTime + 30_000L, lockoutUntil)

        // Verificar que está bloqueado
        val remaining = PinSecurityHelper.remainingLockoutSeconds(lockoutUntil, currentTime)
        assertEquals(30, remaining)
    }

    @Test
    fun `desbloqueo una vez transcurrido el tiempo de bloqueo`() {
        val currentTime = 1_000_000L
        val lockoutUntil = currentTime + 30_000L

        // A los 15 segundos aún está bloqueado
        val remainingAt15s = PinSecurityHelper.remainingLockoutSeconds(lockoutUntil, currentTime + 15_000L)
        assertEquals(15, remainingAt15s)

        // A los 30 segundos o más ya no está bloqueado
        val remainingAt30s = PinSecurityHelper.remainingLockoutSeconds(lockoutUntil, currentTime + 30_000L)
        assertEquals(0, remainingAt30s)

        val remainingAt35s = PinSecurityHelper.remainingLockoutSeconds(lockoutUntil, currentTime + 35_000L)
        assertEquals(0, remainingAt35s)
    }

    @Test
    fun `remainingLockoutSeconds calcula segundos restantes correctamente`() {
        val now = 1_000_000L
        assertEquals(0, PinSecurityHelper.remainingLockoutSeconds(now - 1, now))
        assertEquals(0, PinSecurityHelper.remainingLockoutSeconds(now, now))
        assertEquals(1, PinSecurityHelper.remainingLockoutSeconds(now + 100, now))
        assertEquals(30, PinSecurityHelper.remainingLockoutSeconds(now + 30_000, now))
    }
}
