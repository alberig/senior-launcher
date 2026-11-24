package com.seniorlauncher.data.model

import kotlinx.serialization.Serializable

/**
 * Representa un contacto favorito configurado para la persona mayor.
 * Puede ser también marcado como destinatario de SMS en caso de emergencia SOS.
 */
@Serializable
data class SeniorContact(
    val id: String,
    val name: String,
    val phone: String,
    val photoPath: String? = null,
    val isSosRecipient: Boolean = false
)

/**
 * Validador y normalizador de contactos favoritos.
 * Se mantiene como objeto puro Kotlin para facilitar pruebas unitarias.
 */
object ContactValidator {
    const val MAX_FAVORITE_CONTACTS = 8
    const val MAX_SECONDARY_CONTACTS = 50
    private const val MIN_PHONE_DIGITS = 3

    /**
     * Limpia caracteres visuales de un número de teléfono conservando el '+' inicial y dígitos.
     */
    fun normalizePhone(rawPhone: String): String {
        val trimmed = rawPhone.trim()
        if (trimmed.isEmpty()) return ""
        val hasPlus = trimmed.startsWith("+")
        val digitsOnly = trimmed.filter { it.isDigit() }
        return if (hasPlus && digitsOnly.isNotEmpty()) "+$digitsOnly" else digitsOnly
    }

    /**
     * Valida que el nombre y teléfono sean correctos antes de guardar el contacto.
     * Devuelve null si es válido o un mensaje de error claro en español.
     */
    fun validate(name: String, rawPhone: String): String? {
        if (name.trim().isEmpty()) {
            return "Escribe el nombre de la persona."
        }
        val normalized = normalizePhone(rawPhone)
        val digitCount = normalized.count { it.isDigit() }
        if (digitCount < MIN_PHONE_DIGITS) {
            return "Escribe un número de teléfono válido."
        }
        return null
    }
}
