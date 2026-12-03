package com.seniorlauncher.midia.domain

import com.seniorlauncher.midia.data.model.FamilyBirthday
import com.seniorlauncher.midia.data.model.PeriodContext
import com.seniorlauncher.midia.data.model.UpcomingBirthday
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Calcula orientación temporal cálida y comprensible:
 * - Saludo según hora del día
 * - Estación del año
 * - Periodo o festividad actual / próxima (Navidad, Semana Santa dinámica, Reyes, Verano, etc.)
 * - Cumpleaños de la familia (hoy y próximos 14 días)
 */
object SeasonAndPeriodEngine {

    private val spanishLocale = Locale("es", "ES")
    private val fullDateFormatter = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", spanishLocale)

    fun buildPeriodContext(
        seniorName: String,
        today: LocalDate = LocalDate.now(),
        nowTime: LocalTime = LocalTime.now()
    ): PeriodContext {
        val cleanName = seniorName.trim()
        val nameSuffix = if (cleanName.isNotEmpty()) ", $cleanName" else ""

        val (greeting, dayPart) = when (nowTime.hour) {
            in 6..12 -> "¡Buenos días$nameSuffix!" to "Por la mañana"
            in 13..14 -> "¡Buenas tardes$nameSuffix!" to "Mediodía"
            in 15..20 -> "¡Buenas tardes$nameSuffix!" to "Por la tarde"
            else -> "¡Buenas noches$nameSuffix!" to "Por la noche"
        }

        val fullDate = today.format(fullDateFormatter)
            .replaceFirstChar { it.titlecase(spanishLocale) }

        val season = computeSeason(today)
        val (periodTitle, periodDetail, emoji) = computeSpecialPeriod(today, season)

        return PeriodContext(
            greeting = greeting,
            fullDateLabel = fullDate,
            dayPartLabel = dayPart,
            seasonLabel = season,
            specialPeriodTitle = periodTitle,
            specialPeriodDetail = periodDetail,
            emoji = emoji
        )
    }

    fun computeUpcomingBirthdays(
        birthdays: List<FamilyBirthday>,
        today: LocalDate = LocalDate.now(),
        horizonDays: Int = 21
    ): List<UpcomingBirthday> {
        return birthdays.mapNotNull { b ->
            val safeMonth = b.month.coerceIn(1, 12)
            val thisYearDate = safeLocalDate(today.year, safeMonth, b.day) ?: return@mapNotNull null
            val nextDate = if (thisYearDate.isBefore(today)) {
                safeLocalDate(today.year + 1, safeMonth, b.day) ?: return@mapNotNull null
            } else {
                thisYearDate
            }
            val days = ChronoUnit.DAYS.between(today, nextDate).toInt()
            if (days in 0..horizonDays) {
                val turningAge = b.birthYear?.let { year ->
                    (nextDate.year - year).takeIf { it in 1..120 }
                }
                UpcomingBirthday(
                    birthday = b,
                    daysUntil = days,
                    turningAge = turningAge
                )
            } else {
                null
            }
        }.sortedBy { it.daysUntil }
    }

    private fun safeLocalDate(year: Int, month: Int, day: Int): LocalDate? {
        return runCatching {
            val maxDay = Month.of(month).length(LocalDate.of(year, 1, 1).isLeapYear)
            LocalDate.of(year, month, day.coerceIn(1, maxDay))
        }.getOrNull()
    }

    private fun computeSeason(date: LocalDate): String {
        val m = date.monthValue
        val d = date.dayOfMonth
        return when {
            (m == 3 && d >= 20) || m == 4 || m == 5 || (m == 6 && d < 21) -> "Primavera"
            (m == 6 && d >= 21) || m == 7 || m == 8 || (m == 9 && d < 22) -> "Verano"
            (m == 9 && d >= 22) || m == 10 || m == 11 || (m == 12 && d < 21) -> "Otoño"
            else -> "Invierno"
        }
    }

