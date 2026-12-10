package com.seniorlauncher.midia.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.unit.sp
import com.seniorlauncher.midia.ui.components.MiDiaTopBackBar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.seniorlauncher.midia.data.local.MiDiaConfigStore
import com.seniorlauncher.midia.data.model.FamilyBirthday
import com.seniorlauncher.midia.data.model.MedicationFrequency
import com.seniorlauncher.midia.data.model.MedicationIntakeRecord
import com.seniorlauncher.midia.data.model.MedicationItem
import com.seniorlauncher.midia.data.model.MedicationTimeSlot
import com.seniorlauncher.midia.data.model.MiDiaConfig
import com.seniorlauncher.midia.data.model.PersonalMemoryQuestion
import com.seniorlauncher.midia.domain.GrandchildCalendarService
import com.seniorlauncher.midia.domain.ImmichRepository
import com.seniorlauncher.midia.domain.MedicationEngine
import com.seniorlauncher.midia.domain.MiDiaUpdateManager
import com.seniorlauncher.midia.domain.TelegramNoteService
import com.seniorlauncher.midia.domain.WeatherService
import com.seniorlauncher.midia.ui.theme.LocalMiDiaColors
import com.seniorlauncher.midia.ui.theme.MiDiaPalette
import kotlinx.coroutines.launch

