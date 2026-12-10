package com.seniorlauncher.ui.whatsapp

import android.media.MediaPlayer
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.seniorlauncher.domain.HomelabMediaType
import com.seniorlauncher.domain.HomelabWhatsAppChat
import com.seniorlauncher.domain.HomelabWhatsAppMessage
import com.seniorlauncher.domain.RemotePortalClient
import com.seniorlauncher.domain.SeniorTtsHelper
import com.seniorlauncher.ui.theme.SeniorPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Pantalla de Mensajes conectada al Puente WhatsApp del Homelab.
 * Cumple Zero-Admin UI: cero botones hacia el WhatsApp oficial, cero llamadas grupales,
 * texto pausado con TTS, fotos en grande y reproducción directa de notas de voz.
 */
@Composable
fun HomelabWhatsAppScreen(
    portalBaseUrl: String,
    portalApiKey: String,
    ttsHelper: SeniorTtsHelper,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var chats by remember { mutableStateOf<List<HomelabWhatsAppChat>>(emptyList()) }
    var selectedChat by remember { mutableStateOf<HomelabWhatsAppChat?>(null) }
    var messages by remember { mutableStateOf<List<HomelabWhatsAppMessage>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var playingAudioId by remember { mutableStateOf<String?>(null) }
    val mediaPlayer = remember { MediaPlayer() }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
                mediaPlayer.release()
            }
            ttsHelper.stop()
        }
    }

    LaunchedEffect(portalBaseUrl, portalApiKey) {
        isLoading = true
        chats = RemotePortalClient.fetchWhatsAppChats(portalBaseUrl, portalApiKey)
        isLoading = false
    }

    LaunchedEffect(selectedChat) {
        val chat = selectedChat ?: return@LaunchedEffect
        isLoading = true
        messages = RemotePortalClient.fetchChatMessages(portalBaseUrl, portalApiKey, chat.id)
        isLoading = false
    }

    fun playAudioMessage(msg: HomelabWhatsAppMessage) {
        val url = msg.mediaUrl ?: return
        if (playingAudioId == msg.id) {
            runCatching { mediaPlayer.stop() }
            playingAudioId = null
            return
        }
        ttsHelper.stop()
        scope.launch {
            val started = withContext(Dispatchers.IO) {
                runCatching {
                    mediaPlayer.reset()
                    mediaPlayer.setDataSource(
                        context,
                        android.net.Uri.parse(url),
                        mapOf("X-API-Key" to portalApiKey)
                    )
                    mediaPlayer.prepare()
                    mediaPlayer.start()
                    true
                }.getOrDefault(false)
            }
            if (started) {
                playingAudioId = msg.id
                mediaPlayer.setOnCompletionListener { playingAudioId = null }
            } else {
                playingAudioId = null
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Button(
                onClick = {
                    if (selectedChat != null) {
                        selectedChat = null
                    } else {
                        onBack()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SeniorPalette.MessagesBlue,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (selectedChat != null) "Volver a Mensajes" else "Volver a Inicio",
                    style = MaterialTheme.typography.titleLarge
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            val activeChat = selectedChat
            if (activeChat == null) {
                Text(
                    text = "Mensajes de tu familia",
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (!isLoading && chats.isEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "Ahora mismo no hay mensajes nuevos. Prueba un poco más tarde.",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(chats, key = { it.id }) { chat ->
                            Button(
                                onClick = { selectedChat = chat },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 76.dp),
                                shape = RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                border = BorderStroke(2.dp, SeniorPalette.MessagesBlue)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                    Text(text = chat.name, style = MaterialTheme.typography.titleLarge)
                                    if (chat.lastMessagePreview.isNotBlank()) {
                                        Text(
                                            text = chat.lastMessagePreview,
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "Mensajes de ${activeChat.name}",
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (!isLoading && messages.isEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "Ahora mismo no se ven los mensajes. Prueba un poco más tarde.",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                if (msg.type == HomelabMediaType.IMAGE && msg.mediaUrl != null) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(msg.mediaUrl)
                                            .addHeader("X-API-Key", portalApiKey)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = "Foto enviada por ${msg.senderName}",
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp)
                                    )
                                }
                                if (msg.text.isNotBlank()) {
                                    Text(text = msg.text, style = MaterialTheme.typography.titleLarge)
                                    OutlinedButton(
                                        onClick = { ttsHelper.speak("${msg.senderName} dice: ${msg.text}") },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                                        shape = RoundedCornerShape(16.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Escuchar mensaje", style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                                if (msg.type == HomelabMediaType.AUDIO && msg.mediaUrl != null) {
                                    val isPlayingThis = playingAudioId == msg.id
                                    Button(
                                        onClick = { playAudioMessage(msg) },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isPlayingThis) SeniorPalette.EmergencyRed else SeniorPalette.CallGreen,
                                            contentColor = Color.White
                                        )
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = if (isPlayingThis) Icons.Default.Stop else Icons.Default.PlayArrow,
                                                contentDescription = null
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (isPlayingThis) "Parar audio" else "Escuchar audio",
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }
}
