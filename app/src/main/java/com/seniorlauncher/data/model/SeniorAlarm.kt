package com.seniorlauncher.data.model

import kotlinx.serialization.Serializable

/**
 * Representa una alarma guardada y gestionada dentro de Senior Launcher.
 */
@Serializable
data class SeniorAlarm(
    val id: String,
    val hour: Int,
    val minute: Int,
    val isEnabled: Boolean = true,
    val label: String = "Alarma"
) {
    val formattedTime: String
        get() = "%02d:%02d".format(hour, minute)
}
