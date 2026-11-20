package com.seniorlauncher

import com.seniorlauncher.data.local.PinSecurityHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinSecurityHelperTest {

    @Test
    fun `isValidPinFormat acepta exactamente 4 digitos`() {
        assertTrue(PinSecurityHelper.isValidPinFormat("1234"))
        assertTrue(PinSecurityHelper.isValidPinFormat("0000"))
        assertFalse(PinSecurityHelper.isValidPinFormat("123"))
        assertFalse(PinSecurityHelper.isValidPinFormat("12345"))
        assertFalse(PinSecurityHelper.isValidPinFormat("12a4"))
    }

    @Test
    fun `hashPin con sal distinta genera hashes distintos y verifica correctamente`() {
        val salt1 = PinSecurityHelper.generateSalt()
        val salt2 = PinSecurityHelper.generateSalt()
        assertNotEquals(salt1, salt2)

        val hash1 = PinSecurityHelper.hashPin("4829", salt1)
        val hash2 = PinSecurityHelper.hashPin("4829", salt2)
        assertNotEquals(hash1, hash2)

        assertTrue(PinSecurityHelper.matches("4829", hash1, salt1))
        assertFalse(PinSecurityHelper.matches("0000", hash1, salt1))
        assertFalse(PinSecurityHelper.matches("4829", hash1, salt2))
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
