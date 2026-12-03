package com.seniorlauncher.midia.domain

import com.seniorlauncher.midia.data.model.MedicationFrequency
import com.seniorlauncher.midia.data.model.MedicationIntakeRecord
import com.seniorlauncher.midia.data.model.MedicationItem
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

data class TodayMedicationStatus(
    val item: MedicationItem,
    val takenRecord: MedicationIntakeRecord?,
    val isDueNowOrPast: Boolean
) {
    val isTaken: Boolean get() = takenRecord != null
}

/**
 * Motor de programación de pastillas diarias, semanales y cada 15 días (quincenales).
 */
object MedicationEngine {

    private val spanishLocale = Locale.forLanguageTag("es-ES")
    private val dayHeaderFormatter = DateTimeFormatter.ofPattern("EEEE, d 'de' MMM", spanishLocale)
    private val hourFormatter = SimpleDateFormat("HH:mm", spanishLocale)

    fun dayOfWeekName(isoDay: Int): String = when (isoDay) {
        1 -> "Lunes"
        2 -> "Martes"
        3 -> "Miércoles"
        4 -> "Jueves"
        5 -> "Viernes"
        6 -> "Sábado"
        7 -> "Domingo"
        else -> "Lunes"
    }

    fun dayOfWeekShort(isoDay: Int): String = when (isoDay) {
        1 -> "L"
        2 -> "M"
        3 -> "X"
        4 -> "J"
        5 -> "V"
        6 -> "S"
        7 -> "D"
        else -> "L"
    }

    /**
     * Calcula el `anchorEpochDay` para una toma quincenal (cada 14 días)
     * alineado al día de la semana elegido, empezando esta semana o la próxima.
     */
    fun computeBiweeklyAnchorEpochDay(
        dayOfWeekIso: Int,
        startsNextWeek: Boolean,
        today: LocalDate = LocalDate.now()
    ): Long {
        val targetDow = DayOfWeek.of(dayOfWeekIso.coerceIn(1, 7))
        val thisWeekDate = today.with(targetDow)
        val anchorDate = if (startsNextWeek) thisWeekDate.plusWeeks(1) else thisWeekDate
        return anchorDate.toEpochDay()
    }

    fun isDueOn(item: MedicationItem, date: LocalDate): Boolean {
        if (!item.enabled) return false
        return when (item.frequency) {
            MedicationFrequency.DAILY -> true
            MedicationFrequency.WEEKLY -> date.dayOfWeek.value == item.dayOfWeek.coerceIn(1, 7)
            MedicationFrequency.BIWEEKLY -> {
                val anchor = if (item.anchorEpochDay > 0L) {
                    item.anchorEpochDay
                } else {
                    computeBiweeklyAnchorEpochDay(item.dayOfWeek, startsNextWeek = false, today = date)
                }
                val diff = date.toEpochDay() - anchor
                Math.floorMod(diff, 14L) == 0L
            }
        }
    }

    fun getTodayMedications(
        medications: List<MedicationItem>,
        history: List<MedicationIntakeRecord>,
        today: LocalDate = LocalDate.now(),
        nowTime: LocalTime = LocalTime.now()
    ): List<TodayMedicationStatus> {
        val todayEpoch = today.toEpochDay()
        val takenTodayByMedId = history
            .filter { it.epochDay == todayEpoch }
            .associateBy { it.medicationId }

        return medications
            .filter { isDueOn(it, today) }
            .sortedBy { it.timeSlot.ordinal }
            .map { med ->
                val taken = takenTodayByMedId[med.id]
                TodayMedicationStatus(
                    item = med,
                    takenRecord = taken,
                    isDueNowOrPast = nowTime.hour >= med.timeSlot.startHour
                )
            }
    }

    fun formatScheduleDescription(item: MedicationItem): String {
        val slot = "${item.timeSlot.emoji} ${item.timeSlot.label}"
        val freq = when (item.frequency) {
            MedicationFrequency.DAILY -> "Todos los días"
            MedicationFrequency.WEEKLY -> "Cada ${dayOfWeekName(item.dayOfWeek)}"
            MedicationFrequency.BIWEEKLY -> "Cada 15 días (${dayOfWeekName(item.dayOfWeek)})"
        }
        return "$slot · $freq"
    }

    fun formatTakenTime(millis: Long): String {
        return hourFormatter.format(Date(millis))
    }

    fun formatRecordDay(epochDay: Long): String {
        return LocalDate.ofEpochDay(epochDay)
            .format(dayHeaderFormatter)
            .replaceFirstChar { it.titlecase(spanishLocale) }
    }

    fun buildHistoryTelegramSummary(
        seniorName: String,
        history: List<MedicationIntakeRecord>,
        limit: Int = 20
    ): String {
        val name = seniorName.ifBlank { "Tu madre" }
        if (history.isEmpty()) {
            return "💊 Histórico de pastillas de $name: aún no hay tomas registradas."
        }
        return buildString {
            append("💊 Histórico reciente de pastillas ($name):\n")
            history.take(limit).forEach { rec ->
                append("• ${formatRecordDay(rec.epochDay)} a las ${formatTakenTime(rec.takenAtMillis)} — ${rec.medicationName} (${rec.timeSlotLabel})\n")
            }
        }.trimEnd()
    }
}
