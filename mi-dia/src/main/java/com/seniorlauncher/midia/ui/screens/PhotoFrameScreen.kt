package com.seniorlauncher.midia.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.WindowManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.seniorlauncher.midia.data.model.GrandchildLocationType
import com.seniorlauncher.midia.data.model.GrandchildStatus
import com.seniorlauncher.midia.data.model.MemoryItem
import com.seniorlauncher.midia.data.model.MiDiaConfig
import com.seniorlauncher.midia.data.model.PeriodContext
import com.seniorlauncher.midia.data.model.WeatherSummary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Modo Marco de Fotos a pantalla completa (se puede activar automáticamente al enchufar el cargador).
 * Muestra un pase lento de recuerdos con la hora grande, el tiempo y dónde está su nieto.
 * Un solo toque en cualquier parte sale suavemente.
 */
@Composable
fun PhotoFrameScreen(
    memories: List<MemoryItem>,
    config: MiDiaConfig,
    period: PeriodContext,
    weather: WeatherSummary?,
    grandchildStatus: GrandchildStatus?,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Mantener pantalla encendida y permitir giro automático a horizontal en modo Marco de Fotos
    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    var currentTime by remember { mutableStateOf(formatNowClock()) }

    // Actualizar reloj cada 15 segundos
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = formatNowClock()
            delay(15_000L)
        }
    }

    // Pasar recuerdos automáticamente
    val intervalMs = (config.photoFrameIntervalSeconds.coerceIn(6, 120)) * 1000L
    LaunchedEffect(memories, intervalMs) {
        if (memories.size > 1) {
            while (true) {
                delay(intervalMs)
                currentIndex = (currentIndex + 1) % memories.size
            }
        }
    }

    val currentMemory = memories.getOrNull(currentIndex)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable { onExit() }
    ) {
        if (currentMemory != null) {
            if (currentMemory.isVideo) {
                ImmichVideoPlayer(
                    videoUrl = currentMemory.mediaUrl,
                    apiKey = config.immichApiKey.trim(),
                    modifier = Modifier.fillMaxSize(),
                    autoPlay = true,
                    useController = false
                )
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(currentMemory.mediaUrl)
                        .addHeader("x-api-key", config.immichApiKey.trim())
                        .crossfade(800)
                        .build(),
                    contentDescription = currentMemory.dateLabel,
                    contentScale = if (isLandscape) ContentScale.Fit else ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            // Fondo cálido si aún no hay fotos de Immich configuradas
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF1E293B), Color(0xFF0F172A))
                        )
                    )
            )
        }

        // Gradiente inferior para legibilidad perfecta del reloj y tarjetas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.72f),
                            Color.Black.copy(alpha = 0.90f)
                        )
                    )
                )
                .padding(horizontal = 24.dp, vertical = 28.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                        Text(
                            text = currentTime,
                            color = Color.White,
                            fontSize = 62.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = "${period.fullDateLabel} ${period.emoji}",
                            color = Color(0xFFE2E8F0),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (weather != null) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${weather.temperatureC}°",
                                color = Color(0xFFFDE68A),
                                fontSize = 44.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = weather.cityName,
                                color = Color(0xFFE2E8F0),
                                fontSize = 18.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                if (grandchildStatus != null && grandchildStatus.todayType != GrandchildLocationType.NOT_CONFIGURED) {
                    Surface(
                        color = Color.White.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = "🧒 ${grandchildStatus.todayTitle}",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                if (currentMemory != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = buildString {
                            append(currentMemory.dateLabel)
                            if (currentMemory.locationLabel.isNotBlank()) {
                                append(" · ").append(currentMemory.locationLabel)
                            }
                        },
                        color = Color(0xFFCBD5E1),
                        fontSize = 17.sp
                    )
                }

                Text(
                    text = "Toca la pantalla para volver a Mi Día",
                    color = Color(0xFF94A3B8),
                    fontSize = 14.sp
                )
            }
        }
    }
}

private fun formatNowClock(): String {
    return SimpleDateFormat("HH:mm", Locale("es", "ES")).format(Date())
}
