package com.seniorlauncher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color = Color.White,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 72.dp,
    accessibilityDescription: String = text,
    borderColor: Color = LocalSeniorColors.current.border
) {
    val context = LocalContext.current
    val fontScale = LocalDensity.current.fontScale
    // En escalas de fuente muy altas (ej. 2.0x), ajustamos ligeramente el tamaño base y padding
    // para que el texto siga siendo grande pero no corte la tarjeta.
    val iconSize = if (fontScale > 1.5f) 32.dp else 40.dp
    val effectiveTextSize = if (fontScale > 1.6f) 18.sp else 23.sp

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
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null, // Descrito en el botón completo para TalkBack
                modifier = Modifier.size(iconSize),
                tint = contentColor
            )
            Spacer(modifier = Modifier.height(6.dp))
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
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color = Color.White,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 72.dp,
    accessibilityDescription: String = text,
    borderColor: Color = LocalSeniorColors.current.border
) {
    val context = LocalContext.current
    val fontScale = LocalDensity.current.fontScale
    // Limitamos el crecimiento visual en botones horizontales estrechos para evitar cortes en fontScale 2.0
    val effectiveTextSize = when {
        fontScale >= 1.8f -> 13.5.sp
        fontScale >= 1.3f -> 16.5.sp
        else -> 20.sp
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
                text = text,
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
