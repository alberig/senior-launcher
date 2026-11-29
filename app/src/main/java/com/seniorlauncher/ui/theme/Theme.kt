package com.seniorlauncher.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Colores adicionales específicos del dominio Senior Launcher que complementan MaterialTheme.
 */
@Immutable
data class SeniorExtraColors(
    val isDark: Boolean,
    val border: Color,
    val accentText: Color,
    val surfaceElevated: Color,
    val emergencyRed: Color,
    val helpBlue: Color
)

val LocalSeniorColors = staticCompositionLocalOf {
    SeniorExtraColors(
        isDark = false,
        border = SeniorPalette.LightBorder,
        accentText = SeniorPalette.LightOnBackground,
        surfaceElevated = SeniorPalette.LightSurface,
        emergencyRed = SeniorPalette.EmergencyRed,
        helpBlue = SeniorPalette.HelpBlue
    )
}

private val LightHighContrastScheme = lightColorScheme(
    primary = SeniorPalette.MessagesBlue,
    onPrimary = Color.White,
    secondary = SeniorPalette.CallGreen,
    onSecondary = Color.White,
    background = SeniorPalette.LightBackground,
    onBackground = SeniorPalette.LightOnBackground,
    surface = SeniorPalette.LightSurface,
    onSurface = SeniorPalette.LightOnBackground,
    error = SeniorPalette.EmergencyRed,
    onError = Color.White
)

private val DarkHighContrastScheme = darkColorScheme(
    primary = SeniorPalette.DarkAccentYellow,
    onPrimary = Color.Black,
    secondary = SeniorPalette.CallGreenDark,
    onSecondary = Color.White,
    background = SeniorPalette.DarkBackground,
    onBackground = SeniorPalette.DarkOnBackground,
    surface = SeniorPalette.DarkSurface,
    onSurface = SeniorPalette.DarkOnBackground,
    error = SeniorPalette.EmergencyRed,
    onError = Color.White
)

/**
 * Tema principal de Inicio Fácil.
 * Permite alternar entre tema claro de alto contraste y tema oscuro sobre negro puro.
 */
@Composable
fun SeniorLauncherTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkHighContrastScheme else LightHighContrastScheme
    val extraColors = if (darkTheme) {
        SeniorExtraColors(
            isDark = true,
            border = SeniorPalette.DarkBorder,
            accentText = SeniorPalette.DarkAccentYellow,
            surfaceElevated = SeniorPalette.DarkSurface,
            emergencyRed = SeniorPalette.EmergencyRed,
            helpBlue = SeniorPalette.HelpBlue
        )
    } else {
        SeniorExtraColors(
            isDark = false,
            border = SeniorPalette.LightBorder,
            accentText = SeniorPalette.LightOnBackground,
            surfaceElevated = SeniorPalette.LightSurface,
            emergencyRed = SeniorPalette.EmergencyRed,
            helpBlue = SeniorPalette.HelpBlue
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                // Sincronizar iconos de la barra de estado con el tema de LA APP (no del sistema):
                // En tema claro (darkTheme = false): iconos oscuros (isAppearanceLightStatusBars = true).
                // En tema oscuro (darkTheme = true): iconos claros (isAppearanceLightStatusBars = false).
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalSeniorColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SeniorTypography,
            content = content
        )
    }
}

/**
 * Tema específico para el Modo Cuidador.
 * Utiliza tipografía estándar de MaterialTheme (tamaños normales para un adulto/cuidador)
 * en lugar de la tipografía gigante para personas mayores.
 */
@Composable
fun CaregiverTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkHighContrastScheme else LightHighContrastScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = androidx.compose.material3.Typography(),
        content = content
    )
}
