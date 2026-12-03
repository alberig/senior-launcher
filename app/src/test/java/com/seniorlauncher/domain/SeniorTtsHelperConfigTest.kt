package com.seniorlauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeniorTtsHelperConfigTest {

    @Test
    fun speechRateIsPausedForBradipsiquia() {
        assertTrue(
            "La velocidad TTS debe estar entre 0.85f y 0.90f",
            SeniorTtsHelper.SENIOR_SPEECH_RATE in 0.85f..0.90f
        )
        assertEquals(0.88f, SeniorTtsHelper.SENIOR_SPEECH_RATE, 0.001f)
    }

    @Test
    fun localeTagIsSpanishSpain() {
        assertEquals("es-ES", SeniorTtsHelper.SENIOR_LOCALE_TAG)
    }
}
