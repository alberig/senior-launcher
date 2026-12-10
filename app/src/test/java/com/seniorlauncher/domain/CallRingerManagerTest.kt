package com.seniorlauncher.domain

import com.seniorlauncher.data.model.SeniorContact
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallRingerManagerTest {

    @Test
    fun matchesFavoriteRegardlessOfSpanishPrefixOrSpaces() {
        val favorites = listOf(
            SeniorContact(id = "1", name = "Hijo", phone = "+34 600 111 222")
        )
        assertTrue(CallRingerManager.isFavoriteNumber("600111222", favorites))
        assertTrue(CallRingerManager.isFavoriteNumber("+34600111222", favorites))
        assertTrue(CallRingerManager.isFavoriteNumber("0034 600-111-222", favorites))
        assertFalse(CallRingerManager.isFavoriteNumber("699888777", favorites))
        assertFalse(CallRingerManager.isFavoriteNumber("", favorites))
    }
}
