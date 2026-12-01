package com.seniorlauncher.domain

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore

/**
 * Lanza las aplicaciones básicas del sistema (Mensajes/WhatsApp, Cámara y Fotos)
 * con alternativas seguras si alguna aplicación no está instalada.
 */
object SystemAppLauncher {

    private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")
    private const val INSTAGRAM_PACKAGE = "com.instagram.android"
    const val MI_DIA_PACKAGE = "com.seniorlauncher.midia"

    fun isMiDiaInstalled(context: Context): Boolean {
        return context.packageManager.getLaunchIntentForPackage(MI_DIA_PACKAGE) != null
    }

    fun openMiDia(context: Context): String? {
        val intent = context.packageManager.getLaunchIntentForPackage(MI_DIA_PACKAGE)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (startSafely(context, intent)) return null
        }
        return "La aplicación Mi Día no está instalada en este teléfono."
    }

    /**
     * Abre WhatsApp si está instalado; si no, abre la aplicación de SMS predeterminada.
     * Devuelve null si pudo abrirse o un mensaje claro si no hay app compatible.
     */
    fun openMessagesOrWhatsApp(context: Context): String? {
        val pm = context.packageManager
        for (pkg in WHATSAPP_PACKAGES) {
            val intent = pm.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (startSafely(context, intent)) return null
            }
        }

        // Alternativa: app de SMS predeterminada
        val smsCategoryIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_MESSAGING)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (startSafely(context, smsCategoryIntent)) return null

        val smsToIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (startSafely(context, smsToIntent)) return null

        return "No se encontró ninguna aplicación de mensajes."
    }

    /**
     * Abre la aplicación de cámara del teléfono.
     */
    fun openCamera(context: Context): String? {
        val stillCamera = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (startSafely(context, stillCamera)) return null

        val captureIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (startSafely(context, captureIntent)) return null

        return "No se pudo abrir la cámara en este dispositivo."
    }

    /**
     * Abre Google Fotos con máxima prioridad; si no está disponible,
     * recurre a la galería genérica del sistema.
     */
    fun openPhotos(context: Context): String? {
        val googlePhotosIntent = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.photos")
        if (googlePhotosIntent != null) {
            googlePhotosIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (startSafely(context, googlePhotosIntent)) return null
        }

        val galleryCategory = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_GALLERY)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (startSafely(context, galleryCategory)) return null

        val viewImages = Intent(Intent.ACTION_VIEW, MediaStore.Images.Media.EXTERNAL_CONTENT_URI).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (startSafely(context, viewImages)) return null

        return "No se encontró la aplicación de fotos ni la galería."
    }

    /**
     * Abre Instagram si está instalado; si no, avisa de forma clara.
     */
    fun openInstagram(context: Context): String? {
        val intent = context.packageManager.getLaunchIntentForPackage(INSTAGRAM_PACKAGE)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (startSafely(context, intent)) return null
        }
        return "Instagram no está instalado en este teléfono."
    }

    private fun startSafely(context: Context, intent: Intent): Boolean =
        runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
}
