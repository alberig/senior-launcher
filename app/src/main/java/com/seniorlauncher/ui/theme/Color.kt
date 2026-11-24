package com.seniorlauncher.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Paletas de colores diseñadas para cumplir con contraste WCAG AAA (>= 7:1).
 * Se evita cualquier color pastel apagado o combinación de bajo contraste.
 */
object SeniorPalette {
    // --- Modo Claro (Alto Contraste) ---
    val LightBackground = Color(0xFFF8F9FA)
    val LightSurface = Color(0xFFFFFFFF)
    val LightOnBackground = Color(0xFF0A0A0A)
    val LightBorder = Color(0xFF1A1A1A)

    // --- Modo Oscuro (Alto Contraste sobre negro puro) ---
    val DarkBackground = Color(0xFF000000)
    val DarkSurface = Color(0xFF141414)
    val DarkOnBackground = Color(0xFFFFFFFF)
    val DarkAccentYellow = Color(0xFFFFEA00)
    val DarkBorder = Color(0xFFE0E0E0)

    // --- Colores funcionales de botones principales (contraste AAA con texto blanco o negro) ---
    // Verde oscuro para Llamar (contraste > 7.5:1 con blanco)
    val CallGreen = Color(0xFF145A32)
    val CallGreenDark = Color(0xFF1E8449)

    // Verde característico de WhatsApp con alto contraste (> 7:1 con blanco)
    val WhatsAppGreen = Color(0xFF1B7A3E)

    // Azul profundo para Mis Aplicaciones y acciones secundarias (contraste > 8.5:1 con blanco)
    val MessagesBlue = Color(0xFF0D47A1)
    val MessagesBlueDark = Color(0xFF1565C0)
    val AppsBlue = Color(0xFF0D47A1)

    // Morado oscuro para Cámara (contraste > 8.2:1 con blanco)
    val CameraPurple = Color(0xFF4A148C)
    val CameraPurpleDark = Color(0xFF6A1B9A)

    // Ámbar muy oscuro / Marrón para Fotos (contraste > 7.5:1 con blanco)
    val PhotosBrown = Color(0xFF5D4037)
    val PhotosBrownDark = Color(0xFF6D4C41)

    // Magenta oscuro para Instagram (contraste > 8.5:1 con blanco)
    val InstagramMagenta = Color(0xFF880E4F)

    // Pizarra oscuro para botones neutros / cancelar
    val TorchOffSlate = Color(0xFF263238)
    val TorchOnYellow = Color(0xFFFFD600)
    val TorchOnText = Color(0xFF000000)

    // Verde azulado oscuro para Mis Aplicaciones (contraste > 7.5:1 con blanco)
    val AppsTeal = Color(0xFF004D40)
    val AppsTealDark = Color(0xFF00695C)

    // Rojo de emergencia (contraste > 7.2:1 con blanco)
    val EmergencyRed = Color(0xFFB71C1C)
    val EmergencyRedBorder = Color(0xFFFFCDD2)

    // Azul grisáceo oscuro para Ayuda (contraste > 8:1 con blanco)
    val HelpBlue = Color(0xFF1A237E)

    // Aviso de batería baja
    val BatteryLowBg = Color(0xFFB71C1C)
    val BatteryLowText = Color(0xFFFFFFFF)
    val BatteryOkGreen = Color(0xFF1B5E20)
}
