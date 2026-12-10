package com.seniorlauncher.midia.data.model

import kotlinx.serialization.Serializable

@Serializable
data class FamilyBirthday(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val relation: String = "", // Ej: "Nieto", "Hija", "Hermana"
    val day: Int,
    val month: Int, // 1..12
    val birthYear: Int? = null,
    val phoneNumber: String = ""
)

@Serializable
data class PersonalMemoryQuestion(
    val id: String = java.util.UUID.randomUUID().toString(),
    val question: String,          // Ej: "¿En qué año te casaste?"
    val correctAnswer: String,     // Ej: "1978"
    val wrongOption1: String,      // Ej: "1972"
    val wrongOption2: String,      // Ej: "1985"
    val hint: String = ""          // Ej: "Fue un mes de mayo muy soleado"
)

@Serializable
data class RadioStation(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val subtitle: String,
    val streamUrl: String
)

@Serializable
data class CaregiverNote(
    val text: String,
    val author: String,
    val timestampMillis: Long,
    val updateId: Long = 0L,
    val acknowledged: Boolean = false
)

@Serializable
enum class MedicationTimeSlot(val label: String, val emoji: String, val startHour: Int) {
    MORNING("Por la mañana", "🌅", 6),
    MIDDAY("Mediodía", "☀️", 12),
    EVENING("Tarde / Noche", "🌙", 17)
}

@Serializable
enum class MedicationFrequency(val label: String) {
    DAILY("Todos los días"),
    WEEKLY("Una vez por semana"),
    BIWEEKLY("Cada 15 días")
}

@Serializable
data class MedicationItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val instructions: String = "",
    val timeSlot: MedicationTimeSlot = MedicationTimeSlot.MORNING,
    val frequency: MedicationFrequency = MedicationFrequency.DAILY,
    val dayOfWeek: Int = 1, // 1 = Lunes .. 7 = Domingo
    val anchorEpochDay: Long = 0L, // Día de referencia para frecuencia quincenal (cada 14 días)
    val enabled: Boolean = true
)

@Serializable
data class MedicationIntakeRecord(
    val id: String = java.util.UUID.randomUUID().toString(),
    val medicationId: String,
    val medicationName: String,
    val timeSlotLabel: String,
    val epochDay: Long,
    val takenAtMillis: Long
)

fun defaultMedications(): List<MedicationItem> = listOf(
    MedicationItem(
        id = "med_morning",
        name = "Pastillas de la mañana",
        instructions = "Con el desayuno",
        timeSlot = MedicationTimeSlot.MORNING,
        frequency = MedicationFrequency.DAILY
    ),
    MedicationItem(
        id = "med_evening",
        name = "Pastillas de la tarde/noche",
        instructions = "Con la merienda o la cena",
        timeSlot = MedicationTimeSlot.EVENING,
        frequency = MedicationFrequency.DAILY
    )
)

@Serializable
data class MiDiaConfig(
    val seniorName: String = "Isabel",
    val darkTheme: Boolean = false,
    val caregiverPin: String = "1234",
    // Immich
    val immichBaseUrl: String = "",
    val immichApiKey: String = "",
    val immichTags: String = "mama, recuerdos",
    val immichAlbumId: String = "",
    val dailyMemoriesCount: Int = 8,
    // Calendario / API Bruno-Sync (¿Dónde está Bruno hoy?)
    val grandchildName: String = "Bruno",
    val brunoSyncBaseUrl: String = "https://bruno.patunet.eu",
    val brunoSyncApiKey: String = "",
    val grandchildIcsUrl: String = "",
    val grandchildLocalCalendarName: String = "",
    val momHomeKeywords: String = "mamá, mama, casa, conmigo, abuela",
    val dadHomeKeywords: String = "papá, papa, padre",
    val momLabel: String = "en tu casa (con Mamá)",
    val dadLabel: String = "en casa de su Papá",
    // Tiempo
    val cityName: String = "Madrid",
    val latitude: Double = 40.4168,
    val longitude: Double = -3.7038,
    // Cumpleaños
    val birthdays: List<FamilyBirthday> = emptyList(),
    // Preguntas personales/familiares para el juego mental
    val personalQuestions: List<PersonalMemoryQuestion> = emptyList(),
    // Noticias RSS
    val newsRssUrl: String = "https://www.20minutos.es/rss/",
    val maxHeadlines: Int = 5,
    // Telegram (Notas del día y avisos de favoritos)
    val telegramBotToken: String = "",
    val telegramChatId: String = "",
    val caregiverDisplayName: String = "Tu familia",
    // Radio
    val radioStations: List<RadioStation> = defaultRadioStations(),
    // Pastillas / Medicación
    val medications: List<MedicationItem> = defaultMedications(),
    // Marco de fotos al cargar
    val autoPhotoFrameOnCharge: Boolean = true,
    val photoFrameIntervalSeconds: Int = 15,
    // Portal Remoto del Cuidador (Homelab)
    val portalBaseUrl: String = "https://cuidador.patunet.eu",
    val portalApiKey: String = "",
    val portalDeviceId: String = "mama",
    val portalConfigRevision: Long = 0L
)

