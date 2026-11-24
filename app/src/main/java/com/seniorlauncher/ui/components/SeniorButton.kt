package com.seniorlauncher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seniorlauncher.ui.theme.LocalSeniorColors
import com.seniorlauncher.util.vibrateSoftly
import kotlinx.coroutines.delay

/**
 * Botón grande accesible diseñado para personas mayores.
 * - Altura mínima garantizada de 72dp.
 * - Siempre muestra un icono claro junto con texto legible.
 * - Emite vibración suave al pulsar.
 * - Adapta el tamaño de fuente e icono si el sistema usa fontScale muy alto (1.3x - 2.0x)
 *   para evitar desbordamientos en pantalla sin scroll.
 */
@Composable
fun SeniorTileButton(
    text: String,
    icon: Any, // ImageVector or Painter
    containerColor: Color,
    contentColor: Color = Color.White,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 72.dp,
    badgeText: String? = null,
    accessibilityDescription: String = if (badgeText != null) "$text, $badgeText" else text,
    borderColor: Color = LocalSeniorColors.current.border
) {
    val context = LocalContext.current
    val fontScale = LocalDensity.current.fontScale
    // En escalas de fuente muy altas (ej. 2.0x) o cuando hay etiqueta de aviso, ajustamos el icono
    val iconSize = when {
        badgeText != null || fontScale > 1.5f -> 30.dp
        else -> 38.dp
    }
    val effectiveTextSize = if (fontScale > 1.6f) 18.sp else 22.sp
    val badgeFontSize = if (fontScale > 1.5f) 13.sp else 15.sp

    Button(
        onClick = {
            context.vibrateSoftly()
            onClick()
        },
        modifier = modifier
            .defaultMinSize(minHeight = minHeight)
            .semantics {
                role = Role.Button
                contentDescription = accessibilityDescription
            },
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        border = BorderStroke(2.5.dp, borderColor),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (!badgeText.isNullOrBlank()) {
                Surface(
                    color = Color(0xFFFFEA00),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(2.dp, Color.Black)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = badgeFontSize,
                            lineHeight = badgeFontSize * 1.15f,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = Color.Black,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
            when (icon) {
                is ImageVector -> {
                    Icon(
                        imageVector = icon,
                        contentDescription = null, // Descrito en el botón completo para TalkBack
                        modifier = Modifier.size(iconSize),
                        tint = contentColor
                    )
                }
                is androidx.compose.ui.graphics.painter.Painter -> {
                    Icon(
                        painter = icon,
                        contentDescription = null,
                        modifier = Modifier.size(iconSize),
                        tint = contentColor
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = effectiveTextSize,
                    lineHeight = effectiveTextSize * 1.15f,
                    fontWeight = FontWeight.Bold
                ),
                color = contentColor,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Botón horizontal ancho (mínimo 72dp de alto) para barras inferiores, diálogos o listas.
 */
@Composable
fun SeniorWideButton(
    text: String,
    icon: ImageVector? = null,
    containerColor: Color,
    contentColor: Color = Color.White,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 72.dp,
    maxLines: Int = 2,
    accessibilityDescription: String = text,
    borderColor: Color = LocalSeniorColors.current.border
) {
    val context = LocalContext.current
    val fontScale = LocalDensity.current.fontScale
    // Limitamos el crecimiento visual en botones horizontales estrechos para evitar cortes en fontScale 2.0
    val effectiveTextSize = when {
        fontScale >= 1.8f -> 13.sp
        fontScale >= 1.3f -> 15.sp
        else -> 17.sp
    }

    Button(
        onClick = {
            context.vibrateSoftly()
            onClick()
        },
        modifier = modifier
            .defaultMinSize(minHeight = minHeight)
            .semantics {
                role = Role.Button
                contentDescription = accessibilityDescription
            },
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        border = BorderStroke(2.5.dp, borderColor),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(if (fontScale > 1.5f) 24.dp else 26.dp),
                    tint = contentColor
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = effectiveTextSize,
                    lineHeight = effectiveTextSize * 1.15f,
                    fontWeight = FontWeight.Bold
                ),
                color = contentColor,
                textAlign = TextAlign.Center,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Botón de EMERGENCIA que requiere mantenerlo pulsado varios segundos (por defecto 3 s)
 * antes de activarse, evitando pulsaciones accidentales.
 */
@Composable
fun SeniorHoldEmergencyButton(
    onTriggerEmergency: () -> Unit,
    modifier: Modifier = Modifier,
    holdSecondsRequired: Int = 3,
    containerColor: Color,
    contentColor: Color = Color.White,
    icon: ImageVector,
    minHeight: Dp = 76.dp
) {
    val context = LocalContext.current
    val fontScale = LocalDensity.current.fontScale
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val effectiveTextSize = when {
        isPressed -> if (fontScale > 1.5f) 16.sp else 18.sp
        fontScale > 1.5f -> 16.sp
        else -> 19.sp
    }

    var remainingHoldSeconds by remember { mutableIntStateOf(holdSecondsRequired) }
    var showShortTapHint by remember { mutableStateOf(false) }

    LaunchedEffect(isPressed) {
        if (isPressed) {
            showShortTapHint = false
            for (sec in holdSecondsRequired downTo 1) {
                remainingHoldSeconds = sec
                context.vibrateSoftly()
                delay(1_000L)
            }
            context.vibrateSoftly()
            onTriggerEmergency()
        } else {
            // Tolerancia de 400ms para personas con temblor esencial o artrosis:
            // Si el dedo se levanta una fracción de segundo por temblor involuntario,
            // no reiniciamos inmediatamente a holdSecondsRequired
            delay(400L)
            remainingHoldSeconds = holdSecondsRequired
        }
    }

    LaunchedEffect(showShortTapHint) {
        if (showShortTapHint) {
            delay(2_500L)
            showShortTapHint = false
        }
    }

    val labelText = when {
        isPressed -> "PULSA: ${remainingHoldSeconds}s"
        showShortTapHint -> "PULSA ${holdSecondsRequired}s"
        else -> "EMERGENCIA"
    }

    Button(
        onClick = {
            showShortTapHint = true
        },
        interactionSource = interactionSource,
        modifier = modifier
            .defaultMinSize(minHeight = minHeight)
            .semantics {
                role = Role.Button
                contentDescription = "Emergencia. Mantén pulsado durante $holdSecondsRequired segundos para activar."
            },
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isPressed) Color(0xFF8E0000) else containerColor,
            contentColor = contentColor
        ),
        border = BorderStroke(if (isPressed) 3.5.dp else 2.5.dp, LocalSeniorColors.current.border),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(if (fontScale > 1.5f) 24.dp else 26.dp),
                tint = contentColor
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = labelText,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = effectiveTextSize,
                    lineHeight = effectiveTextSize * 1.15f,
                    fontWeight = FontWeight.Bold
                ),
                color = contentColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
