package com.seniorlauncher.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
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
        existingPhotoPath: String? = null,
        rotationDegrees: Int = 0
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
            saveResizedPhoto(contactId, photoUri, rotationDegrees) ?: existingPhotoPath
        } else if (existingPhotoPath != null && rotationDegrees != 0) {
            rotateExistingPhoto(existingPhotoPath, rotationDegrees)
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
     * Mueve un contacto favorito una posición arriba o abajo.
     */
    suspend fun moveContact(contactId: String, moveUp: Boolean) {
        val current = dataStore.contactsFlow.first().toMutableList()
        val index = current.indexOfFirst { it.id == contactId }
        if (index < 0) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex in current.indices) {
            java.util.Collections.swap(current, index, targetIndex)
            dataStore.saveContacts(current)
        }
    }

    /**
     * Mueve un contacto secundario una posición arriba o abajo.
     */
    suspend fun moveOtherContact(contactId: String, moveUp: Boolean) {
        val current = dataStore.otherContactsFlow.first().toMutableList()
        val index = current.indexOfFirst { it.id == contactId }
        if (index < 0) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex in current.indices) {
            java.util.Collections.swap(current, index, targetIndex)
            dataStore.saveOtherContacts(current)
        }
    }

    /**
     * Ordena los contactos secundarios alfabéticamente por nombre.
     */
    suspend fun sortOtherContactsAlphabetically() {
        val current = dataStore.otherContactsFlow.first()
        val sorted = current.sortedWith(compareBy(java.text.Collator.getInstance(java.util.Locale("es", "ES"))) { it.name.trim() })
        dataStore.saveOtherContacts(sorted)
    }

    /**
     * Añade o actualiza un contacto secundario (otros contactos) validando sus datos.
     */
    suspend fun upsertOtherContact(
        id: String? = null,
        name: String,
        rawPhone: String,
        photoUri: Uri? = null,
        existingPhotoPath: String? = null,
        rotationDegrees: Int = 0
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
            saveResizedPhoto(contactId, photoUri, rotationDegrees) ?: existingPhotoPath
        } else if (existingPhotoPath != null && rotationDegrees != 0) {
            rotateExistingPhoto(existingPhotoPath, rotationDegrees)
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
     * Copia, corrige la orientación EXIF, aplica rotación manual adicional y comprime
     * una imagen desde [uri] al directorio interno de fotos de contactos.
     */
    private suspend fun saveResizedPhoto(contactId: String, uri: Uri, extraRotation: Int = 0): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val photosDir = File(context.filesDir, "contact_photos").apply { mkdirs() }
                val destFile = File(photosDir, "$contactId.jpg")

                // 1. Detectar orientación EXIF original
                val exifOrientation = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        ExifInterface(stream).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )
                    } ?: ExifInterface.ORIENTATION_NORMAL
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

                val exifRotation = when (exifOrientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }

                val totalRotation = (exifRotation + extraRotation) % 360

                // 2. Decodificar bitmap original
                val original = context.contentResolver.openInputStream(uri)?.use { input ->
                    BitmapFactory.decodeStream(input)
                } ?: return@withContext null

                // 3. Redimensionar
                val maxDim = 512
                val scale = minOf(
                    maxDim.toFloat() / original.width,
                    maxDim.toFloat() / original.height,
                    1f
                )
                val targetWidth = (original.width * scale).toInt().coerceAtLeast(1)
                val targetHeight = (original.height * scale).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(original, targetWidth, targetHeight, true)

                // 4. Aplicar rotación si es distinta de 0
                val finalBitmap = if (totalRotation != 0) {
                    val matrix = Matrix().apply { postRotate(totalRotation.toFloat()) }
                    Bitmap.createBitmap(scaled, 0, 0, scaled.width, scaled.height, matrix, true)
                } else {
                    scaled
                }

                // 5. Guardar en JPEG
                FileOutputStream(destFile).use { out ->
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }

                if (scaled !== original) original.recycle()
                if (finalBitmap !== scaled) scaled.recycle()
                finalBitmap.recycle()

                if (destFile.exists()) destFile.absolutePath else null
            }.getOrNull()
        }

    /**
     * Rota una foto existente [degrees] grados adicionales.
     */
    private suspend fun rotateExistingPhoto(photoPath: String, degrees: Int): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(photoPath)
                if (!file.exists()) return@withContext null

                val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return@withContext null
                val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
                val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)

                FileOutputStream(file).use { out ->
                    rotated.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }

                if (rotated !== bitmap) bitmap.recycle()
                rotated.recycle()
                file.absolutePath
            }.getOrNull()
        }
}
