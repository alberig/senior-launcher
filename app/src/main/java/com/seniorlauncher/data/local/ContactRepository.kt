package com.seniorlauncher.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.seniorlauncher.data.model.ContactValidator
import com.seniorlauncher.data.model.SeniorContact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Repositorio para gestionar los contactos favoritos y sus fotos locales.
 * Las fotos se copian al almacenamiento interno de la app para no depender
 * de permisos persistentes de galería ni de READ_CONTACTS.
 */
class ContactRepository(
    private val context: Context,
    private val dataStore: LauncherDataStore
) {
    val contactsFlow: Flow<List<SeniorContact>> = dataStore.contactsFlow
    val otherContactsFlow: Flow<List<SeniorContact>> = dataStore.otherContactsFlow

    val sosRecipientsFlow: Flow<List<SeniorContact>> = dataStore.contactsFlow.map { list ->
        list.filter { it.isSosRecipient }
    }

    /**
     * Añade o actualiza un contacto favorito validando sus datos.
     * Si se proporciona [photoUri], copia y redimensiona la imagen en almacenamiento interno.
     */
    suspend fun upsertContact(
        id: String? = null,
        name: String,
        rawPhone: String,
        isSosRecipient: Boolean,
        photoUri: Uri? = null,
        existingPhotoPath: String? = null
    ): Result<SeniorContact> {
        val error = ContactValidator.validate(name, rawPhone)
        if (error != null) {
            return Result.failure(IllegalArgumentException(error))
        }

        val current = dataStore.contactsFlow.first().toMutableList()
        val isNew = id == null
        if (isNew && current.size >= ContactValidator.MAX_FAVORITE_CONTACTS) {
            return Result.failure(
                IllegalStateException("Máximo ${ContactValidator.MAX_FAVORITE_CONTACTS} contactos favoritos.")
            )
        }

        val contactId = id ?: UUID.randomUUID().toString()
        val savedPhotoPath = if (photoUri != null) {
            saveResizedPhoto(contactId, photoUri) ?: existingPhotoPath
        } else {
            existingPhotoPath
        }

        val contact = SeniorContact(
            id = contactId,
            name = name.trim(),
            phone = ContactValidator.normalizePhone(rawPhone),
            photoPath = savedPhotoPath,
            isSosRecipient = isSosRecipient
        )

        val index = current.indexOfFirst { it.id == contactId }
        if (index >= 0) {
            current[index] = contact
        } else {
            current.add(contact)
        }

        dataStore.saveContacts(current)
        return Result.success(contact)
    }

    /**
     * Elimina un contacto favorito y borra su foto local si existe.
     */
    suspend fun deleteContact(contactId: String) {
        val current = dataStore.contactsFlow.first()
        val target = current.firstOrNull { it.id == contactId }
        target?.photoPath?.let { path ->
            runCatching { File(path).delete() }
        }
        dataStore.saveContacts(current.filterNot { it.id == contactId })
    }

    /**
     * Añade o actualiza un contacto secundario (otros contactos) validando sus datos.
     */
    suspend fun upsertOtherContact(
        id: String? = null,
        name: String,
        rawPhone: String,
        photoUri: Uri? = null,
        existingPhotoPath: String? = null
    ): Result<SeniorContact> {
        val error = ContactValidator.validate(name, rawPhone)
        if (error != null) {
            return Result.failure(IllegalArgumentException(error))
        }

        val current = dataStore.otherContactsFlow.first().toMutableList()
        val isNew = id == null
        if (isNew && current.size >= ContactValidator.MAX_SECONDARY_CONTACTS) {
            return Result.failure(
                IllegalStateException("Máximo ${ContactValidator.MAX_SECONDARY_CONTACTS} otros contactos.")
            )
        }

        val contactId = id ?: UUID.randomUUID().toString()
        val savedPhotoPath = if (photoUri != null) {
            saveResizedPhoto(contactId, photoUri) ?: existingPhotoPath
        } else {
            existingPhotoPath
        }

        val contact = SeniorContact(
            id = contactId,
            name = name.trim(),
            phone = ContactValidator.normalizePhone(rawPhone),
            photoPath = savedPhotoPath,
            isSosRecipient = false
        )

        val index = current.indexOfFirst { it.id == contactId }
        if (index >= 0) {
            current[index] = contact
        } else {
            current.add(contact)
        }

        dataStore.saveOtherContacts(current)
        return Result.success(contact)
    }

    /**
     * Elimina un contacto secundario (otros contactos) y borra su foto local si existe.
     */
    suspend fun deleteOtherContact(contactId: String) {
        val current = dataStore.otherContactsFlow.first()
        val target = current.firstOrNull { it.id == contactId }
        target?.photoPath?.let { path ->
            runCatching { File(path).delete() }
        }
        dataStore.saveOtherContacts(current.filterNot { it.id == contactId })
    }

    /**
     * Copia y comprime una imagen desde [uri] al directorio interno de fotos de contactos.
     */
    private suspend fun saveResizedPhoto(contactId: String, uri: Uri): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val photosDir = File(context.filesDir, "contact_photos").apply { mkdirs() }
                val destFile = File(photosDir, "$contactId.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val original = BitmapFactory.decodeStream(input) ?: return@withContext null
                    val maxDim = 512
                    val scale = minOf(
                        maxDim.toFloat() / original.width,
                        maxDim.toFloat() / original.height,
                        1f
                    )
                    val targetWidth = (original.width * scale).toInt().coerceAtLeast(1)
                    val targetHeight = (original.height * scale).toInt().coerceAtLeast(1)
                    val scaled = Bitmap.createScaledBitmap(original, targetWidth, targetHeight, true)
                    FileOutputStream(destFile).use { out ->
                        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
                    }
                    if (scaled !== original) original.recycle()
                    scaled.recycle()
                }
                if (destFile.exists()) destFile.absolutePath else null
            }.getOrNull()
        }
}
