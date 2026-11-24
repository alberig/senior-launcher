package com.seniorlauncher.ui.help

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.seniorlauncher.ui.components.SeniorWideButton
import com.seniorlauncher.ui.components.TopBackBar
import com.seniorlauncher.ui.theme.LocalSeniorColors
import com.seniorlauncher.ui.theme.SeniorPalette

/**
 * Pantalla de ayuda con instrucciones sencillas, texto grande y acceso protegido por PIN
 * al Modo Cuidador al final de la pantalla.
 */
@Composable
fun HelpScreen(
    onBack: () -> Unit,
    onOpenCaregiverMode: () -> Unit
) {
    var showPinDialog by remember { mutableStateOf(false) }
    val extraColors = LocalSeniorColors.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(16.dp)
        ) {
            TopBackBar(onBackClick = onBack)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "¿Necesitas ayuda?",
                    style = MaterialTheme.typography.headlineLarge,
                    color = extraColors.accentText
                )

                HelpCard(
                    title = "No puedes romper nada",
                    body = "Si entras en un sitio que no conoces, pulsa siempre el botón azul grande de arriba que dice «Atrás / Inicio»."
                )
                HelpCard(
                    title = "Llamar por teléfono",
                    body = "Pulsa el botón verde «Llamar» y toca la foto de la persona. Antes de llamar te preguntaremos si estás seguro."
                )
                HelpCard(
                    title = "WhatsApp e Instagram",
                    body = "Pulsa el botón verde «WhatsApp» para escribir o ver mensajes, y el botón morado/magenta «Instagram» para ver fotos de tu familia."
                )
                HelpCard(
                    title = "Cámara y Fotos",
                    body = "Con el botón morado «Cámara» haces fotos nuevas y con el botón marrón «Fotos» ves las que ya tienes guardadas."
                )
                HelpCard(
                    title = "Mis Apps",
                    body = "Pulsa el botón azul «Mis Apps» para abrir otras aplicaciones permitidas por tu familia."
                )
                HelpCard(
                    title = "Botón rojo EMERGENCIA",
                    body = "Si necesitas ayuda urgente, mantén pulsado el botón rojo durante 3 segundos. Se iniciará una cuenta atrás de 20 segundos que puedes cancelar con un solo toque. Al terminar, enviará un SMS con tu ubicación a tus familiares y abrirá el 112 en el teléfono."
                )
                HelpCard(
                    title = "Respaldo SOS físico de Samsung",
                    body = "Como respaldo adicional del teléfono, puedes configurar en Ajustes de Samsung el envío de SOS pulsando 3 veces seguidas el botón lateral de encendido."
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Acceso secundario para el cuidador protegido por PIN
                SeniorWideButton(
                    text = "Configuración (Modo Cuidador)",
                    icon = Icons.Default.Lock,
                    containerColor = SeniorPalette.TorchOffSlate,
                    contentColor = Color.White,
                    onClick = { showPinDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 72.dp,
                    accessibilityDescription = "Abrir configuración del Modo Cuidador, requiere PIN"
                )
            }
        }
    }

    if (showPinDialog) {
        PinDialog(
            onPinVerified = {
                showPinDialog = false
                onOpenCaregiverMode()
            },
            onDismiss = { showPinDialog = false }
        )
    }
}

@Composable
private fun HelpCard(
    title: String,
    body: String
) {
    val extraColors = LocalSeniorColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(2.dp, extraColors.border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = extraColors.accentText
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
