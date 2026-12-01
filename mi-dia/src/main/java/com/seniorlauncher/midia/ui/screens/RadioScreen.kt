package com.seniorlauncher.midia.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.seniorlauncher.midia.data.model.RadioStation
import com.seniorlauncher.midia.ui.theme.LocalMiDiaColors
import com.seniorlauncher.midia.ui.theme.MiDiaPalette

@Composable
fun RadioScreen(
    stations: List<RadioStation>,
    currentStation: RadioStation?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    errorMessage: String?,
    onToggleStation: (RadioStation) -> Unit,
    onStopRadio: () -> Unit
) {
    val extra = LocalMiDiaColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Radio,
                    contentDescription = null,
                    tint = MiDiaPalette.RadioPurple,
                    modifier = Modifier.size(36.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Radio y Música",
                    style = MaterialTheme.typography.headlineMedium
                )
            }
        }

        // Banner activo cuando suena o está cargando una emisora
        if (currentStation != null && (isPlaying || isBuffering)) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (extra.isDark) MiDiaPalette.DarkCard else MiDiaPalette.RadioPurpleSoft
                    ),
                    border = BorderStroke(3.dp, MiDiaPalette.RadioPurple)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isBuffering) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    color = MiDiaPalette.RadioPurple
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Radio,
                                    contentDescription = null,
                                    tint = MiDiaPalette.RadioPurple,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (isBuffering) "Sintonizando..." else "🔊 Escuchando ahora",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MiDiaPalette.RadioPurple,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = currentStation.name,
                                    style = MaterialTheme.typography.headlineSmall
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onStopRadio,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFB91C1C),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(30.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Apagar la radio", style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEE2E2))
                ) {
                    Text(
                        text = errorMessage,
                        color = Color(0xFF991B1B),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        items(stations, key = { it.id }) { station ->
            val active = currentStation?.id == station.id && (isPlaying || isBuffering)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (active) {
                        if (extra.isDark) Color(0xFF2E1065) else MiDiaPalette.RadioPurpleSoft
                    } else extra.cardBg
                ),
                border = BorderStroke(
                    width = if (active) 3.dp else 2.dp,
                    color = if (active) MiDiaPalette.RadioPurple else extra.cardBorder
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = station.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = station.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = extra.secondaryText
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = { onToggleStation(station) },
                        modifier = Modifier.height(58.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (active) Color(0xFFB91C1C) else MiDiaPalette.RadioPurple,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = if (active) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (active) "Parar" else "Oír")
                    }
                }
            }
        }
    }
}
