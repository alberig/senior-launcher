package com.seniorlauncher.ui.sos

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.seniorlauncher.domain.RecipientSmsStatus
import com.seniorlauncher.domain.SmsDeliveryStatus
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seniorlauncher.ui.components.SeniorWideButton
import com.seniorlauncher.ui.theme.SeniorPalette

/**
 * Pantalla de emergencia SOS con cuenta atrás de 20 segundos cancelable.
 * Diseñada con alto contraste sobre rojo de emergencia para máxima visibilidad.
 */
@Composable
fun SosCountdownScreen(
    viewModel: SosViewModel,
    onCancelAndExit: () -> Unit
) {
    LaunchedEffect(Unit) {
        viewModel.startCountdown()
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.cancelCountdown()
        }
    }

    BackHandler {
        viewModel.cancelCountdown()
        onCancelAndExit()
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = SeniorPalette.EmergencyRed
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(64.dp)
                )
                Text(
                    text = "EMERGENCIA SOS",
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
            }

            when (val current = state) {
                is SosUiState.CountingDown -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "Llamando a ${current.emergencyNumber} y avisando a tus familiares en:",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )

                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            border = BorderStroke(4.dp, Color.Black),
                            modifier = Modifier
                                .size(150.dp)
                                .semantics {
                                    contentDescription = "${current.secondsLeft} segundos para llamar"
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = current.secondsLeft.toString(),
                                    fontSize = 72.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = SeniorPalette.EmergencyRed
                                )
                            }
                        }
                    }

                    SeniorWideButton(
                        text = "CANCELAR EMERGENCIA",
                        icon = Icons.Default.Close,
                        containerColor = Color.Black,
                        contentColor = Color.White,
                        borderColor = Color.White,
                        onClick = {
                            viewModel.cancelCountdown()
                            onCancelAndExit()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = 88.dp,
                        accessibilityDescription = "Cancelar la llamada de emergencia"
                    )
                }

                is SosUiState.Triggered -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.White,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = current.callStatus,
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontWeight = FontWeight.Black,
                                    fontSize = 24.sp,
                                    lineHeight = 32.sp
                                ),
                                color = SeniorPalette.EmergencyRed,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(14.dp)
                            )
                        }

                        Text(
                            text = current.smsStatus,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )

                        // Lista en tiempo real de estados individuales de SMS por destinatario
                        if (current.recipientStatuses.isNotEmpty()) {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(current.recipientStatuses, key = { it.phoneNumber }) { statusItem ->
                                    RecipientSmsStatusCard(statusItem)
                                }
                            }
                        }
                    }

                    SeniorWideButton(
                        text = "Volver al inicio",
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        containerColor = Color.Black,
                        contentColor = Color.White,
                        borderColor = Color.White,
                        onClick = onCancelAndExit,
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = 76.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun RecipientSmsStatusCard(
    statusItem: RecipientSmsStatus
) {
    val (statusLabel, statusColor, icon) = when (statusItem.status) {
        SmsDeliveryStatus.PENDING -> Triple("Pendiente", Color(0xFFFFA000), Icons.Default.Schedule)
        SmsDeliveryStatus.SENT -> Triple("Enviado a la red", Color(0xFF1976D2), Icons.Default.CheckCircle)
        SmsDeliveryStatus.DELIVERED -> Triple("Entregado ✓", SeniorPalette.CallGreen, Icons.Default.CheckCircle)
        SmsDeliveryStatus.ERROR -> Triple("Error", SeniorPalette.EmergencyRed, Icons.Default.Warning)
        SmsDeliveryStatus.UNKNOWN -> Triple("Estado desconocido", Color.Gray, Icons.AutoMirrored.Filled.HelpOutline)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(2.dp, statusColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = statusLabel,
                tint = statusColor,
                modifier = Modifier.size(28.dp)
            )

            Spacer(modifier = Modifier.width(10.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = statusItem.recipientName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.Black
                )
                Text(
                    text = statusItem.statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.DarkGray
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = statusColor.copy(alpha = 0.15f)
            ) {
                Text(
                    text = statusLabel,
                    color = statusColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
