package com.seniorlauncher.midia.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

object MiDiaPalette {
    val CreamBackground = Color(0xFFFDFBF7)
    val WarmSurface = Color(0xFFFFFFFF)
    val WarmBorder = Color(0xFFE5DFD3)
    val InkPrimary = Color(0xFF1F1D1A)
    val InkSecondary = Color(0xFF524D44)

    val AmberPrimary = Color(0xFFD97706)
    val AmberSoft = Color(0xFFFEF3C7)
    val AmberDarkText = Color(0xFF92400E)

    val MomGreen = Color(0xFF15803D)
    val MomGreenSoft = Color(0xFFDCFCE7)
    val MomGreenDarkText = Color(0xFF14532D)

    val DadBlue = Color(0xFF1D4ED8)
    val DadBlueSoft = Color(0xFFDBEAFE)
    val DadBlueDarkText = Color(0xFF1E3A8A)

    val RoseNote = Color(0xFFBE185D)
    val RoseNoteSoft = Color(0xFFFCE7F3)
    val RoseNoteDarkText = Color(0xFF831843)

    val WeatherSky = Color(0xFF0369A1)
    val WeatherSkySoft = Color(0xFFE0F2FE)

    val GoldBirthday = Color(0xFFB45309)
    val GoldBirthdaySoft = Color(0xFFFEF9C3)

    val RadioPurple = Color(0xFF6D28D9)
    val RadioPurpleSoft = Color(0xFFEDE9FE)

    val DarkBg = Color(0xFF0B0B0D)
    val DarkCard = Color(0xFF18181C)
    val DarkBorder = Color(0xFF33333A)
    val DarkAccent = Color(0xFFFBBF24)
}

@Immutable
data class MiDiaExtraColors(
    val isDark: Boolean,
    val cardBg: Color,
    val cardBorder: Color,
    val secondaryText: Color
)

val LocalMiDiaColors = staticCompositionLocalOf {
    MiDiaExtraColors(
        isDark = false,
        cardBg = MiDiaPalette.WarmSurface,
        cardBorder = MiDiaPalette.WarmBorder,
        secondaryText = MiDiaPalette.InkSecondary
    )
}

private val LightColors = lightColorScheme(
    primary = MiDiaPalette.AmberPrimary,
    onPrimary = Color.White,
    secondary = MiDiaPalette.MomGreen,
    onSecondary = Color.White,
    background = MiDiaPalette.CreamBackground,
    onBackground = MiDiaPalette.InkPrimary,
    surface = MiDiaPalette.WarmSurface,
    onSurface = MiDiaPalette.InkPrimary
)

private val DarkColors = darkColorScheme(
    primary = MiDiaPalette.DarkAccent,
    onPrimary = Color.Black,
    secondary = Color(0xFF4ADE80),
    onSecondary = Color.Black,
    background = MiDiaPalette.DarkBg,
    onBackground = Color.White,
    surface = MiDiaPalette.DarkCard,
    onSurface = Color.White
)

private val MiDiaTypography = Typography(
    displaySmall = TextStyle(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold),
    headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 19.sp, lineHeight = 26.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
)

@Composable
fun MiDiaTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) DarkColors else LightColors
    val extra = if (darkTheme) {
        MiDiaExtraColors(
            isDark = true,
            cardBg = MiDiaPalette.DarkCard,
            cardBorder = MiDiaPalette.DarkBorder,
            secondaryText = Color(0xFFD4D4D8)
        )
    } else {
        MiDiaExtraColors(
            isDark = false,
            cardBg = MiDiaPalette.WarmSurface,
            cardBorder = MiDiaPalette.WarmBorder,
            secondaryText = MiDiaPalette.InkSecondary
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalMiDiaColors provides extra) {
        MaterialTheme(
            colorScheme = scheme,
            typography = MiDiaTypography,
            content = content
        )
    }
}
