package com.seniorlauncher.midia.domain

import com.seniorlauncher.midia.data.model.FamilyBirthday
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class MiDiaDomainTest {

    @Test
    fun testChristmasPeriod() {
        val ctx = SeasonAndPeriodEngine.buildPeriodContext(
            seniorName = "Isabel",
            today = LocalDate.of(2026, 12, 1),
            nowTime = LocalTime.of(9, 30)
        )
        assertTrue(ctx.greeting.contains("Buenos días, Isabel"))
        assertTrue(ctx.specialPeriodTitle.contains("Navidad"))
        assertTrue(ctx.specialPeriodDetail.contains("23 días"))
    }

    @Test
    fun testEaster2026Period() {
        // Domingo de Resurrección 2026 es el 5 de abril -> Jueves Santo 2 de abril
        val ctx = SeasonAndPeriodEngine.buildPeriodContext(
            seniorName = "Isabel",
            today = LocalDate.of(2026, 4, 2),
            nowTime = LocalTime.of(16, 0)
        )
        assertTrue(ctx.specialPeriodTitle.contains("Semana Santa"))
        assertTrue(ctx.specialPeriodDetail.contains("Jueves Santo"))
    }

    @Test
    fun testUpcomingBirthdays() {
        val today = LocalDate.of(2026, 12, 1)
        val birthdays = listOf(
            FamilyBirthday(name = "Leo", relation = "Nieto", day = 1, month = 12, birthYear = 2018),
            FamilyBirthday(name = "Alba", relation = "Hija", day = 5, month = 12, birthYear = 1985),
            FamilyBirthday(name = "Lejano", relation = "Tío", day = 15, month = 6, birthYear = 1960)
        )
        val upcoming = SeasonAndPeriodEngine.computeUpcomingBirthdays(birthdays, today)
        assertEquals(2, upcoming.size)
        assertEquals("Leo", upcoming[0].birthday.name)
        assertEquals(0, upcoming[0].daysUntil)
        assertEquals(8, upcoming[0].turningAge)
        assertEquals("Alba", upcoming[1].birthday.name)
        assertEquals(4, upcoming[1].daysUntil)
    }

    @Test
    fun testIcsParserSingleAndWeeklyEvent() {
        val ics = """
            BEGIN:VCALENDAR
            VERSION:2.0
            BEGIN:VEVENT
            DTSTART;VALUE=DATE:20261201
            DTEND;VALUE=DATE:20261203
            SUMMARY:Leo con Mamá
            END:VEVENT
            BEGIN:VEVENT
            DTSTART;VALUE=DATE:20261119
            DTEND;VALUE=DATE:20261120
            RRULE:FREQ=WEEKLY;INTERVAL=1;BYDAY=TH
            SUMMARY:Leo con Papá
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()

        val events = GrandchildCalendarService.parseIcs(
            icsContent = ics,
            windowStart = LocalDate.of(2026, 12, 1),
            windowEnd = LocalDate.of(2026, 12, 4)
        )
        assertTrue(events.any { it.title == "Leo con Mamá" && it.startDate == LocalDate.of(2026, 12, 1) && it.endDateInclusive == LocalDate.of(2026, 12, 2) })
        assertTrue(events.any { it.title == "Leo con Papá" && it.startDate == LocalDate.of(2026, 12, 3) })
    }

    @Test
    fun testBrainExerciseSessionStructureAndDeterminism() {
        val date = LocalDate.of(2026, 12, 1)
        val sessionA = BrainExerciseEngine.generateSession(today = date, roundOffset = 0)
        val sessionB = BrainExerciseEngine.generateSession(today = date, roundOffset = 0)
        val nextRound = BrainExerciseEngine.generateSession(today = date, roundOffset = 1)

        assertEquals(4, sessionA.size)
        assertEquals(sessionA, sessionB)
        assertTrue(sessionA[0] is BrainExerciseEngine.CognitiveExercise.MultipleChoice)
        assertTrue(sessionA[1] is BrainExerciseEngine.CognitiveExercise.MultipleChoice)
        val order = sessionA[2] as BrainExerciseEngine.CognitiveExercise.NumberOrder
        assertEquals(4, order.sortedNumbers.size)
        assertEquals(order.displayNumbers.sorted(), order.sortedNumbers)

        val pairs = sessionA[3] as BrainExerciseEngine.CognitiveExercise.MemoryPairs
        assertEquals(6, pairs.cards.size)
        assertEquals(3, pairs.cards.map { it.pairId }.distinct().size)
        assertTrue(nextRound[2] != sessionA[2])
    }
}
