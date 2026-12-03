package com.seniorlauncher.midia.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionDebounceGuardTest {

    @Test
    fun blocksRapidDoubleTapForSameKeyWithinCooldown() {
        val guard = ActionDebounceGuard(cooldownMs = 1500L)
        assertTrue(guard.tryAcquire("med_1", nowMillis = 1000L))
        assertFalse(guard.tryAcquire("med_1", nowMillis = 1200L))
        assertFalse(guard.tryAcquire("med_1", nowMillis = 2499L))
        assertTrue(guard.tryAcquire("med_1", nowMillis = 2500L))
    }

    @Test
    fun allowsIndependentKeysSimultaneously() {
        val guard = ActionDebounceGuard(cooldownMs = 1500L)
        assertTrue(guard.tryAcquire("med_1", nowMillis = 1000L))
        assertTrue(guard.tryAcquire("note_ack", nowMillis = 1050L))
        assertFalse(guard.tryAcquire("note_ack", nowMillis = 1500L))
    }
}
