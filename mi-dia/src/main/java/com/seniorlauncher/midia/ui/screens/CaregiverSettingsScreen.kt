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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.seniorlauncher.midia.domain.GrandchildCalendarService
import com.seniorlauncher.midia.domain.ImmichRepository
import com.seniorlauncher.midia.domain.MedicationEngine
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

    // Nueva pastilla / toma
    var medName by remember { mutableStateOf("") }
    var medInstructions by remember { mutableStateOf("") }
    var medSlot by remember { mutableStateOf(MedicationTimeSlot.MORNING) }
    var medFreq by remember { mutableStateOf(MedicationFrequency.DAILY) }
    var medDayOfWeek by remember { mutableStateOf(1) } // 1=Lunes..7=Domingo
    var medStartsNextWeek by remember { mutableStateOf(false) }

    // Importar JSON
    var importJsonText by remember { mutableStateOf("") }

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
                OutlinedButton(onClick = onBack, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Volver")
                }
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
                    Text("Guardar")
                }
            }
        }

        item {
            Text("Ajustes del Cuidador", style = MaterialTheme.typography.headlineMedium)
        }

        // 1. Perfil y apariencia
        item {
            SettingsCard("👤 Perfil y Aspecto") {
                OutlinedTextField(
                    value = draft.seniorName,
                    onValueChange = { draft = draft.copy(seniorName = it) },
                    label = { Text("Nombre de tu madre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tema oscuro de alto contraste", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = draft.darkTheme,
                        onCheckedChange = { draft = draft.copy(darkTheme = it) }
                    )
                }
            }
        }

        // 1b. Pastillas y recordatorios (diarias, semanales, cada 15 días)
        item {
            SettingsCard("💊 Pastillas y recordatorios") {
                Text(
                    text = "Configura tomas diarias (mañana, mediodía, tarde/noche), semanales o cada 15 días.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.secondaryText
                )

                draft.medications.forEach { med ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = med.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = MedicationEngine.formatScheduleDescription(med) +
                                    if (med.instructions.isNotBlank()) " · ${med.instructions}" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = extra.secondaryText
                            )
                        }
                        IconButton(onClick = {
                            draft = draft.copy(medications = draft.medications.filterNot { it.id == med.id })
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = Color(0xFFB91C1C))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text("Añadir toma o pastilla:", fontWeight = FontWeight.SemiBold)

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
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MedicationTimeSlot.entries.forEach { slot ->
                        val selected = medSlot == slot
                        Button(
                            onClick = { medSlot = slot },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selected) MiDiaPalette.MomGreen else extra.cardBorder,
                                contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Text("${slot.emoji} ${slot.label.substringBefore(" ")}", maxLines = 1)
                        }
                    }
                }

                Text("Frecuencia:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selected) MiDiaPalette.DadBlue else extra.cardBorder,
                                contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Text(shortLabel, maxLines = 1)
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
                                contentPadding = PaddingValues(0.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selected) MiDiaPalette.AmberPrimary else extra.cardBorder,
                                    contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            ) {
                                Text(MedicationEngine.dayOfWeekShort(isoDay))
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
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (!medStartsNextWeek) MiDiaPalette.AmberPrimary else extra.cardBorder,
                                contentColor = if (!medStartsNextWeek) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        ) { Text("Toca esta semana") }
                        Button(
                            onClick = { medStartsNextWeek = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (medStartsNextWeek) MiDiaPalette.AmberPrimary else extra.cardBorder,
                                contentColor = if (medStartsNextWeek) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        ) { Text("Próxima semana") }
                    }
                }

                Button(
                    onClick = {
                        if (medName.isNotBlank()) {
                            val anchor = if (medFreq == MedicationFrequency.BIWEEKLY) {
                                MedicationEngine.computeBiweeklyAnchorEpochDay(
                                    dayOfWeekIso = medDayOfWeek,
                                    startsNextWeek = medStartsNextWeek
                                )
                            } else 0L
                            val newMed = MedicationItem(
                                name = medName.trim(),
                                instructions = medInstructions.trim(),
                                timeSlot = medSlot,
                                frequency = medFreq,
                                dayOfWeek = medDayOfWeek,
                                anchorEpochDay = anchor
                            )
                            draft = draft.copy(medications = draft.medications + newMed)
                            medName = ""
                            medInstructions = ""
                        } else {
                            Toast.makeText(context, "Escribe el nombre de la toma o pastilla", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Añadir pastilla")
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

        // 3. Calendario del nieto
        item {
            SettingsCard("🧒 Calendario de dónde está el nieto") {
                OutlinedTextField(
                    value = draft.grandchildName,
                    onValueChange = { draft = draft.copy(grandchildName = it) },
                    label = { Text("Nombre del nieto") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.grandchildIcsUrl,
                    onValueChange = { draft = draft.copy(grandchildIcsUrl = it) },
                    label = { Text("Enlace privado iCal (.ics) de Google Calendar") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.grandchildLocalCalendarName,
                    onValueChange = { draft = draft.copy(grandchildLocalCalendarName = it) },
                    label = { Text("O nombre de calendario local en el móvil (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.momHomeKeywords,
                    onValueChange = { draft = draft.copy(momHomeKeywords = it) },
                    label = { Text("Palabras clave cuando está contigo / Mamá") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.momLabel,
                    onValueChange = { draft = draft.copy(momLabel = it) },
                    label = { Text("Texto a mostrar cuando está con Mamá") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.dadHomeKeywords,
                    onValueChange = { draft = draft.copy(dadHomeKeywords = it) },
                    label = { Text("Palabras clave cuando está con Papá") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.dadLabel,
                    onValueChange = { draft = draft.copy(dadLabel = it) },
                    label = { Text("Texto a mostrar cuando está con Papá") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        calendarTestResult = "Consultando calendario..."
                        scope.launch {
                            calendarTestResult = GrandchildCalendarService.testCalendar(context, draft)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Probar calendario ahora")
                }
                calendarTestResult?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodyMedium, color = MiDiaPalette.MomGreenDarkText)
                }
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
