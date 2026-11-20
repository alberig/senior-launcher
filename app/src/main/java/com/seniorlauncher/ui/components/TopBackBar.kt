package com.seniorlauncher.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.seniorlauncher.ui.theme.SeniorPalette

/**
 * Barra superior fija presente en todas las pantallas internas.
 * Permite volver al inicio con un botón gigante y sin ambigüedades.
 */
@Composable
fun TopBackBar(
    label: String = "Atrás / Inicio",
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SeniorWideButton(
        text = label,
        icon = Icons.AutoMirrored.Filled.ArrowBack,
        containerColor = SeniorPalette.HelpBlue,
        contentColor = Color.White,
        onClick = onBackClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        minHeight = 72.dp,
        accessibilityDescription = "Volver a la pantalla principal"
    )
}
