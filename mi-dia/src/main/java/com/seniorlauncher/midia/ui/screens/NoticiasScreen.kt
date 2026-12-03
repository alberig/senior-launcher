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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.seniorlauncher.midia.data.model.NewsHeadline
import com.seniorlauncher.midia.ui.theme.LocalMiDiaColors
import com.seniorlauncher.midia.ui.theme.MiDiaPalette

@Composable
fun NoticiasScreen(
    headlines: List<NewsHeadline>,
    isLoading: Boolean,
    isSpeaking: Boolean,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onRefresh: () -> Unit
) {
    val extra = LocalMiDiaColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Newspaper,
                        contentDescription = null,
                        tint = MiDiaPalette.DadBlue,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "El Mundo Hoy",
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
                OutlinedButton(
                    onClick = onRefresh,
                    modifier = Modifier.heightIn(min = 60.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Ver de nuevo")
                }
            }
        }

        if (headlines.isNotEmpty()) {
            item {
                Button(
                    onClick = {
                        if (isSpeaking) {
                            onStopSpeaking()
                        } else {
                            val combined = buildString {
                                append("Estos son los titulares principales de hoy. ")
                                headlines.forEachIndexed { i, h ->
                                    append("Noticia ${i + 1}: ${h.title}. ")
                                    if (h.summary.isNotBlank()) {
                                        append(h.summary).append(" ")
                                    }
                                }
                            }
                            onSpeakText(combined)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSpeaking) Color(0xFFB91C1C) else MiDiaPalette.DadBlue,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isSpeaking) "Parar lectura" else "Escuchar todas las noticias",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }

        if (isLoading && headlines.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        com.seniorlauncher.midia.domain.FriendlyMessages.NEWS_LOADING,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        } else if (headlines.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = extra.cardBg),
                    border = BorderStroke(2.dp, extra.cardBorder)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = com.seniorlauncher.midia.domain.FriendlyMessages.NEWS_UNAVAILABLE,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        } else {
            itemsIndexed(headlines, key = { _, item -> item.id }) { index, item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = extra.cardBg),
                    border = BorderStroke(2.dp, extra.cardBorder)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "${item.source} · ${item.publishedLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MiDiaPalette.DadBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${index + 1}. ${item.title}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (item.summary.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = item.summary,
                                style = MaterialTheme.typography.bodyLarge,
                                color = extra.secondaryText
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = {
                                val textToRead = if (item.summary.isNotBlank()) {
                                    "${item.title}. ${item.summary}"
                                } else {
                                    item.title
                                }
                                onSpeakText(textToRead)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(2.dp, MiDiaPalette.DadBlue)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Escuchar esta noticia", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}
