package com.seniorlauncher.midia.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MiDiaDateRefreshTest {

    @Test
    fun hasDayChangedDetectsNewCalendarDay() {
        val dec4 = LocalDate.of(2026, 12, 4)
        val dec9 = LocalDate.of(2026, 12, 9)
        assertFalse(hasCalendarDayChanged(dec4, dec4))
        assertTrue(hasCalendarDayChanged(dec4, dec9))
    }
}