@Composable
fun CaregiverSettingsScreen(
    initialConfig: MiDiaConfig,
    configStore: MiDiaConfigStore,
    medicationHistory: List<MedicationIntakeRecord> = emptyList(),
    onSendMedHistoryTelegram: suspend (MiDiaConfig) -> Boolean = { false },
    onClearMedHistory: () -> Unit = {},
    onSave: (MiDiaConfig) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extra = LocalMiDiaColors.current

    var draft by remember(initialConfig) { mutableStateOf(initialConfig) }
    var immichTestResult by remember { mutableStateOf<String?>(null) }
    var calendarTestResult by remember { mutableStateOf<String?>(null) }
    var telegramTestResult by remember { mutableStateOf<String?>(null) }
    var otaStatusMessage by remember { mutableStateOf<String?>(null) }
    var isCheckingOta by remember { mutableStateOf(false) }

    // Buscador de ciudad
    var citySearchQuery by remember { mutableStateOf(initialConfig.cityName) }
    var cityResults by remember { mutableStateOf<List<WeatherService.CityCandidate>>(emptyList()) }

    // Nuevo cumpleaños
    var bName by remember { mutableStateOf("") }
    var bRelation by remember { mutableStateOf("") }
    var bDay by remember { mutableStateOf("") }
    var bMonth by remember { mutableStateOf("") }
    var bYear by remember { mutableStateOf("") }
    var bPhone by remember { mutableStateOf("") }

    // Nueva o editando pastilla / toma
    var editingMedId by remember { mutableStateOf<String?>(null) }
    var medName by remember { mutableStateOf("") }
    var medInstructions by remember { mutableStateOf("") }
    var medSlot by remember { mutableStateOf(MedicationTimeSlot.MORNING) }
    var medFreq by remember { mutableStateOf(MedicationFrequency.DAILY) }
    var medDayOfWeek by remember { mutableStateOf(1) } // 1=Lunes..7=Domingo
    var medStartsNextWeek by remember { mutableStateOf(false) }

    // Nueva pregunta personal para el juego mental
    var pqText by remember { mutableStateOf("") }
    var pqCorrect by remember { mutableStateOf("") }
    var pqWrong1 by remember { mutableStateOf("") }
    var pqWrong2 by remember { mutableStateOf("") }
    var pqHint by remember { mutableStateOf("") }

    // Importar JSON
    var importJsonText by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        MiDiaTopBackBar(
            label = "Volver a Mi Día",
            onBackClick = onBack
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ajustes del Cuidador",
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onSave(draft)
                            Toast.makeText(context, "Configuración guardada", Toast.LENGTH_SHORT).show()
                            onBack()
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MiDiaPalette.MomGreen)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Guardar", maxLines = 1, softWrap = false)
                    }
                }
            }

            // 1. Perfil, PIN y apariencia
            item {
                SettingsCard("👤 Perfil, PIN y Aspecto") {
                    OutlinedTextField(
                        value = draft.seniorName,
                        onValueChange = { draft = draft.copy(seniorName = it) },
                        label = { Text("Nombre de tu madre") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.caregiverPin,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(4)
                            draft = draft.copy(caregiverPin = digits)
                        },
                        label = { Text("PIN del Cuidador (4 dígitos)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tema oscuro de alto contraste",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = draft.darkTheme,
                            onCheckedChange = { draft = draft.copy(darkTheme = it) }
                        )
                    }
                }
            }

            // 1b. Pastillas y recordatorios (diarias, semanales, cada 15 días) con edición
            item {
                SettingsCard("💊 Pastillas y recordatorios") {
                    Text(
                        text = "Configura tomas diarias (mañana, mediodía, tarde/noche), semanales o cada 15 días. Pulsa ✏️ para editar una toma ya guardada.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = extra.secondaryText
                    )

                    draft.medications.forEach { med ->
                        val isBeingEdited = editingMedId == med.id
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isBeingEdited) "✏️ ${med.name}" else med.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isBeingEdited) MiDiaPalette.DadBlue else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = MedicationEngine.formatScheduleDescription(med) +
                                        if (med.instructions.isNotBlank()) " · ${med.instructions}" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = extra.secondaryText
                                )
                            }
                            IconButton(onClick = {
                                editingMedId = med.id
                                medName = med.name
                                medInstructions = med.instructions
                                medSlot = med.timeSlot
                                medFreq = med.frequency
                                medDayOfWeek = med.dayOfWeek
                                if (med.frequency == MedicationFrequency.BIWEEKLY && med.anchorEpochDay > 0L) {
                                    val thisWeekAnchor = MedicationEngine.computeBiweeklyAnchorEpochDay(
                                        dayOfWeekIso = med.dayOfWeek,
                                        startsNextWeek = false
                                    )
                                    medStartsNextWeek = Math.floorMod(med.anchorEpochDay - thisWeekAnchor, 14L) != 0L
                                } else {
                                    medStartsNextWeek = false
                                }
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Editar", tint = MiDiaPalette.DadBlue)
                            }
                            IconButton(onClick = {
                                if (editingMedId == med.id) {
                                    editingMedId = null
                                    medName = ""
                                    medInstructions = ""
                                }
                                draft = draft.copy(medications = draft.medications.filterNot { it.id == med.id })
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = Color(0xFFB91C1C))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (editingMedId != null) "✏️ Editando toma seleccionada:" else "Añadir nueva toma o pastilla:",
                        fontWeight = FontWeight.Bold,
                        color = if (editingMedId != null) MiDiaPalette.DadBlue else MaterialTheme.colorScheme.onSurface
                    )

                    OutlinedTextField(
                        value = medName,
                        onValueChange = { medName = it },
                        label = { Text("Nombre (ej. Vitamina D, Pastillas mañana)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = medInstructions,
                        onValueChange = { medInstructions = it },
                        label = { Text("Indicación opcional (ej. Con el desayuno)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Momento del día:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MedicationTimeSlot.entries.forEach { slot ->
                            val selected = medSlot == slot
                            val shortTitle = when (slot) {
                                MedicationTimeSlot.MORNING -> "Por la mañana"
                                MedicationTimeSlot.MIDDAY -> "Mediodía"
                                MedicationTimeSlot.EVENING -> "Tarde"
                            }
                            Button(
                                onClick = { medSlot = slot },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selected) MiDiaPalette.MomGreen else extra.cardBorder,
                                    contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(text = slot.emoji, fontSize = 20.sp)
                                    Text(
                                        text = shortTitle,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    Text("Frecuencia:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MedicationFrequency.entries.forEach { freq ->
                            val selected = medFreq == freq
                            val shortLabel = when (freq) {
                                MedicationFrequency.DAILY -> "Diaria"
                                MedicationFrequency.WEEKLY -> "Semanal"
                                MedicationFrequency.BIWEEKLY -> "Cada 15d"
                            }
                            Button(
                                onClick = { medFreq = freq },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selected) MiDiaPalette.DadBlue else extra.cardBorder,
                                    contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            ) {
                                Text(
                                    text = shortLabel,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    if (medFreq == MedicationFrequency.WEEKLY || medFreq == MedicationFrequency.BIWEEKLY) {
                        Text(
                            text = "Día de la semana (${MedicationEngine.dayOfWeekName(medDayOfWeek)}):",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            (1..7).forEach { isoDay ->
                                val selected = medDayOfWeek == isoDay
                                Button(
                                    onClick = { medDayOfWeek = isoDay },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(vertical = 8.dp, horizontal = 0.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (selected) MiDiaPalette.AmberPrimary else extra.cardBorder,
                                        contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                ) {
                                    Text(
                                        text = MedicationEngine.dayOfWeekShort(isoDay),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    if (medFreq == MedicationFrequency.BIWEEKLY) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { medStartsNextWeek = false },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (!medStartsNextWeek) MiDiaPalette.AmberPrimary else extra.cardBorder,
                                    contentColor = if (!medStartsNextWeek) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            ) { Text("Esta semana", fontSize = 14.sp, maxLines = 1, softWrap = false) }
                            Button(
                                onClick = { medStartsNextWeek = true },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (medStartsNextWeek) MiDiaPalette.AmberPrimary else extra.cardBorder,
                                    contentColor = if (medStartsNextWeek) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            ) { Text("Próxima sem.", fontSize = 14.sp, maxLines = 1, softWrap = false) }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (medName.isNotBlank()) {
                                    val anchor = if (medFreq == MedicationFrequency.BIWEEKLY) {
                                        MedicationEngine.computeBiweeklyAnchorEpochDay(
                                            dayOfWeekIso = medDayOfWeek,
                                            startsNextWeek = medStartsNextWeek
                                        )
                                    } else 0L

                                    val currentEditId = editingMedId
                                    if (currentEditId != null) {
                                        draft = draft.copy(
                                            medications = draft.medications.map { existing ->
                                                if (existing.id == currentEditId) {
                                                    existing.copy(
                                                        name = medName.trim(),
                                                        instructions = medInstructions.trim(),
                                                        timeSlot = medSlot,
                                                        frequency = medFreq,
                                                        dayOfWeek = medDayOfWeek,
                                                        anchorEpochDay = anchor
                                                    )
                                                } else existing
                                            }
                                        )
                                        editingMedId = null
                                        Toast.makeText(context, "Toma actualizada (pulsa Guardar arriba)", Toast.LENGTH_SHORT).show()
                                    } else {
                                        val newMed = MedicationItem(
                                            name = medName.trim(),
                                            instructions = medInstructions.trim(),
                                            timeSlot = medSlot,
                                            frequency = medFreq,
                                            dayOfWeek = medDayOfWeek,
                                            anchorEpochDay = anchor
                                        )
                                        draft = draft.copy(medications = draft.medications + newMed)
                                    }
                                    medName = ""
                                    medInstructions = ""
                                } else {
                                    Toast.makeText(context, "Escribe el nombre de la toma o pastilla", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (editingMedId != null) MiDiaPalette.DadBlue else MiDiaPalette.AmberPrimary,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(if (editingMedId != null) Icons.Default.Save else Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (editingMedId != null) "Aplicar cambios" else "Añadir pastilla", maxLines = 1)
                        }

                        if (editingMedId != null) {
                            OutlinedButton(
                                onClick = {
                                    editingMedId = null
                                    medName = ""
                                    medInstructions = ""
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Cancelar")
                            }
                        }
                    }
                }
            }

        // 1c. Histórico de tomas de pastillas para el cuidador
        item {
            SettingsCard("📋 Histórico de tomas de pastillas") {
                if (medicationHistory.isEmpty()) {
                    Text(
                        text = "Todavía no hay tomas registradas. Cuando tu madre pulse \"Ya me las he tomado\", aparecerá aquí el día y la hora exacta.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = extra.secondaryText
                    )
                } else {
                    medicationHistory.take(30).forEach { rec ->
                        Text(
                            text = "✅ ${MedicationEngine.formatRecordDay(rec.epochDay)} · ${MedicationEngine.formatTakenTime(rec.takenAtMillis)} — ${rec.medicationName} (${rec.timeSlotLabel})",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val sent = onSendMedHistoryTelegram(draft)
                                    Toast.makeText(
                                        context,
                                        if (sent) "Histórico enviado a Telegram" else "Configura Telegram primero",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Enviar a Telegram")
                        }
                        OutlinedButton(
                            onClick = {
                                onClearMedHistory()
                                Toast.makeText(context, "Histórico limpiado", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Limpiar", color = Color(0xFFB91C1C))
                        }
                    }
                }
            }
        }

        // 2. Immich (Recuerdos diarios)
        item {
            SettingsCard("🖼️ Immich (Recuerdos diarios)") {
                Text(
                    text = "Pon la URL de tu servidor Immich, una API Key con permiso de lectura y los tags que uses para seleccionar fotos/vídeos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.secondaryText
                )
                OutlinedTextField(
                    value = draft.immichBaseUrl,
                    onValueChange = { draft = draft.copy(immichBaseUrl = it) },
                    label = { Text("URL de Immich (ej. https://fotos.midominio.com)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.immichApiKey,
                    onValueChange = { draft = draft.copy(immichApiKey = it) },
                    label = { Text("API Key de Immich") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.immichTags,
                    onValueChange = { draft = draft.copy(immichTags = it) },
                    label = { Text("Tags separados por comas (ej. mama, recuerdos)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.immichAlbumId,
                    onValueChange = { draft = draft.copy(immichAlbumId = it) },
                    label = { Text("ID de Álbum (opcional, además o en vez de tags)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.dailyMemoriesCount.toString(),
                    onValueChange = { raw ->
                        raw.toIntOrNull()?.let { n ->
                            draft = draft.copy(dailyMemoriesCount = n.coerceIn(3, 25))
                        }
                    },
                    label = { Text("Recuerdos distintos cada día (3-25)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        immichTestResult = "Probando conexión..."
                        scope.launch {
                            immichTestResult = ImmichRepository.testConnection(draft)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Probar conexión con Immich")
                }
                immichTestResult?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodyMedium, color = MiDiaPalette.AmberDarkText)
                }
            }
        }

        // 3. Bruno-Sync / Calendario del nieto
        item {
            SettingsCard("🧒 ¿Dónde está Bruno hoy? (Bruno-Sync)") {
                Text(
                    text = "Conecta directamente con tu app Bruno-Sync (https://bruno.patunet.eu) usando una API Key de solo lectura.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.secondaryText
                )
                OutlinedTextField(
                    value = draft.grandchildName,
                    onValueChange = { draft = draft.copy(grandchildName = it) },
                    label = { Text("Nombre del nieto") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.brunoSyncBaseUrl,
                    onValueChange = { draft = draft.copy(brunoSyncBaseUrl = it) },
                    label = { Text("URL de Bruno-Sync") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.brunoSyncApiKey,
                    onValueChange = { draft = draft.copy(brunoSyncApiKey = it) },
                    label = { Text("API Key de Bruno-Sync (X-API-Key)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        calendarTestResult = "Consultando Bruno-Sync..."
                        scope.launch {
                            calendarTestResult = GrandchildCalendarService.testCalendar(context, draft)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Probar conexión ahora")
                }
                calendarTestResult?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodyMedium, color = MiDiaPalette.MomGreenDarkText)
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Alternativa opcional (solo si no usas Bruno-Sync):",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.secondaryText
                )
                OutlinedTextField(
                    value = draft.grandchildIcsUrl,
                    onValueChange = { draft = draft.copy(grandchildIcsUrl = it) },
                    label = { Text("Enlace privado iCal (.ics) opcional") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 4. Ciudad para el tiempo
        item {
            SettingsCard("🌤️ Ciudad para el tiempo") {
                Text(
                    text = "Actual: ${draft.cityName} (${String.format("%.2f", draft.latitude)}, ${String.format("%.2f", draft.longitude)})",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = citySearchQuery,
                        onValueChange = { citySearchQuery = it },
                        label = { Text("Buscar localidad") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                cityResults = WeatherService.searchCities(citySearchQuery)
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Buscar")
                    }
                }
                cityResults.forEach { candidate ->
                    OutlinedButton(
                        onClick = {
                            draft = draft.copy(
                                cityName = candidate.name,
                                latitude = candidate.latitude,
                                longitude = candidate.longitude
                            )
                            citySearchQuery = candidate.name
                            cityResults = emptyList()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(candidate.displayLabel)
                    }
                }
            }
        }

        // 5. Cumpleaños de la familia
        item {
            SettingsCard("🎂 Cumpleaños de la familia") {
                draft.birthdays.forEach { b ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${b.name} ${if (b.relation.isNotBlank()) "(${b.relation})" else ""}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${b.day}/${b.month}${b.birthYear?.let { "/$it" } ?: ""}${if (b.phoneNumber.isNotBlank()) " · ${b.phoneNumber}" else ""}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = extra.secondaryText
                            )
                        }
                        IconButton(onClick = {
                            draft = draft.copy(birthdays = draft.birthdays.filterNot { it.id == b.id })
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = Color(0xFFB91C1C))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text("Añadir cumpleaños:", fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = bName,
                    onValueChange = { bName = it },
                    label = { Text("Nombre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bRelation,
                    onValueChange = { bRelation = it },
                    label = { Text("Parentesco (ej. Nieto, Hija, Hermana)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bDay,
                        onValueChange = { bDay = it },
                        label = { Text("Día") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = bMonth,
                        onValueChange = { bMonth = it },
                        label = { Text("Mes") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = bYear,
                        onValueChange = { bYear = it },
                        label = { Text("Año (opc.)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                }
                OutlinedTextField(
                    value = bPhone,
                    onValueChange = { bPhone = it },
                    label = { Text("Teléfono para felicitar (opcional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        val d = bDay.toIntOrNull()
                        val m = bMonth.toIntOrNull()
                        if (bName.isNotBlank() && d != null && d in 1..31 && m != null && m in 1..12) {
                            val newB = FamilyBirthday(
                                name = bName.trim(),
                                relation = bRelation.trim(),
                                day = d,
                                month = m,
                                birthYear = bYear.toIntOrNull(),
                                phoneNumber = bPhone.trim()
                            )
                            draft = draft.copy(birthdays = draft.birthdays + newB)
                            bName = ""
                            bRelation = ""
                            bDay = ""
                            bMonth = ""
                            bYear = ""
                            bPhone = ""
                        } else {
                            Toast.makeText(context, "Rellena nombre, día (1-31) y mes (1-12)", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Añadir cumpleaños")
                }
            }
        }

        // 5b. Preguntas personales para el Juego Mental (memoria familiar)
        item {
            SettingsCard("💛 Preguntas personales para el juego") {
                Text(
                    text = "Añade recuerdos de su vida (boda, padres, abuelos, pueblos...). Además, los cumpleaños que pongas arriba se convierten automáticamente en preguntas del juego.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.secondaryText
                )

                draft.personalQuestions.forEach { pq ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pq.question,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "✅ ${pq.correctAnswer}  (otras: ${pq.wrongOption1}, ${pq.wrongOption2})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = extra.secondaryText
                            )
                        }
                        IconButton(onClick = {
                            draft = draft.copy(personalQuestions = draft.personalQuestions.filterNot { it.id == pq.id })
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = Color(0xFFB91C1C))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text("Ideas rápidas (toca para rellenar):", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { pqText = "¿En qué año te casaste?" },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                    ) { Text("Año boda", fontSize = 13.sp, maxLines = 1) }
                    OutlinedButton(
                        onClick = { pqText = "¿Cómo se llamaban tus abuelos?" },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                    ) { Text("Abuelos", fontSize = 13.sp, maxLines = 1) }
                    OutlinedButton(
                        onClick = { pqText = "¿En qué pueblo naciste?" },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                    ) { Text("Pueblo", fontSize = 13.sp, maxLines = 1) }
                }

                OutlinedTextField(
                    value = pqText,
                    onValueChange = { pqText = it },
                    label = { Text("Pregunta (ej. ¿En qué año te casaste?)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pqCorrect,
                    onValueChange = { pqCorrect = it },
                    label = { Text("Respuesta correcta") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pqWrong1,
                        onValueChange = { pqWrong1 = it },
                        label = { Text("Otra opción 1") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pqWrong2,
                        onValueChange = { pqWrong2 = it },
                        label = { Text("Otra opción 2") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = pqHint,
                    onValueChange = { pqHint = it },
                    label = { Text("Pista cariñosa (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (pqText.isNotBlank() && pqCorrect.isNotBlank() && pqWrong1.isNotBlank() && pqWrong2.isNotBlank()) {
                            val newPq = PersonalMemoryQuestion(
                                question = pqText.trim(),
                                correctAnswer = pqCorrect.trim(),
                                wrongOption1 = pqWrong1.trim(),
                                wrongOption2 = pqWrong2.trim(),
                                hint = pqHint.trim()
                            )
                            draft = draft.copy(personalQuestions = draft.personalQuestions + newPq)
                            pqText = ""
                            pqCorrect = ""
                            pqWrong1 = ""
                            pqWrong2 = ""
                            pqHint = ""
                        } else {
                            Toast.makeText(context, "Rellena pregunta, respuesta correcta y las 2 otras opciones", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Añadir pregunta personal")
                }
            }
        }

        // 6. Telegram (Notas y avisos)
        item {
            SettingsCard("💌 Notas desde Telegram y avisos ❤️") {
                Text(
                    text = "Envía un mensaje a tu bot (o /nota Hoy te llamo a las 5) y aparecerá en grande en su portada.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.secondaryText
                )
                OutlinedTextField(
                    value = draft.telegramBotToken,
                    onValueChange = { draft = draft.copy(telegramBotToken = it) },
                    label = { Text("Bot Token de Telegram") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.telegramChatId,
                    onValueChange = { draft = draft.copy(telegramChatId = it) },
                    label = { Text("Chat ID autorizado (tu ID de Telegram)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.caregiverDisplayName,
                    onValueChange = { draft = draft.copy(caregiverDisplayName = it) },
                    label = { Text("Firma de la nota (ej. Tu hija)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        telegramTestResult = "Buscando mensajes..."
                        scope.launch {
                            val note = TelegramNoteService.fetchLatestCaregiverNote(draft, configStore)
                            telegramTestResult = if (note != null) {
                                "Última nota recibida: \"${note.text}\""
                            } else {
                                "Sin notas nuevas pendientes (asegúrate de escribir un mensaje al bot)."
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Comprobar notas de Telegram ahora")
                }
                telegramTestResult?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MiDiaPalette.RoseNoteDarkText)
                }
            }
        }

        // 7. Noticias y Marco de Fotos
        item {
            SettingsCard("🌍 Noticias y 🖼️ Marco de Fotos") {
                OutlinedTextField(
                    value = draft.newsRssUrl,
                    onValueChange = { draft = draft.copy(newsRssUrl = it) },
                    label = { Text("Fuente de noticias RSS") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { draft = draft.copy(newsRssUrl = "https://www.20minutos.es/rss/") },
                        modifier = Modifier.weight(1f)
                    ) { Text("20minutos") }
                    OutlinedButton(
                        onClick = { draft = draft.copy(newsRssUrl = "https://feeds.elpais.com/mrss-s/pages/ep/site/elpais.com/portada") },
                        modifier = Modifier.weight(1f)
                    ) { Text("El País") }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Activar Marco de Fotos al enchufar el cargador",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = draft.autoPhotoFrameOnCharge,
                        onCheckedChange = { draft = draft.copy(autoPhotoFrameOnCharge = it) }
                    )
                }
                OutlinedTextField(
                    value = draft.photoFrameIntervalSeconds.toString(),
                    onValueChange = { raw ->
                        raw.toIntOrNull()?.let { s ->
                            draft = draft.copy(photoFrameIntervalSeconds = s.coerceIn(6, 120))
                        }
                    },
                    label = { Text("Segundos por foto en modo Marco (6-120)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 8b. Actualizaciones Remotas (OTA vía GitHub Releases)
        item {
            val currentVersion = remember { MiDiaUpdateManager.getAppVersionName(context) }
            val hasInstallPerm = MiDiaUpdateManager.canInstallPackages(context)
            var latestOtaVersion by remember { mutableStateOf<String?>(null) }
            var otaProgress by remember { mutableStateOf<Float?>(null) }
            var otaIsError by remember { mutableStateOf(false) }
            var otaIsSuccess by remember { mutableStateOf(false) }

            SettingsCard("🔄 Actualizaciones Remotas (OTA)") {
                Text(
                    text = "Versión instalada: v$currentVersion",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.secondaryText
                )
                Text(
                    text = "Versión más nueva: ${latestOtaVersion ?: "Sin comprobar"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (!hasInstallPerm) {
                    Text(
                        text = "⚠️ Falta activar el permiso de instalar aplicaciones desconocidas para que Mi Día se actualice a distancia.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MiDiaPalette.AmberDarkText
                    )
                    OutlinedButton(
                        onClick = { MiDiaUpdateManager.openInstallPermissionSettings(context) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Activar permiso de instalación OTA")
                    }
                } else {
                    Text(
                        text = "✅ Permiso de instalación OTA activado.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MiDiaPalette.MomGreenDarkText
                    )
                }

                if (isCheckingOta) {
                    val p = otaProgress
                    if (p != null) {
                        LinearProgressIndicator(
                            progress = { p },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                Button(
                    onClick = {
                        if (isCheckingOta) return@Button
                        if (!MiDiaUpdateManager.canInstallPackages(context)) {
                            otaStatusMessage = "❌ Activa primero el permiso de instalar aplicaciones desconocidas."
                            otaIsError = true
                            otaIsSuccess = false
                            MiDiaUpdateManager.openInstallPermissionSettings(context)
                            return@Button
                        }
                        isCheckingOta = true
                        otaProgress = null
                        otaIsError = false
                        otaIsSuccess = false
                        otaStatusMessage = "Buscando nueva versión en GitHub..."
                        scope.launch {
                            when (val res = MiDiaUpdateManager.checkForUpdate(context)) {
                                is MiDiaUpdateManager.CheckResult.UpdateAvailable -> {
                                    latestOtaVersion = res.info.tagName
                                    otaProgress = 0f
                                    otaStatusMessage = "Descargando ${res.info.tagName} (0%)..."
                                    val apk = MiDiaUpdateManager.downloadApk(
                                        context = context,
                                        downloadUrl = res.info.downloadUrl,
                                        onProgress = { pct ->
                                            otaProgress = pct / 100f
                                            otaStatusMessage = "Descargando ${res.info.tagName} ($pct%)..."
                                        }
                                    )
                                    if (apk != null) {
                                        otaProgress = 1f
                                        otaStatusMessage = "Abriendo instalador de Android..."
                                        val launched = MiDiaUpdateManager.installApk(context, apk)
                                        if (launched) {
                                            otaStatusMessage = "✅ Instalador abierto para ${res.info.tagName}. Confirma 'Actualizar' en pantalla."
                                            otaIsSuccess = true
                                        } else {
                                            otaStatusMessage = "❌ No se pudo abrir el instalador de Android."
                                            otaIsError = true
                                        }
                                    } else {
                                        otaStatusMessage = "❌ Error al descargar el archivo APK desde GitHub."
                                        otaIsError = true
                                    }
                                }
                                is MiDiaUpdateManager.CheckResult.UpToDate -> {
                                    latestOtaVersion = "v${res.currentVersion}"
                                    otaStatusMessage = "✅ Ya tienes la última versión instalada (v${res.currentVersion})."
                                    otaIsSuccess = true
                                }
                                is MiDiaUpdateManager.CheckResult.Error -> {
                                    otaStatusMessage = "❌ Error al comprobar actualización: ${res.message}"
                                    otaIsError = true
                                }
                            }
                            isCheckingOta = false
                        }
                    },
                    enabled = !isCheckingOta,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MiDiaPalette.DadBlue,
                        contentColor = Color.White
                    )
                ) {
                    Text(if (isCheckingOta) "Instalando / Comprobando..." else "Buscar e instalar actualización")
                }

                otaStatusMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = when {
                            otaIsError -> Color(0xFFB91C1C)
                            otaIsSuccess -> MiDiaPalette.MomGreenDarkText
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }

        // 8c. Portal Remoto del Cuidador (Homelab)
        item {
            var portalSyncMsg by remember { mutableStateOf<String?>(null) }
            SettingsCard("🌐 Portal Remoto del Cuidador (Homelab)") {
                Text(
                    text = "Conecta Mi Día a tu servidor Homelab para editar medicación, notas y ajustes desde el navegador sin tocar el móvil.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.secondaryText
                )
                OutlinedTextField(
                    value = draft.portalDeviceId,
                    onValueChange = { draft = draft.copy(portalDeviceId = it) },
                    label = { Text("ID de este teléfono (ej: mama, pruebas)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = draft.portalBaseUrl,
                    onValueChange = { draft = draft.copy(portalBaseUrl = it) },
                    label = { Text("URL del Portal (ej: https://cuidador.patunet.eu)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = draft.portalApiKey,
                    onValueChange = { draft = draft.copy(portalApiKey = it) },
                    label = { Text("API Key del Portal (X-API-Key)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Text(
                    text = "Revisión remota aplicada: #${draft.portalConfigRevision}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.secondaryText
                )
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val ok = com.seniorlauncher.midia.domain.MiDiaRemoteConfigClient.reportCurrentConfig(draft)
                            portalSyncMsg = if (ok) {
                                "✅ Configuración subida al Portal del Cuidador."
                            } else {
                                "❌ No se pudo conectar con el Portal. Revisa URL y API Key."
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Subir configuración actual al Portal")
                }
                portalSyncMsg?.let { msg ->
                    Text(text = msg, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // 8. Exportar / Importar JSON (comodísimo para configurar sin teclear en el móvil)
        item {
            SettingsCard("📋 Copiar o pegar configuración completa (JSON)") {
                OutlinedButton(
                    onClick = {
                        val exported = configStore.exportConfigJson(draft)
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("MiDiaConfig", exported))
                        Toast.makeText(context, "JSON copiado al portapapeles", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Copiar configuración actual (JSON)")
                }
                OutlinedTextField(
                    value = importJsonText,
                    onValueChange = { importJsonText = it },
                    label = { Text("Pegar configuración JSON aquí") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        scope.launch {
                            val res = configStore.importConfigJson(importJsonText)
                            res.onSuccess { imported ->
                                draft = imported
                                importJsonText = ""
                                Toast.makeText(context, "Configuración importada correctamente", Toast.LENGTH_SHORT).show()
                            }.onFailure {
                                Toast.makeText(context, "JSON inválido: ${it.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Importar JSON")
                }
            }
        }

        item {
            Button(
                onClick = {
                    onSave(draft)
                    Toast.makeText(context, "Configuración guardada", Toast.LENGTH_SHORT).show()
                    onBack()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MiDiaPalette.MomGreen)
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Guardar y volver a Mi Día", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    val extra = LocalMiDiaColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = extra.cardBg),
        border = BorderStroke(1.5.dp, extra.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            content()
        }
    }
}
