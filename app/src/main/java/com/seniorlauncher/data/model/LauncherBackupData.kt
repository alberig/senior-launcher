package com.seniorlauncher.data.model

import kotlinx.serialization.Serializable

/**
 * Modelo completo que agrupa todos los datos de configuración y contenido para Backup/Restore.
 */
@Serializable
data class LauncherBackupData(
    val version: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val darkTheme: Boolean = false,
    val onboardingCompleted: Boolean = true,
    val emergencyNumber: String = "112",
    val pinHash: String = "",
    val pinSalt: String = "",
    val visibleButtons: List<String> = emptyList(),
    val buttonOrder: List<String> = emptyList(),
    val allowedApps: List<String> = emptyList(),
    val simpleWhatsAppEnabled: Boolean = true,
    val allowGroupReplyByVoice: Boolean = false,
    val favoriteContacts: List<SeniorContact> = emptyList(),
    val otherContacts: List<SeniorContact> = emptyList(),
    val whatsAppMessages: List<StoredWhatsAppMessage> = emptyList(),
    val savedAlarms: List<SeniorAlarm> = emptyList(),
    val contactPhotosBase64: Map<String, String> = emptyMap()
)
