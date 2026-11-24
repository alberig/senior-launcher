package com.seniorlauncher.ui.calendar

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.seniorlauncher.domain.CalendarReader
import com.seniorlauncher.domain.UpcomingCalendarEvent
import com.seniorlauncher.ui.components.SeniorWideButton
import com.seniorlauncher.ui.components.TopBackBar
import com.seniorlauncher.ui.theme.LocalSeniorColors
import com.seniorlauncher.ui.theme.SeniorPalette
import com.seniorlauncher.util.vibrateSoftly

/**
 * Pantalla sencilla de citas y agenda para personas mayores.
 * Mantiene el mismo lenguaje visual (botones grandes, tipografía legible, alto contraste,
 * barra superior Atrás / Inicio) sin enviar al usuario a la app compleja del sistema.
 */
@Composable
fun CalendarEventsScreen(
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val extraColors = LocalSeniorColors.current
    val fontScale = LocalDensity.current.fontScale

    var hasCalendarPerm by remember {
        mutableStateOf(CalendarReader.hasCalendarPermission(context))
    }
    var events by remember {
        mutableStateOf<List<UpcomingCalendarEvent>>(emptyList())
    }
    var isLoading by remember { mutableStateOf(true) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCalendarPerm = granted
        refreshTrigger++
    }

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

    LaunchedEffect(refreshTrigger, hasCalendarPerm) {
        if (hasCalendarPerm) {
            isLoading = true
            events = CalendarReader.getTodayAndTomorrowEvents(
                context = context,
                nowMillis = System.currentTimeMillis(),
                limit = 20
            )
            isLoading = false
        } else {
            isLoading = false
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(16.dp)
        ) {
            TopBackBar(
                label = "Atrás / Inicio",
                onBackClick = onBack
            )

            Text(
                text = "Tus Citas",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = if (fontScale > 1.5f) 26.sp else 32.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = extraColors.accentText,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            when {
                !hasCalendarPerm -> {
                    CalendarNoPermissionContent(
                        fontScale = fontScale,
                        onRequestPermission = {
                            context.vibrateSoftly()
                            calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                        }
                    )
                }

                isLoading -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Buscando tus citas...",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = if (fontScale > 1.5f) 20.sp else 24.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                events.isEmpty() -> {
                    CalendarEmptyContent(fontScale = fontScale)
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(events, key = { it.id }) { event ->
                            CalendarEventItemCard(
                                event = event,
                                fontScale = fontScale
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarEventItemCard(
    event: UpcomingCalendarEvent,
    fontScale: Float
) {
    val extraColors = LocalSeniorColors.current
    val cardBg = if (extraColors.isDark) {
        Color(0xFF1E242B)
    } else {
        Color(0xFFFFFDF5)
    }

    val dayHeaderColor = if (event.isTomorrow) {
        SeniorPalette.HelpBlue
    } else {
        SeniorPalette.CallGreen
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(2.5.dp, extraColors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Cabecera: Etiqueta de Hoy / Mañana destacada
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = dayHeaderColor,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (event.isTomorrow) "MAÑANA" else "HOY",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Black,
                            fontSize = if (fontScale > 1.5f) 15.sp else 18.sp
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            // Título de la cita
            Text(
                text = event.title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = if (fontScale > 1.5f) 22.sp else 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = if (fontScale > 1.5f) 28.sp else 34.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            // Hora / Todo el día
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    tint = extraColors.accentText
                )
                Text(
                    text = event.formattedText,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = if (fontScale > 1.5f) 18.sp else 22.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Lugar (si existe)
            if (event.location.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                        tint = SeniorPalette.EmergencyRed
                    )
                    Text(
                        text = event.location,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = if (fontScale > 1.5f) 18.sp else 22.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Descripción o notas adicionales (si existen)
            if (event.description.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Notes,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                        tint = extraColors.accentText
                    )
                    Text(
                        text = event.description,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = if (fontScale > 1.5f) 16.sp else 20.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarEmptyContent(fontScale: Float) {
    val extraColors = LocalSeniorColors.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 40.dp, start = 16.dp, end = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = Icons.Default.CalendarMonth,
            contentDescription = null,
            modifier = Modifier.size(72.dp),
            tint = extraColors.accentText
        )
        Text(
            text = "No tienes citas ni eventos previstos para hoy ni para mañana.",
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = if (fontScale > 1.5f) 20.sp else 24.sp,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun CalendarNoPermissionContent(
    fontScale: Float,
    onRequestPermission: () -> Unit
) {
    val extraColors = LocalSeniorColors.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = extraColors.accentText
        )
        Text(
            text = "Para poder ver tus citas, necesitamos permiso para leer tu calendario.",
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = if (fontScale > 1.5f) 20.sp else 24.sp,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )

        SeniorWideButton(
            text = "Permitir ver citas",
            icon = Icons.Default.Event,
            containerColor = SeniorPalette.CallGreen,
            contentColor = Color.White,
            onClick = onRequestPermission,
            minHeight = 72.dp
        )
    }
}
