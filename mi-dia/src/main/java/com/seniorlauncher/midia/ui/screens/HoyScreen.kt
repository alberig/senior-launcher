package com.seniorlauncher.midia.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PhotoSizeSelectActual
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.seniorlauncher.midia.data.model.CaregiverNote
import com.seniorlauncher.midia.data.model.GrandchildLocationType
import com.seniorlauncher.midia.data.model.GrandchildStatus
import com.seniorlauncher.midia.data.model.MedicationFrequency
import com.seniorlauncher.midia.data.model.MedicationItem
import com.seniorlauncher.midia.data.model.MiDiaConfig
import com.seniorlauncher.midia.data.model.UpcomingBirthday
import com.seniorlauncher.midia.data.model.WeatherIconType
import com.seniorlauncher.midia.data.model.WeatherSummary
import com.seniorlauncher.midia.domain.MedicationEngine
import com.seniorlauncher.midia.domain.TodayMedicationStatus
import com.seniorlauncher.midia.ui.MiDiaUiState
import com.seniorlauncher.midia.ui.theme.LocalMiDiaColors
import com.seniorlauncher.midia.ui.theme.MiDiaPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HoyScreen(
    uiState: MiDiaUiState,
    config: MiDiaConfig,
    lastNote: CaregiverNote?,
    todayMedications: List<TodayMedicationStatus>,
    isSpeaking: Boolean,
    isBrainDoneToday: Boolean,
    onSpeakDay: () -> Unit,
    onSpeakText: (String) -> Unit,
    onAcknowledgeNote: () -> Unit,
    onMarkMedicationTaken: (MedicationItem) -> Unit,
    onUndoMedicationTaken: (MedicationItem) -> Unit,
    onRevealProverb: () -> Unit,
    onOpenBrainGame: () -> Unit,
    onOpenMemories: () -> Unit,
    onOpenPhotoFrame: () -> Unit,
    onOpenCaregiverSettings: () -> Unit,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    val extra = LocalMiDiaColors.current
    val period = uiState.period

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Cabecera cálida con saludo, fecha y época (pulsación larga abre Ajustes Cuidador)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = {},
                        onLongClick = onOpenCaregiverSettings
                    ),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (extra.isDark) MiDiaPalette.DarkCard else MiDiaPalette.AmberSoft
                ),
                border = BorderStroke(
                    2.dp,
                    if (extra.isDark) MiDiaPalette.DarkAccent else MiDiaPalette.AmberPrimary
                )
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = period.greeting,
                            style = MaterialTheme.typography.displaySmall,
                            color = if (extra.isDark) MiDiaPalette.DarkAccent else MiDiaPalette.AmberDarkText,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = period.emoji,
                            fontSize = 36.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = period.fullDateLabel,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = period.specialPeriodTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (extra.isDark) Color.White else MiDiaPalette.AmberDarkText
                    )
                    Text(
                        text = period.specialPeriodDetail,
                        style = MaterialTheme.typography.bodyLarge,
                        color = extra.secondaryText
                    )
                }
            }
        }

        // 2. Botón gigante "Cuéntame el día" (Resumen hablado)
        item {
            Button(
                onClick = onSpeakDay,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSpeaking) Color(0xFFB91C1C) else MiDiaPalette.AmberPrimary,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = if (isSpeaking) "Parar lectura" else "Cuéntame el día",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White
                )
            }
        }

        // 3. Nota de la familia enviada desde Telegram (si existe)
        if (lastNote != null) {
            item {
                CaregiverNoteCard(
                    note = lastNote,
                    onSpeak = { onSpeakText("Mensaje de ${lastNote.author}: ${lastNote.text}") },
                    onAcknowledge = onAcknowledgeNote
                )
            }
        }

        // 3b. Recordatorio de pastillas de hoy (mañana, tarde/noche, semanales y quincenales)
        if (todayMedications.isNotEmpty()) {
            item {
                MedicationsReminderCard(
                    medications = todayMedications,
                    onMarkTaken = onMarkMedicationTaken,
                    onUndoTaken = onUndoMedicationTaken
                )
            }
        }

        // 4. ¿Dónde está Bruno hoy?
        uiState.grandchildStatus?.let { status ->
            item {
                GrandchildLocationCard(
                    childName = config.grandchildName.trim().ifEmpty { "Bruno" },
                    status = status
                )
            }
        }

        // 5. Cumpleaños de hoy y próximos
        if (uiState.upcomingBirthdays.isNotEmpty()) {
            item {
                BirthdaysCard(
                    birthdays = uiState.upcomingBirthdays,
                    onCallPhone = { phone ->
                        runCatching {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                            context.startActivity(intent)
                        }
                    }
                )
            }
        }

        // 6. El Tiempo en lenguaje humano
        uiState.weather?.let { weather ->
            item {
                WeatherHumanCard(weather = weather)
            }
        }

        // 6b. Tarjeta del Juego Mental Diario (sin prisas, adaptado a memoria y bradipsiquia)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (extra.isDark) MiDiaPalette.DarkCard
                    else if (isBrainDoneToday) MiDiaPalette.MomGreenSoft else Color(0xFFF0FDF4)
                ),
                border = BorderStroke(2.dp, MiDiaPalette.MomGreen)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isBrainDoneToday) Icons.Default.CheckCircle else Icons.Default.Psychology,
                            contentDescription = null,
                            tint = MiDiaPalette.MomGreen,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (isBrainDoneToday) "¡Mente entrenada hoy!" else "Juego mental de hoy",
                            style = MaterialTheme.typography.headlineSmall,
                            color = if (extra.isDark) Color(0xFF86EFAC) else MiDiaPalette.MomGreenDarkText
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isBrainDoneToday) {
                            "Ya has completado el ejercicio de hoy. Si te apetece, puedes jugar otra ronda nueva."
                        } else {
                            "4 ejercicios muy suaves y sin prisas para mantener la memoria despierta."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = extra.secondaryText
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onOpenBrainGame,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MiDiaPalette.MomGreen,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Default.Psychology, contentDescription = null)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (isBrainDoneToday) "Jugar otra ronda" else "Empezar juego de hoy",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        // 7. Tarjeta resumen de Recuerdos del Día + acceso a Marco de Fotos
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = extra.cardBg),
                border = BorderStroke(2.dp, extra.cardBorder)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            tint = MiDiaPalette.AmberPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Recuerdos de hoy",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    val firstMemory = uiState.memories.firstOrNull()
                    if (firstMemory != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(firstMemory.thumbnailUrl)
                                .addHeader("x-api-key", config.immichApiKey.trim())
                                .crossfade(true)
                                .build(),
                            contentDescription = firstMemory.dateLabel,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        if (firstMemory.caption.isNotBlank()) {
                            Text(
                                text = firstMemory.caption,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        Text(
                            text = "Hoy tienes ${uiState.memories.size} recuerdos preparados para ver.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = extra.secondaryText
                        )
                    } else {
                        Text(
                            text = uiState.memoriesError
                                ?: "Aquí verás cada día una selección de fotos y vídeos familiares.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = extra.secondaryText
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onOpenMemories,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MiDiaPalette.AmberPrimary,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Ver recuerdos de hoy", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOpenPhotoFrame,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(2.dp, MiDiaPalette.AmberPrimary)
                    ) {
                        Icon(
                            Icons.Default.PhotoSizeSelectActual,
                            contentDescription = null,
                            tint = if (extra.isDark) MiDiaPalette.DarkAccent else MiDiaPalette.AmberDarkText
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Modo Marco de Fotos",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (extra.isDark) MiDiaPalette.DarkAccent else MiDiaPalette.AmberDarkText
                        )
                    }
                }
            }
        }

        // 8. Refrán del día (entretenimiento suave)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = extra.cardBg),
                border = BorderStroke(2.dp, extra.cardBorder)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "💬 Refrán del día",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "\"${uiState.proverb.firstHalf} ${if (uiState.proverbRevealed) uiState.proverb.secondHalf else "..."}\"",
                        style = MaterialTheme.typography.titleLarge,
                        fontStyle = FontStyle.Italic
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    if (!uiState.proverbRevealed) {
                        Button(
                            onClick = onRevealProverb,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text("¿Cómo termina?", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Text(
                            text = uiState.proverb.meaning,
                            style = MaterialTheme.typography.bodyLarge,
                            color = extra.secondaryText
                        )
                    }
                }
            }
        }

        // 9. Botones de utilidad suaves al pie (Actualizar + Volver a Inicio Fácil)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Actualizar información de hoy", style = MaterialTheme.typography.labelLarge)
                }

                val launcherIntent = context.packageManager.getLaunchIntentForPackage("com.seniorlauncher")
                if (launcherIntent != null) {
                    OutlinedButton(
                        onClick = { runCatching { context.startActivity(launcherIntent) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.secondary)
                    ) {
                        Icon(Icons.Default.Home, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Volver a Inicio Fácil", style = MaterialTheme.typography.labelLarge)
                    }
                }

                Text(
                    text = "Cuidador: mantén pulsada la tarjeta de la fecha arriba para abrir Ajustes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.secondaryText,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun MedicationsReminderCard(
    medications: List<TodayMedicationStatus>,
    onMarkTaken: (MedicationItem) -> Unit,
    onUndoTaken: (MedicationItem) -> Unit
) {
    val extra = LocalMiDiaColors.current
    val pending = medications.filterNot { it.isTaken }
    val taken = medications.filter { it.isTaken }
    val allTaken = pending.isEmpty()

    val tealPrimary = Color(0xFF0F766E)
    val tealSoft = Color(0xFFF0FDFA)
    val tealDarkText = Color(0xFF134E4A)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (extra.isDark) MiDiaPalette.DarkCard
            else if (allTaken) MiDiaPalette.MomGreenSoft else tealSoft
        ),
        border = BorderStroke(
            width = if (allTaken) 2.dp else 2.5.dp,
            color = if (allTaken) MiDiaPalette.MomGreen else tealPrimary
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (allTaken) Icons.Default.CheckCircle else Icons.Default.Medication,
                    contentDescription = null,
                    tint = if (allTaken) MiDiaPalette.MomGreen else tealPrimary,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (allTaken) "Pastillas de hoy tomadas" else "Recordatorio de pastillas",
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (extra.isDark) {
                        if (allTaken) Color(0xFF86EFAC) else Color(0xFF5EEAD4)
                    } else {
                        if (allTaken) MiDiaPalette.MomGreenDarkText else tealDarkText
                    }
                )
            }

            if (pending.isNotEmpty()) {
                pending.forEach { medStatus ->
                    val med = medStatus.item
                    val specialBadge = when (med.frequency) {
                        MedicationFrequency.WEEKLY -> "⭐ Toca hoy · 1 vez por semana"
                        MedicationFrequency.BIWEEKLY -> "⭐ Toca hoy · Cada 15 días"
                        MedicationFrequency.DAILY -> null
                    }
                    Surface(
                        color = if (extra.isDark) Color(0xFF202026) else Color.White,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.5.dp, if (specialBadge != null) MiDiaPalette.AmberPrimary else extra.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${med.timeSlot.emoji} ${med.timeSlot.label}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (extra.isDark) Color(0xFF5EEAD4) else tealPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (specialBadge != null) {
                                Surface(
                                    color = if (extra.isDark) Color(0xFF78350F) else MiDiaPalette.AmberSoft,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = specialBadge,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (extra.isDark) MiDiaPalette.DarkAccent else MiDiaPalette.AmberDarkText,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Text(
                                text = med.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            if (med.instructions.isNotBlank()) {
                                Text(
                                    text = med.instructions,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = extra.secondaryText
                                )
                            }

                            Button(
                                onClick = { onMarkTaken(med) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(60.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MiDiaPalette.MomGreen,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(26.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Ya me las he tomado", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
            }

            if (taken.isNotEmpty()) {
                taken.forEach { medStatus ->
                    val rec = medStatus.takenRecord ?: return@forEach
                    val hour = MedicationEngine.formatTakenTime(rec.takenAtMillis)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "✅ ${medStatus.item.name} · $hour",
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (extra.isDark) Color(0xFF86EFAC) else MiDiaPalette.MomGreenDarkText,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { onUndoTaken(medStatus.item) }) {
                            Text("Deshacer", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CaregiverNoteCard(
    note: CaregiverNote,
    onSpeak: () -> Unit,
    onAcknowledge: () -> Unit
) {
    val extra = LocalMiDiaColors.current
    val timeLabel = SimpleDateFormat("d MMM · HH:mm", Locale("es", "ES")).format(Date(note.timestampMillis))

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (extra.isDark) MiDiaPalette.DarkCard else MiDiaPalette.RoseNoteSoft
        ),
        border = BorderStroke(2.dp, MiDiaPalette.RoseNote)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Mail,
                    contentDescription = null,
                    tint = MiDiaPalette.RoseNote,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Nota de ${note.author}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (extra.isDark) Color(0xFFF9A8D4) else MiDiaPalette.RoseNoteDarkText
                    )
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = extra.secondaryText
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = note.text,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onSpeak,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(2.dp, MiDiaPalette.RoseNote)
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = MiDiaPalette.RoseNote)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Escuchar", color = if (extra.isDark) Color.White else MiDiaPalette.RoseNoteDarkText)
                }
                Button(
                    onClick = onAcknowledge,
                    enabled = !note.acknowledged,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (note.acknowledged) Color(0xFF15803D) else MiDiaPalette.RoseNote,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = if (note.acknowledged) Icons.Default.CheckCircle else Icons.Default.ThumbUp,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (note.acknowledged) "Leído" else "¡Leído!")
                }
            }
        }
    }
}

@Composable
private fun GrandchildLocationCard(
    childName: String,
    status: GrandchildStatus
) {
    val extra = LocalMiDiaColors.current
    val (bg, border, titleColor) = when (status.todayType) {
        GrandchildLocationType.WITH_MOM -> Triple(
            if (extra.isDark) MiDiaPalette.DarkCard else MiDiaPalette.MomGreenSoft,
            MiDiaPalette.MomGreen,
            if (extra.isDark) Color(0xFF86EFAC) else MiDiaPalette.MomGreenDarkText
        )
        GrandchildLocationType.WITH_DAD -> Triple(
            if (extra.isDark) MiDiaPalette.DarkCard else MiDiaPalette.DadBlueSoft,
            MiDiaPalette.DadBlue,
            if (extra.isDark) Color(0xFF93C5FD) else MiDiaPalette.DadBlueDarkText
        )
        else -> Triple(
            extra.cardBg,
            extra.cardBorder,
            MaterialTheme.colorScheme.onSurface
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = bg),
        border = BorderStroke(2.dp, border)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            if (status.todayType != GrandchildLocationType.NOT_CONFIGURED) {
                Text(
                    text = "¿Dónde está $childName hoy?",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = extra.secondaryText
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.ChildCare,
                    contentDescription = null,
                    tint = border,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = status.todayTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = titleColor
                )
            }
            if (status.todaySubtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = status.todaySubtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = extra.secondaryText
                )
            }
            if (!status.tomorrowHint.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "📅 ${status.tomorrowHint}",
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor
                )
            }
        }
    }
}

@Composable
private fun BirthdaysCard(
    birthdays: List<UpcomingBirthday>,
    onCallPhone: (String) -> Unit
) {
    val extra = LocalMiDiaColors.current
    val hasToday = birthdays.any { it.daysUntil == 0 }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (extra.isDark) MiDiaPalette.DarkCard
            else if (hasToday) MiDiaPalette.GoldBirthdaySoft else extra.cardBg
        ),
        border = BorderStroke(2.dp, if (hasToday) MiDiaPalette.GoldBirthday else extra.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Cake,
                    contentDescription = null,
                    tint = MiDiaPalette.GoldBirthday,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (hasToday) "¡Cumpleaños hoy!" else "Próximos cumpleaños",
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (extra.isDark) MiDiaPalette.DarkAccent else MiDiaPalette.GoldBirthday
                )
            }

            birthdays.take(3).forEach { item ->
                val rel = item.birthday.relation.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                val ageText = item.turningAge?.let { " · Cumple $it años" } ?: ""
                val whenText = when (item.daysUntil) {
                    0 -> "🎉 ¡Hoy es su cumpleaños!$ageText"
                    1 -> "Mañana$ageText"
                    else -> "Dentro de ${item.daysUntil} días$ageText"
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${item.birthday.name}$rel",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = whenText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = extra.secondaryText
                    )
                    if (item.daysUntil == 0 && item.birthday.phoneNumber.isNotBlank()) {
                        Button(
                            onClick = { onCallPhone(item.birthday.phoneNumber) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MiDiaPalette.MomGreen,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Default.Call, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Llamar para felicitar", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherHumanCard(weather: WeatherSummary) {
    val extra = LocalMiDiaColors.current
    val weatherIcon = when (weather.iconType) {
        WeatherIconType.SUNNY -> Icons.Default.WbSunny
        else -> Icons.Default.Cloud
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (extra.isDark) MiDiaPalette.DarkCard else MiDiaPalette.WeatherSkySoft
        ),
        border = BorderStroke(2.dp, MiDiaPalette.WeatherSky)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = weatherIcon,
                        contentDescription = null,
                        tint = MiDiaPalette.WeatherSky,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "El tiempo en ${weather.cityName}",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "${weather.conditionLabel} · Mín ${weather.minTempC}° / Máx ${weather.maxTempC}°",
                            style = MaterialTheme.typography.bodyMedium,
                            color = extra.secondaryText
                        )
                    }
                }
                Text(
                    text = "${weather.temperatureC}°",
                    style = MaterialTheme.typography.displaySmall,
                    color = if (extra.isDark) Color(0xFF7DD3FC) else MiDiaPalette.WeatherSky,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = weather.adviceText,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
