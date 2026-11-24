package com.seniorlauncher.ui.alarm

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AlarmOff
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.seniorlauncher.data.model.SeniorAlarm
import com.seniorlauncher.ui.components.SeniorConfirmDialog
import com.seniorlauncher.ui.components.SeniorWideButton
import com.seniorlauncher.ui.components.TopBackBar
import com.seniorlauncher.ui.theme.LocalSeniorColors
import com.seniorlauncher.ui.theme.SeniorPalette

private enum class AlarmSubScreen {
    SET_ALARM,
    MY_ALARMS
}

/**
 * Pantalla ultra-sencilla de alarmas para personas mayores.
 * Permite poner una alarma fácilmente y ver/apagar/borrar las alarmas guardadas
 * en una interfaz gigante, clara y sin complicaciones externas.
 */
@Composable
fun AlarmScreen(
    onBack: () -> Unit,
    viewModel: AlarmViewModel = viewModel()
) {
    val context = LocalContext.current
    val extraColors = LocalSeniorColors.current
    val savedAlarms by viewModel.savedAlarms.collectAsState()

    var currentSubScreen by remember { mutableStateOf(AlarmSubScreen.SET_ALARM) }

    var hour by remember { mutableIntStateOf(8) }
    var minute by remember { mutableIntStateOf(0) }
    var dialogMessage by remember { mutableStateOf<String?>(null) }
    var alarmSetSuccess by remember { mutableStateOf(false) }

    val formattedTime = "%02d:%02d".format(hour, minute)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        when (currentSubScreen) {
            AlarmSubScreen.SET_ALARM -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        TopBackBar(onBackClick = onBack)
                        Text(
                            text = "Poner una alarma",
                            style = MaterialTheme.typography.headlineLarge,
                            color = extraColors.accentText
                        )
                        Text(
                            text = "Pulsa + o - para elegir la hora",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    // Selector gigante de Hora y Minutos
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            SeniorWideButton(
                                text = "Hora +",
                                icon = Icons.Default.Add,
                                containerColor = SeniorPalette.MessagesBlue,
                                contentColor = Color.White,
                                onClick = { hour = (hour + 1) % 24 },
                                modifier = Modifier.weight(1f),
                                minHeight = 76.dp,
                                accessibilityDescription = "Subir una hora"
                            )
                            SeniorWideButton(
                                text = "Minutos +",
                                icon = Icons.Default.Add,
                                containerColor = SeniorPalette.MessagesBlue,
                                contentColor = Color.White,
                                onClick = { minute = (minute + 5) % 60 },
                                modifier = Modifier.weight(1f),
                                minHeight = 76.dp,
                                accessibilityDescription = "Subir cinco minutos"
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics {
                                    contentDescription = "Hora seleccionada para la alarma: $formattedTime"
                                },
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(3.dp, extraColors.border)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp, horizontal = 16.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "HORA",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "%02d".format(hour),
                                        style = MaterialTheme.typography.displayLarge.copy(
                                            fontSize = 64.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = extraColors.accentText
                                    )
                                }

                                Text(
                                    text = ":",
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontSize = 60.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = extraColors.accentText
                                )

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "MINUTOS",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "%02d".format(minute),
                                        style = MaterialTheme.typography.displayLarge.copy(
                                            fontSize = 64.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = extraColors.accentText
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            SeniorWideButton(
                                text = "Hora -",
                                icon = Icons.Default.Remove,
                                containerColor = SeniorPalette.TorchOffSlate,
                                contentColor = Color.White,
                                onClick = { hour = (hour + 23) % 24 },
                                modifier = Modifier.weight(1f),
                                minHeight = 76.dp,
                                accessibilityDescription = "Bajar una hora"
                            )
                            SeniorWideButton(
                                text = "Minutos -",
                                icon = Icons.Default.Remove,
                                containerColor = SeniorPalette.TorchOffSlate,
                                contentColor = Color.White,
                                onClick = { minute = (minute + 55) % 60 },
                                modifier = Modifier.weight(1f),
                                minHeight = 76.dp,
                                accessibilityDescription = "Bajar cinco minutos"
                            )
                        }
                    }

                    // Botones inferiores de acción
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SeniorWideButton(
                            text = "Poner alarma a las $formattedTime",
                            icon = Icons.Default.AlarmOn,
                            containerColor = SeniorPalette.CallGreen,
                            contentColor = Color.White,
                            onClick = {
                                val success = viewModel.setAlarm(context, hour, minute)
                                if (success) {
                                    alarmSetSuccess = true
                                    dialogMessage = "Tu teléfono sonará a las $formattedTime."
                                } else {
                                    alarmSetSuccess = false
                                    dialogMessage = "No se encontró una aplicación de reloj compatible en este teléfono."
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            minHeight = 82.dp
                        )

                        SeniorWideButton(
                            text = if (savedAlarms.isNotEmpty()) "Ver o apagar mis alarmas (${savedAlarms.size})" else "Ver o apagar mis alarmas",
                            icon = Icons.Default.Alarm,
                            containerColor = SeniorPalette.CameraPurple,
                            contentColor = Color.White,
                            onClick = {
                                currentSubScreen = AlarmSubScreen.MY_ALARMS
                            },
                            modifier = Modifier.fillMaxWidth(),
                            minHeight = 72.dp
                        )
                    }
                }
            }

            AlarmSubScreen.MY_ALARMS -> {
                MyAlarmsSubScreen(
                    alarms = savedAlarms,
                    onBack = { currentSubScreen = AlarmSubScreen.SET_ALARM },
                    onToggle = { alarm, enabled ->
                        viewModel.toggleAlarm(context, alarm, enabled)
                    },
                    onDelete = { alarm ->
                        viewModel.deleteAlarm(context, alarm)
                    },
                    onNewAlarm = { currentSubScreen = AlarmSubScreen.SET_ALARM }
                )
            }
        }
    }

    dialogMessage?.let { msg ->
        SeniorConfirmDialog(
            title = if (alarmSetSuccess) "¡Alarma puesta!" else "Aviso",
            message = msg,
            confirmText = if (alarmSetSuccess) "Volver al Inicio" else "Entendido",
            cancelText = "Ver mis alarmas",
            confirmIcon = Icons.Default.Check,
            onConfirm = {
                dialogMessage = null
                if (alarmSetSuccess) onBack()
            },
            onDismiss = {
                dialogMessage = null
                currentSubScreen = AlarmSubScreen.MY_ALARMS
            }
        )
    }
}

