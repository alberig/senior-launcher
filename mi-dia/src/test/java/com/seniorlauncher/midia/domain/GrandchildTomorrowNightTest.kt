package com.seniorlauncher.midia.domain

import com.seniorlauncher.midia.data.model.MiDiaConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class GrandchildTomorrowNightTest {

    @Test
    fun tomorrowHintShowsOnlyNightCaregiverFromBrunoSync() {
        val todayJson = """
            {
              "current_caregiver": {"code": "mom", "name": "Mamá"},
              "slots_today": {
                "morning": {"caregiver": "mom"},
                "afternoon": {"caregiver": "dad"},
                "night": {"caregiver": "mom"}
              }
            }
        """.trimIndent()
        val tomorrowJson = """
            {
              "current_caregiver": {"code": "dad", "name": "Papá"},
              "slots_today": {
                "morning": {"caregiver": "mom"},
                "afternoon": {"caregiver": "dad"},
                "night": {"caregiver": "dad"}
              }
            }
        """.trimIndent()

        val status = GrandchildCalendarService.parseBrunoSyncResponses(
            todayJsonStr = todayJson,
            tomorrowJsonStr = tomorrowJson,
            childName = "Bruno"
        )

        assertEquals("Mañana estará con Papá", status.tomorrowHint)
        assertFalse(status.tomorrowHint.orEmpty().contains("Tarde"))
    }
}
