package com.seniorlauncher.midia.domain

import com.seniorlauncher.midia.data.model.FamilyBirthday
import com.seniorlauncher.midia.data.model.MedicationFrequency
import com.seniorlauncher.midia.data.model.MedicationIntakeRecord
import com.seniorlauncher.midia.data.model.MedicationItem
import com.seniorlauncher.midia.data.model.MedicationTimeSlot
import com.seniorlauncher.midia.data.model.PersonalMemoryQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun testMedicationScheduleDailyWeeklyBiweeklyAndHistory() {
        val tuesday = LocalDate.of(2026, 12, 1) // Martes (ISO dayOfWeek = 2)
        val dailyMed = MedicationItem(
            id = "m1",
            name = "Mañana",
            timeSlot = MedicationTimeSlot.MORNING,
            frequency = MedicationFrequency.DAILY
        )
        val weeklyTue = MedicationItem(
            id = "m2",
            name = "Semanal Martes",
            timeSlot = MedicationTimeSlot.MIDDAY,
            frequency = MedicationFrequency.WEEKLY,
            dayOfWeek = 2
        )
        val biweeklyAnchor = MedicationEngine.computeBiweeklyAnchorEpochDay(2, startsNextWeek = false, today = tuesday)
        val biweeklyMed = MedicationItem(
            id = "m3",
            name = "Quincenal",
            timeSlot = MedicationTimeSlot.EVENING,
            frequency = MedicationFrequency.BIWEEKLY,
            dayOfWeek = 2,
            anchorEpochDay = biweeklyAnchor
        )

        assertTrue(MedicationEngine.isDueOn(dailyMed, tuesday))
        assertTrue(MedicationEngine.isDueOn(weeklyTue, tuesday))
        assertFalse(MedicationEngine.isDueOn(weeklyTue, tuesday.plusDays(1)))
        assertTrue(MedicationEngine.isDueOn(biweeklyMed, tuesday))
        assertFalse(MedicationEngine.isDueOn(biweeklyMed, tuesday.plusWeeks(1)))
        assertTrue(MedicationEngine.isDueOn(biweeklyMed, tuesday.plusWeeks(2)))

        val history = listOf(
            MedicationIntakeRecord(
                medicationId = "m1",
                medicationName = "Mañana",
                timeSlotLabel = "Mañana",
                epochDay = tuesday.toEpochDay(),
                takenAtMillis = 1796112000000L
            )
        )
        val statuses = MedicationEngine.getTodayMedications(
            medications = listOf(dailyMed, weeklyTue, biweeklyMed),
            history = history,
            today = tuesday
        )
        assertEquals(3, statuses.size)
        assertTrue(statuses[0].isTaken)
        assertFalse(statuses[1].isTaken)
        assertFalse(statuses[2].isTaken)
    }

    @Test
    fun testImmichNaturalCaptions() {
        assertEquals(
            "Bruno y Javi en Blanes. Verano 2026",
            ImmichRepository.buildNaturalCaption(
                peopleNames = listOf("Bruno", "Javi"),
                city = "Blanes",
                date = LocalDate.of(2026, 8, 9)
            )
        )
        assertEquals(
            "Bruno e Isabel en Alcorcón. Otoño 2026",
            ImmichRepository.buildNaturalCaption(
                peopleNames = listOf("Bruno", "Isabel"),
                city = "Alcorcón",
                date = LocalDate.of(2026, 11, 13)
            )
        )
        assertEquals(
            "Bruno. Navidad 2025",
            ImmichRepository.buildNaturalCaption(
                peopleNames = listOf("Bruno"),
                city = "",
                date = LocalDate.of(2025, 12, 25)
            )
        )
        assertEquals(
            "En Cádiz. Verano 2026",
            ImmichRepository.buildNaturalCaption(
                peopleNames = emptyList(),
                city = "Cádiz",
                date = LocalDate.of(2026, 7, 15)
            )
        )
        // Nunca debe decir "en null" cuando el EXIF devuelve null
        assertEquals(
            "Bruno. Otoño 2026",
            ImmichRepository.buildNaturalCaption(
                peopleNames = listOf("Bruno", "null"),
                city = "null",
                date = LocalDate.of(2026, 10, 24)
            )
        )
    }

    @Test
    fun testOtaTagParsingAndVersionComparison() {
        assertEquals("1.2", MiDiaUpdateManager.extractVersionFromTag("midia-v1.2"))
        assertEquals("1.1.3", MiDiaUpdateManager.extractVersionFromTag("mi-dia-v1.1.3"))
        assertEquals("2.0", MiDiaUpdateManager.extractVersionFromTag("v2.0"))

        assertTrue(MiDiaUpdateManager.isRemoteNewer("1.1", "1.0"))
        assertTrue(MiDiaUpdateManager.isRemoteNewer("1.10", "1.2"))
        assertFalse(MiDiaUpdateManager.isRemoteNewer("1.0", "1.0"))
        assertFalse(MiDiaUpdateManager.isRemoteNewer("1.0", "1.1"))
    }

    @Test
    fun testPersonalAndBirthdayQuestionsInBrainGame() {
        val personal = listOf(
            PersonalMemoryQuestion(
                question = "¿En qué año te casaste?",
                correctAnswer = "1978",
                wrongOption1 = "1972",
                wrongOption2 = "1984",
                hint = "En mayo"
            )
        )
        val birthdays = listOf(
            FamilyBirthday(name = "Javi", relation = "Hijo", day = 14, month = 7)
        )
        val session = BrainExerciseEngine.generateSession(
            today = LocalDate.of(2026, 12, 2),
            roundOffset = 0,
            personalQuestions = personal,
            birthdays = birthdays
        )
        val first = session[0] as BrainExerciseEngine.CognitiveExercise.MultipleChoice
        assertTrue(
            first.prompt.contains("casaste") || first.prompt.contains("cumpleaños de Javi")
        )
        assertEquals(3, first.options.size)
    }

    @Test
    fun testBrunoSyncJsonParsing() {
        val sampleJson = """
            {
              "timestamp": "2026-12-02T17:30:00+01:00",
              "status": "school",
              "location": "Colegio",
              "activity_name": null,
              "current_caregiver": { "code": "J", "name": "Javi" },
              "slots_today": {
                "morning": { "caregiver": "J", "source": "override" },
                "afternoon": { "caregiver": "L", "source": "override" },
                "night": { "caregiver": "J", "source": "override" }
              },
              "gear_needed_today": ["Bañador", "Toalla"],
              "pending_medications": 0
            }
        """.trimIndent()

        val status = GrandchildCalendarService.parseBrunoSyncResponses(
            todayJsonStr = sampleJson,
            tomorrowJsonStr = null,
            childName = "Bruno"
        )
        assertEquals("Ahora Bruno está con Javi", status.todayTitle)
        assertTrue(status.todaySubtitle.contains("Colegio"))
        assertTrue(status.todaySubtitle.contains("Mañana: Javi"))
        assertTrue(status.todaySubtitle.contains("Tarde: Luis"))
        assertTrue(status.todaySubtitle.contains("Noche: Javi"))
        assertFalse(status.todaySubtitle.contains("null"))
    }
}