fun defaultRadioStations(): List<RadioStation> = listOf(
    RadioStation(
        id = "rne1",
        name = "RNE Radio Nacional",
        subtitle = "Noticias, tertulias y compañía",
        streamUrl = "https://dispatcher.rndfnk.com/crtve/rne1/main/mp3/high"
    ),
    RadioStation(
        id = "rne_clasica",
        name = "Radio Clásica",
        subtitle = "Música tranquila y clásica",
        streamUrl = "https://dispatcher.rndfnk.com/crtve/rnerc/main/mp3/high"
    ),
    RadioStation(
        id = "rne5",
        name = "Radio 5 Todo Noticias",
        subtitle = "Actualidad cada media hora",
        streamUrl = "https://dispatcher.rndfnk.com/crtve/rne5/main/mp3/high"
    ),
    RadioStation(
        id = "cope",
        name = "COPE",
        subtitle = "Información y entretenimiento",
        streamUrl = "https://flucast03-o-cloud.flumotion.com/cope/net1.mp3"
    ),
    RadioStation(
        id = "ser",
        name = "Cadena SER",
        subtitle = "Actualidad y programas",
        streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/CADENASER.mp3"
    ),
    RadioStation(
        id = "radiolo",
        name = "Radiolé",
        subtitle = "Copla, flamenco y música española",
        streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/RADIOLE.mp3"
    ),
    RadioStation(
        id = "dial",
        name = "Cadena Dial",
        subtitle = "Música en español de siempre",
        streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/CADENADIAL.mp3"
    )
)

/**
 * Un recuerdo (foto o vídeo) obtenido de Immich para la selección diaria.
 */
data class MemoryItem(
    val id: String,
    val isVideo: Boolean,
    val thumbnailUrl: String,
    val mediaUrl: String,
    val dateLabel: String,        // Ej: "14 de julio de 2023"
    val caption: String = "",     // Ej: "Bruno y Javi en Blanes. Verano 2026"
    val peopleNames: List<String> = emptyList(),
    val yearsAgo: Int? = null,    // Si coincide con "Tal día como hoy"
    val description: String = "",
    val locationLabel: String = "",
    val isOnThisDay: Boolean = false
)

enum class GrandchildLocationType {
    WITH_MOM,
    WITH_DAD,
    SPECIAL_EVENT,
    UNKNOWN,
    NOT_CONFIGURED
}

data class GrandchildStatus(
    val todayType: GrandchildLocationType,
    val todayTitle: String,
    val todaySubtitle: String,
    val tomorrowHint: String? = null
)

data class WeatherSummary(
    val cityName: String,
    val temperatureC: Int,
    val minTempC: Int,
    val maxTempC: Int,
    val conditionLabel: String,
    val adviceText: String,
    val iconType: WeatherIconType
)

enum class WeatherIconType {
    SUNNY, PARTLY_CLOUDY, CLOUDY, RAIN, STORM, SNOW, FOG
}

data class NewsHeadline(
    val id: String,
    val title: String,
    val summary: String,
    val source: String,
    val publishedLabel: String
)

data class UpcomingBirthday(
    val birthday: FamilyBirthday,
    val daysUntil: Int, // 0 = hoy
    val turningAge: Int?
)

data class PeriodContext(
    val greeting: String,
    val fullDateLabel: String,
    val dayPartLabel: String,     // Mañana, Mediodía, Tarde, Noche
    val seasonLabel: String,      // Primavera, Verano, Otoño, Invierno
    val specialPeriodTitle: String,
    val specialPeriodDetail: String,
    val emoji: String
)

data class DailyProverb(
    val firstHalf: String,
    val secondHalf: String,
    val meaning: String
)