    private fun computeSpecialPeriod(today: LocalDate, season: String): Triple<String, String, String> {
        val year = today.year
        val easterSunday = computeEasterSunday(year)
        val palmSunday = easterSunday.minusDays(7)
        val ashWednesday = easterSunday.minusDays(46)
        val carnivalStart = ashWednesday.minusDays(5)

        val christmasEve = LocalDate.of(year, 12, 24)
        val christmasDay = LocalDate.of(year, 12, 25)
        val newYearsEve = LocalDate.of(year, 12, 31)
        val epiphany = LocalDate.of(year, 1, 6)
        val mothersDay = firstSundayOfMay(year)
        val sanJuan = LocalDate.of(year, 6, 24)
        val allSaints = LocalDate.of(year, 11, 1)

        return when {
            // Navidad y Reyes
            today.month == Month.JANUARY && today.dayOfMonth == 1 ->
                Triple("¡Feliz Año Nuevo $year!", "Comenzamos un año nuevo lleno de buenos momentos.", "🎆")
            today.month == Month.JANUARY && today.dayOfMonth in 2..5 -> {
                val days = ChronoUnit.DAYS.between(today, epiphany)
                val detail = if (days == 1L) "¡Esta noche llegan los Reyes Magos!" else "Faltan $days días para el Día de Reyes."
                Triple("Época de Reyes Magos", detail, "👑")
            }
            today == epiphany ->
                Triple("¡Feliz Día de Reyes!", "Día de roscón, ilusión y familia.", "👑")
            today == christmasEve ->
                Triple("¡Hoy es Nochebuena!", "Noche especial de Navidad en familia.", "🎄")
            today == christmasDay ->
                Triple("¡Feliz Navidad!", "Que disfrutes de un día precioso de Navidad.", "🎄")
            today == newYearsEve ->
                Triple("¡Hoy es Nochevieja!", "Esta noche despedimos el año con las uvas.", "🥂")
            today.month == Month.DECEMBER && today.dayOfMonth in 26..30 -> {
                val days = ChronoUnit.DAYS.between(today, newYearsEve)
                Triple("Estamos en Navidad", "Faltan $days días para Nochevieja y despedir el año.", "🎄")
            }
            today.month == Month.DECEMBER && today.dayOfMonth in 1..23 -> {
                val days = ChronoUnit.DAYS.between(today, christmasEve)
                val detail = when (days) {
                    1L -> "Mañana es Nochebuena."
                    else -> "Faltan $days días para Nochebuena."
                }
                Triple("Ya estamos en época de Navidad", detail, "✨")
            }

            // Semana Santa y Carnaval (dinámicos cada año)
            !today.isBefore(palmSunday) && !today.isAfter(easterSunday) -> {
                val dayName = when (today) {
                    palmSunday -> "Hoy es Domingo de Ramos."
                    easterSunday.minusDays(3) -> "Hoy es Jueves Santo."
                    easterSunday.minusDays(2) -> "Hoy es Viernes Santo."
                    easterSunday.minusDays(1) -> "Hoy es Sábado Santo."
                    easterSunday -> "¡Hoy es Domingo de Resurrección!"
                    else -> "Días de Semana Santa y primavera."
                }
                Triple("Estamos en Semana Santa", dayName, "🌿")
            }
            !today.isBefore(palmSunday.minusDays(10)) && today.isBefore(palmSunday) -> {
                val days = ChronoUnit.DAYS.between(today, palmSunday)
                Triple("Se acerca la Semana Santa", "Faltan $days días para el Domingo de Ramos.", "🌿")
            }
            !today.isBefore(carnivalStart) && !today.isAfter(ashWednesday) ->
                Triple("Estamos en Carnaval", "Días de alegría antes de la primavera.", "🎭")

            // Día de la Madre (primer domingo de mayo en España)
            today == mothersDay ->
                Triple("¡Feliz Día de la Madre!", "Hoy celebramos a todas las madres.", "💐")
            !today.isBefore(mothersDay.minusDays(6)) && today.isBefore(mothersDay) -> {
                val days = ChronoUnit.DAYS.between(today, mothersDay)
                Triple("Pronto es el Día de la Madre", "Faltan $days días para celebrarlo.", "💐")
            }

            // San Juan y Verano
            today == sanJuan || today == sanJuan.minusDays(1) ->
                Triple("Llega San Juan y el verano", "Las noches más cortas y luminosas del año.", "☀️")

            // Todos los Santos
            today == allSaints || today == allSaints.minusDays(1) ->
                Triple("Todos los Santos", "Tiempo de otoño, castañas y recordar con cariño.", "🍂")

            // Estación general
            else -> when (season) {
                "Primavera" -> Triple("Estamos en Primavera", "Los días son más largos y empiezan las flores.", "🌸")
                "Verano" -> Triple("Estamos en Verano", "Días largos de sol; recuerda hidratarte bien.", "☀️")
                "Otoño" -> Triple("Estamos en Otoño", "Tiempo tranquilo y suave, ideal para paseos.", "🍂")
                else -> Triple("Estamos en Invierno", "Tiempo de abrigarse bien y disfrutar del hogar.", "❄️")
            }
        }
    }

    private fun firstSundayOfMay(year: Int): LocalDate {
        var d = LocalDate.of(year, Month.MAY, 1)
        while (d.dayOfWeek != java.time.DayOfWeek.SUNDAY) {
            d = d.plusDays(1)
        }
        return d
    }

    /**
     * Algoritmo anónimo gregoriano (Meeus/Jones/Butcher) para calcular el Domingo de Pascua.
     */
    private fun computeEasterSunday(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        return LocalDate.of(year, month, day)
    }
}
