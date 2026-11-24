package com.seniorlauncher

import com.seniorlauncher.domain.CalendarReader
import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarReaderTest {

    @Test
    fun `formatEventLine formatea horas en punto y con minutos para Hoy y Manana`() {
        assertEquals(
            "Dentista Hoy a las 18h",
            CalendarReader.formatEventLine(
                title = "Dentista",
                isTomorrow = false,
                allDay = false,
                hour = 18,
                minute = 0
            )
        )
        assertEquals(
            "Neurocirujano Mañana a las 9h",
            CalendarReader.formatEventLine(
                title = "Neurocirujano",
                isTomorrow = true,
                allDay = false,
                hour = 9,
                minute = 0
            )
        )
        assertEquals(
            "Médico Hoy a las 10:30h",
            CalendarReader.formatEventLine(
                title = "Médico",
                isTomorrow = false,
                allDay = false,
                hour = 10,
                minute = 30
            )
        )
        assertEquals(
            "Cumpleaños Ana Mañana (todo el día)",
            CalendarReader.formatEventLine(
                title = "Cumpleaños Ana",
                isTomorrow = true,
                allDay = true,
                hour = 0,
                minute = 0
            )
        )
    }
}
