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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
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
                        verticalArrangement = Arrangement.spacedBy(16.dp)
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
                                    fontSize = 28.sp,
                                    lineHeight = 36.sp
                                ),
                                color = SeniorPalette.EmergencyRed,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(16.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = current.smsStatus,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }

                    SeniorWideButton(
                        text = "Volver al inicio",
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        containerColor = Color.Black,
                        contentColor = Color.White,
                        borderColor = Color.White,
                        onClick = onCancelAndExit,
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = 80.dp
                    )
                }
            }
        }
    }
}
