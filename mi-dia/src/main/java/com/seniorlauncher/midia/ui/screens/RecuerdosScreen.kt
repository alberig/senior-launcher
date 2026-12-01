package com.seniorlauncher.midia.ui.screens

import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PhotoSizeSelectActual
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.seniorlauncher.midia.data.model.MemoryItem
import com.seniorlauncher.midia.data.model.MiDiaConfig
import com.seniorlauncher.midia.ui.theme.LocalMiDiaColors
import com.seniorlauncher.midia.ui.theme.MiDiaPalette

@Composable
fun RecuerdosScreen(
    memories: List<MemoryItem>,
    favoriteIds: Set<String>,
    config: MiDiaConfig,
    errorMessage: String?,
    onToggleFavorite: (MemoryItem) -> Unit,
    onOpenPhotoFrame: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val extra = LocalMiDiaColors.current

    if (memories.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.PhotoLibrary,
                contentDescription = null,
                tint = MiDiaPalette.AmberPrimary,
                modifier = Modifier.size(72.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Recuerdos de hoy",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = errorMessage
                    ?: "Aún no está conectada la galería de Immich. El cuidador puede añadir la dirección de Immich, la API Key y los tags (por ejemplo: mama, recuerdos) en Ajustes.",
                style = MaterialTheme.typography.bodyLarge,
                color = extra.secondaryText,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier.height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Abrir ajustes del cuidador", style = MaterialTheme.typography.labelLarge)
            }
        }
        return
    }

    var currentIndex by rememberSaveable { mutableIntStateOf(0) }
    val safeIndex = currentIndex.coerceIn(0, memories.lastIndex)
    val item = memories[safeIndex]
    val isFav = favoriteIds.contains(item.id)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Cabecera con contador y botón Marco de Fotos
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Recuerdos de hoy",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Foto ${safeIndex + 1} de ${memories.size}",
                    style = MaterialTheme.typography.titleMedium,
                    color = extra.secondaryText
                )
            }
            OutlinedButton(
                onClick = onOpenPhotoFrame,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(2.dp, MiDiaPalette.AmberPrimary)
            ) {
                Icon(Icons.Default.PhotoSizeSelectActual, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Marco")
            }
        }

        // Insignia "Tal día como hoy"
        if (item.isOnThisDay && item.yearsAgo != null) {
            Surface(
                color = MiDiaPalette.AmberPrimary,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "✨ Tal día como hoy hace ${item.yearsAgo} ${if (item.yearsAgo == 1) "año" else "años"}",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }

        // Tarjeta multimedia (Foto o Vídeo de Immich)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = extra.cardBg),
            border = BorderStroke(2.dp, extra.cardBorder)
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .background(Color.Black)
                        .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                ) {
                    if (item.isVideo) {
                        ImmichVideoPlayer(
                            videoUrl = item.mediaUrl,
                            apiKey = config.immichApiKey.trim(),
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(item.mediaUrl)
                                .addHeader("x-api-key", config.immichApiKey.trim())
                                .crossfade(true)
                                .build(),
                            contentDescription = item.dateLabel,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    if (item.isVideo) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Videocam,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Vídeo", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }

                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = item.dateLabel,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (item.locationLabel.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "📍 ${item.locationLabel}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = extra.secondaryText
                        )
                    }
                    if (item.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        }

        // Botón "Me encanta"
        Button(
            onClick = { onToggleFavorite(item) },
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isFav) MiDiaPalette.RoseNote else extra.cardBg,
                contentColor = if (isFav) Color.White else MiDiaPalette.RoseNote
            ),
            border = BorderStroke(2.dp, MiDiaPalette.RoseNote)
        ) {
            Icon(
                imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = null,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (isFav) "¡Te encanta este recuerdo!" else "Me encanta ❤️",
                style = MaterialTheme.typography.titleMedium
            )
        }

        // Botones gigantes Anterior / Siguiente
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = {
                    currentIndex = if (safeIndex > 0) safeIndex - 1 else memories.lastIndex
                },
                modifier = Modifier
                    .weight(1f)
                    .height(68.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MiDiaPalette.DadBlue,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(26.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Anterior", style = MaterialTheme.typography.labelLarge)
            }
            Button(
                onClick = {
                    currentIndex = if (safeIndex < memories.lastIndex) safeIndex + 1 else 0
                },
                modifier = Modifier
                    .weight(1f)
                    .height(68.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MiDiaPalette.MomGreen,
                    contentColor = Color.White
                )
            ) {
                Text("Siguiente", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(26.dp))
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun ImmichVideoPlayer(
    videoUrl: String,
    apiKey: String,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = true,
    useController: Boolean = true
) {
    val context = LocalContext.current

    val exoPlayer = remember(videoUrl, apiKey) {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(mapOf("x-api-key" to apiKey))
        val mediaSourceFactory = DefaultMediaSourceFactory(httpFactory)

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(videoUrl))
                prepare()
                playWhenReady = autoPlay
            }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                player = exoPlayer
                this.useController = useController
            }
        },
        update = { view ->
            view.player = exoPlayer
            view.useController = useController
        },
        modifier = modifier
    )
}
