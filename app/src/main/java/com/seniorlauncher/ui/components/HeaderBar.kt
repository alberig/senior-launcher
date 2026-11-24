package com.seniorlauncher.ui.components

import android.Manifest
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Battery0Bar
import androidx.compose.material.icons.filled.Battery2Bar
import androidx.compose.material.icons.filled.Battery4Bar
import androidx.compose.material.icons.filled.Battery6Bar
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.seniorlauncher.domain.BatteryStatus
import com.seniorlauncher.domain.CalendarReader
import com.seniorlauncher.domain.UpcomingCalendarEvent
import com.seniorlauncher.ui.theme.LocalSeniorColors
import com.seniorlauncher.ui.theme.SeniorPalette
import com.seniorlauncher.util.vibrateSoftly
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Cabecera principal con:
 * 1. Reloj grande y batería destacada con porcentaje.
 * 2. Fecha completa en español y botón rápido de Alarma.
 * 3. Recuadro de agenda debajo con las citas de Hoy y Mañana en letra grande.
 */
@Composable
fun HeaderBar(
    batteryStatus: BatteryStatus,
    onOpenAlarm: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val extraColors = LocalSeniorColors.current
    val fontScale = LocalDensity.current.fontScale
    var now by remember { mutableStateOf(Date()) }

    var hasCalendarPerm by remember {
        mutableStateOf(CalendarReader.hasCalendarPermission(context))
    }
    var upcomingEvents by remember {
        mutableStateOf<List<UpcomingCalendarEvent>>(emptyList())
    }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCalendarPerm = granted
        refreshTrigger++
    }

    // Recargar eventos al volver a la pantalla principal (ON_RESUME) y pedir sync al sistema
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCalendarPerm = CalendarReader.hasCalendarPermission(context)
                if (hasCalendarPerm) {
                    CalendarReader.requestImmediateCalendarSync()
                }
                refreshTrigger++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Escuchar en tiempo real cualquier cambio en la base de datos de Calendario del teléfono
    DisposableEffect(hasCalendarPerm) {
        if (!hasCalendarPerm) return@DisposableEffect onDispose { }
        val contentObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                refreshTrigger++
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(
                CalendarContract.CONTENT_URI,
                true,
                contentObserver
            )
        }
        onDispose {
            runCatching { context.contentResolver.unregisterContentObserver(contentObserver) }
        }
    }

    // Actualiza reloj y agenda periódicamente
    LaunchedEffect(refreshTrigger, hasCalendarPerm) {
        while (true) {
            now = Date()
            if (hasCalendarPerm) {
                upcomingEvents = CalendarReader.getTodayAndTomorrowEvents(context, now.time)
            }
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
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Fila 1: Reloj grande a la izquierda + Batería grande con % a la derecha
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = if (fontScale > 1.5f) 38.sp else 46.sp
                ),
                color = extraColors.accentText,
                maxLines = 1
            )

            Surface(
                color = batteryContainerColor,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.5.dp, extraColors.border),
                modifier = Modifier.semantics {
                    contentDescription = batteryDescription
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = batteryIcon,
                        contentDescription = null,
                        modifier = Modifier.size(38.dp),
                        tint = batteryContentColor
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "$batteryPercent%",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = if (fontScale > 1.5f) 21.sp else 26.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = batteryContentColor,
                        maxLines = 1
                    )
                }
            }
        }

        // Fila 2: Fecha completa a la izquierda + Botón de Alarma a la derecha
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = dateText,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = if (fontScale > 1.5f) 18.sp else 22.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = {
                    context.vibrateSoftly()
                    onOpenAlarm()
                },
                modifier = Modifier
                    .heightIn(min = 68.dp)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Poner o configurar una alarma"
                    },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SeniorPalette.HelpBlue,
                    contentColor = Color.White
                ),
                border = BorderStroke(2.dp, extraColors.border),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Alarm,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                    tint = Color.White
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Alarma",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = if (fontScale > 1.5f) 17.sp else 20.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White,
                    maxLines = 1
                )
            }
        }

        if (isLowBattery) {
            Text(
                text = "Batería baja: conecta el cargador",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = if (fontScale > 1.5f) 18.sp else 21.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = SeniorPalette.BatteryLowBg
            )
        }

        // Fila 3: Recuadro de Agenda para Hoy y Mañana con letras grandes y alto contraste
        AgendaBanner(
            hasPermission = hasCalendarPerm,
            events = upcomingEvents,
            fontScale = fontScale,
            onRequestPermission = {
                context.vibrateSoftly()
                calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
            },
            onOpenCalendar = {
                context.vibrateSoftly()
                CalendarReader.requestImmediateCalendarSync()
                refreshTrigger++
                onOpenCalendar()
            }
        )
    }
}

@Composable
private fun AgendaBanner(
    hasPermission: Boolean,
    events: List<UpcomingCalendarEvent>,
    fontScale: Float,
    onRequestPermission: () -> Unit,
    onOpenCalendar: () -> Unit
) {
    val extraColors = LocalSeniorColors.current
    val bannerBg = if (extraColors.isDark) {
        Color(0xFF141414) // Fondo oscuro neutro para garantizar contraste superior a 10:1 con texto blanco/amarillo
    } else {
        Color(0xFFFFF8E1) // Fondo crema cálido de alto contraste con texto negro
    }

    val textSize = if (fontScale > 1.5f) 18.sp else 22.sp

    Surface(
        color = bannerBg,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(2.5.dp, extraColors.border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                if (!hasPermission) {
                    onRequestPermission()
                } else {
                    onOpenCalendar()
                }
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Event,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = extraColors.accentText
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                when {
                    !hasPermission -> {
                        Text(
                            text = "Toca aquí para ver tus citas de hoy y mañana",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = textSize,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    events.isEmpty() -> {
                        Text(
                            text = "Sin citas para hoy ni mañana",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = textSize,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    else -> {
                        events.forEach { ev ->
                            Text(
                                text = ev.formattedText,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = textSize,
                                    lineHeight = textSize * 1.18f,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
