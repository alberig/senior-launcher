package com.seniorlauncher.data.model

/**
 * Identificadores de los 6 botones principales de la pantalla de inicio.
 */
enum class HomeActionId(val defaultLabel: String) {
    CALL("Llamar"),
    MESSAGES("WhatsApp"),
    CAMERA("Cámara"),
    PHOTOS("Fotos"),
    INSTAGRAM("Instagram"),
    APPS("Mis Apps")
}

/**
 * Configuración global del launcher persistida localmente en DataStore.
 */
data class LauncherConfig(
    val darkTheme: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val onboardingStep: Int = 1,
    val emergencyNumber: String = "112",
    val hasPinConfigured: Boolean = false,
    val visibleButtons: Set<HomeActionId> = HomeActionId.entries.toSet(),
    val buttonOrder: List<HomeActionId> = HomeActionId.entries,
    val simpleWhatsAppEnabled: Boolean = true,
    val allowGroupReplyByVoice: Boolean = false,
    val customInCallUiEnabled: Boolean = true,
    val caregiverSmsReportEnabled: Boolean = true,
    val caregiverSmsTargetPhone: String = "",
    val lastCaregiverReportEpochDay: Long = 0L,
    val portalBaseUrl: String = "https://cuidador.patunet.eu",
    val portalApiKey: String = "",
    val portalDeviceId: String = "mama",
    val portalConfigRevision: Long = 0L,
    val useHomelabWhatsAppBridge: Boolean = false
)
