package com.seniorlauncher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Battery0Bar
import androidx.compose.material.icons.filled.Battery2Bar
import androidx.compose.material.icons.filled.Battery4Bar
import androidx.compose.material.icons.filled.Battery6Bar
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seniorlauncher.domain.BatteryStatus
import com.seniorlauncher.ui.theme.LocalSeniorColors
import com.seniorlauncher.ui.theme.SeniorPalette
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Cabecera principal con reloj grande, fecha completa en texto ("Viernes, 20 de noviembre")
 * y un indicador de batería grande y claro con el porcentaje restante.
 */
@Composable
fun HeaderBar(
    batteryStatus: BatteryStatus,
    modifier: Modifier = Modifier
) {
    val extraColors = LocalSeniorColors.current
    val fontScale = LocalDensity.current.fontScale
    var now by remember { mutableStateOf(Date()) }

    // Actualiza la hora y la fecha cada 15 segundos para mantener el reloj siempre al día
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(15_000L)
        }
    }

    val spanishLocale = remember { Locale.forLanguageTag("es-ES") }
    val timeFormatter = remember { SimpleDateFormat("HH:mm", spanishLocale) }
    val dateFormatter = remember { SimpleDateFormat("EEEE, d 'de' MMMM", spanishLocale) }

    val timeText = timeFormatter.format(now)
    val rawDate = dateFormatter.format(now)
    val dateText = rawDate.replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(spanishLocale) else it.toString()
    }

    val isLowBattery = batteryStatus.isLow
    val batteryPercent = batteryStatus.levelPercent
    val isCharging = batteryStatus.isCharging

    val batteryIcon = when {
        isCharging -> Icons.Default.BatteryChargingFull
        batteryPercent >= 90 -> Icons.Default.BatteryFull
        batteryPercent >= 65 -> Icons.Default.Battery6Bar
        batteryPercent >= 40 -> Icons.Default.Battery4Bar
        batteryPercent >= 20 -> Icons.Default.Battery2Bar
        else -> Icons.Default.Battery0Bar
    }

    val batteryContainerColor = if (isLowBattery) {
        SeniorPalette.BatteryLowBg
    } else {
        MaterialTheme.colorScheme.surface
    }
    val batteryContentColor = when {
        isLowBattery -> SeniorPalette.BatteryLowText
        isCharging -> SeniorPalette.BatteryOkGreen
        else -> MaterialTheme.colorScheme.onSurface
    }

    val batteryDescription = buildString {
        append("Batería al $batteryPercent por ciento")
        if (isCharging) append(", cargando")
        if (isLowBattery) append(", batería baja, conecta el cargador")
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = if (fontScale > 1.5f) 40.sp else 48.sp
                    ),
                    color = extraColors.accentText,
                    maxLines = 1
                )
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = if (fontScale > 1.5f) 19.sp else 23.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Tarjeta grande de batería con icono destacado y porcentaje
            Surface(
                color = batteryContainerColor,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(2.5.dp, extraColors.border),
                modifier = Modifier.semantics {
                    contentDescription = batteryDescription
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = batteryIcon,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                        tint = batteryContentColor
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "$batteryPercent%",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = if (fontScale > 1.5f) 22.sp else 28.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = batteryContentColor,
                        maxLines = 1
                    )
                }
            }
        }

        if (isLowBattery) {
            Text(
                text = "Batería baja: conecta el cargador",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = if (fontScale > 1.5f) 18.sp else 22.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = SeniorPalette.BatteryLowBg
            )
        }
    }
}
