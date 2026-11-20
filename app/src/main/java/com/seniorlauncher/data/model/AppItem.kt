package com.seniorlauncher.data.model

import android.graphics.drawable.Drawable

/**
 * Representa una aplicación instalada en el dispositivo.
 */
data class AppItem(
    val packageName: String,
    val label: String,
    val icon: Drawable? = null,
    val isAllowed: Boolean = false
)
