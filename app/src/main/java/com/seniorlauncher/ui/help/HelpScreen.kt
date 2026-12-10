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
import com.seniorlauncher.data.model.HomeActionId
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
    visibleButtons: Set<HomeActionId> = HomeActionId.entries.toSet(),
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

                if (HomeActionId.CALL in visibleButtons) {
                    HelpCard(
                        title = "Llamar por teléfono",
                        body = "Pulsa el botón verde oscuro «Llamar» y toca la foto del familiar. Antes de llamar te pediremos confirmación con su foto y nombre para evitar llamadas por error."
                    )
                }

                if (HomeActionId.MESSAGES in visibleButtons) {
                    HelpCard(
                        title = "WhatsApp",
                        body = "Pulsa el botón verde «WhatsApp» para escuchar los mensajes que te envían tus familiares y responderles usando tu propia voz sin tener que teclear."
                    )
                }

                if (HomeActionId.CAMERA in visibleButtons) {
                    HelpCard(
                        title = "Cámara",
                        body = "Pulsa el botón morado «Cámara» para hacer fotos nuevas a tu familia, tus plantas o tus recuerdos."
                    )
                }

                if (HomeActionId.PHOTOS in visibleButtons) {
                    HelpCard(
                        title = "Fotos",
                        body = "Pulsa el botón marrón «Fotos» para ver todas las fotos y recuerdos que tienes guardados en el teléfono."
                    )
                }

                if (HomeActionId.INSTAGRAM in visibleButtons) {
                    HelpCard(
                        title = "Instagram",
                        body = "Pulsa el botón magenta oscuro «Instagram» para ver las publicaciones y fotografías compartidas por tus familiares."
                    )
                }

                if (HomeActionId.APPS in visibleButtons) {
                    HelpCard(
                        title = "Mis Apps",
                        body = "Pulsa el botón azul «Mis Apps» para abrir otras aplicaciones autorizadas por tu cuidador."
                    )
                }

                HelpCard(
                    title = "Mi Día · Recuerdos y Noticias",
                    body = "Pulsa el botón naranja «Mi Día» para ver el tiempo, tus pastillas, dónde está tu nieto, las fotos de recuerdos, la radio y las noticias."
                )

                HelpCard(
                    title = "Alarma, Citas y Llamadas perdidas",
                    body = "Arriba en la pantalla tienes el botón «Alarma» para poner un aviso con hora, tus próximas citas y un aviso si tienes llamadas sin contestar."
                )

                HelpCard(
                    title = "Botón rojo EMERGENCIA",
                    body = "Si necesitas ayuda urgente, pulsa el botón rojo «EMERGENCIA». Empieza una cuenta atrás de 20 segundos que puedes parar en cualquier momento. Al terminar, avisa por mensaje a tu familia y deja el 112 listo en el teléfono: solo tienes que pulsar el botón verde para llamar."
                )

                HelpCard(
                    title = "Si algo no sale o te pierdes",
                    body = "Pulsa siempre el botón grande «Volver» o «Inicio» arriba para regresar a la pantalla principal con tranquilidad."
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