/**
 * Subpantalla personalizada y sencilla con la lista de alarmas activadas/desactivadas.
 */
@Composable
private fun MyAlarmsSubScreen(
    alarms: List<SeniorAlarm>,
    onBack: () -> Unit,
    onToggle: (SeniorAlarm, Boolean) -> Unit,
    onDelete: (SeniorAlarm) -> Unit,
    onNewAlarm: () -> Unit
) {
    val extraColors = LocalSeniorColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(16.dp)
    ) {
        TopBackBar(
            onBackClick = onBack,
            label = "Atrás / Poner alarma"
        )

        Text(
            text = "Mis alarmas",
            style = MaterialTheme.typography.headlineLarge,
            color = extraColors.accentText
        )
        Text(
            text = "Toca el botón grande para apagar o encender cada alarma",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (alarms.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AlarmOff,
                        contentDescription = null,
                        modifier = Modifier.size(72.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "No tienes ninguna alarma guardada aún",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    SeniorWideButton(
                        text = "+ Poner una alarma",
                        icon = Icons.Default.Add,
                        containerColor = SeniorPalette.CallGreen,
                        contentColor = Color.White,
                        onClick = onNewAlarm,
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = 72.dp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(alarms, key = { it.id }) { alarm ->
                    AlarmCard(
                        alarm = alarm,
                        onToggle = { onToggle(alarm, !alarm.isEnabled) },
                        onDelete = { onDelete(alarm) }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    SeniorWideButton(
                        text = "+ Poner otra alarma",
                        icon = Icons.Default.Add,
                        containerColor = SeniorPalette.MessagesBlue,
                        contentColor = Color.White,
                        onClick = onNewAlarm,
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = 72.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun AlarmCard(
    alarm: SeniorAlarm,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val extraColors = LocalSeniorColors.current

    val borderColor = if (alarm.isEnabled) SeniorPalette.CallGreen else extraColors.border
    val cardBackground = if (alarm.isEnabled) {
        SeniorPalette.CallGreen.copy(alpha = 0.08f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cardBackground),
        border = BorderStroke(2.5.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Fila superior: Hora y estado
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .background(
                                color = if (alarm.isEnabled) SeniorPalette.CallGreen else SeniorPalette.TorchOffSlate,
                                shape = CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = alarm.formattedTime,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (alarm.isEnabled) extraColors.accentText else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = if (alarm.isEnabled) "ACTIVA ⏰" else "APAGADA",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (alarm.isEnabled) SeniorPalette.CallGreen else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Botón de encender/apagar gigante
            if (alarm.isEnabled) {
                SeniorWideButton(
                    text = "Apagar esta alarma",
                    icon = Icons.Default.AlarmOff,
                    containerColor = SeniorPalette.TorchOffSlate,
                    contentColor = Color.White,
                    onClick = onToggle,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 64.dp,
                    accessibilityDescription = "Apagar alarma de las ${alarm.formattedTime}"
                )
            } else {
                SeniorWideButton(
                    text = "Encender esta alarma",
                    icon = Icons.Default.AlarmOn,
                    containerColor = SeniorPalette.CallGreen,
                    contentColor = Color.White,
                    onClick = onToggle,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 64.dp,
                    accessibilityDescription = "Encender alarma de las ${alarm.formattedTime}"
                )
            }

            // Botón secundario para eliminar por completo
            SeniorWideButton(
                text = "Borrar de la lista",
                icon = Icons.Default.Delete,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = SeniorPalette.EmergencyRed,
                onClick = onDelete,
                modifier = Modifier.fillMaxWidth(),
                minHeight = 52.dp,
                accessibilityDescription = "Borrar alarma de las ${alarm.formattedTime}"
            )
        }
    }
}
