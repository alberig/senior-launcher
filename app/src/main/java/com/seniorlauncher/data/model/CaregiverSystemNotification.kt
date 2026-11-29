package com.seniorlauncher.data.model

import java.io.File
import android.os.Environment
import android.os.StatFs

/**
 * Información de almacenamiento interno del dispositivo.
 */
data class DeviceStorageInfo(
    val totalBytes: Long,
    val freeBytes: Long,
    val usedBytes: Long,
    val freePercent: Int,
    val isLowSpace: Boolean,      // Menos de 15% o menos de 2 GB libres
    val isCriticalSpace: Boolean  // Menos de 5% o menos de 1 GB libre
) {
    val totalGbFormatted: String
        get() = String.format("%.1f GB", totalBytes.toDouble() / (1024 * 1024 * 1024))

    val freeGbFormatted: String
        get() = String.format("%.1f GB", freeBytes.toDouble() / (1024 * 1024 * 1024))

    companion object {
        fun query(): DeviceStorageInfo {
            return runCatching {
                val path: File = Environment.getDataDirectory()
                val stat = StatFs(path.path)
                val blockSize = stat.blockSizeLong
                val totalBlocks = stat.blockCountLong
                val availableBlocks = stat.availableBlocksLong

                val total = totalBlocks * blockSize
                val free = availableBlocks * blockSize
                val used = (total - free).coerceAtLeast(0L)
                val freePercent = if (total > 0) ((free * 100) / total).toInt() else 0
                val freeGb = free.toDouble() / (1024 * 1024 * 1024)

                val isLow = freePercent <= 15 || freeGb <= 2.0
                val isCrit = freePercent <= 5 || freeGb <= 1.0

                DeviceStorageInfo(
                    totalBytes = total,
                    freeBytes = free,
                    usedBytes = used,
                    freePercent = freePercent,
                    isLowSpace = isLow,
                    isCriticalSpace = isCrit
                )
            }.getOrElse {
                DeviceStorageInfo(
                    totalBytes = 0L,
                    freeBytes = 0L,
                    usedBytes = 0L,
                    freePercent = 100,
                    isLowSpace = false,
                    isCriticalSpace = false
                )
            }
        }
    }
}

/**
 * Notificación activa del sistema u otras aplicaciones relevante para el cuidador.
 */
data class CaregiverSystemNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val timestampMillis: Long,
    val isSystemOrUpdate: Boolean,
    val isStorageWarning: Boolean,
    val hasContentIntent: Boolean = false,
    val isClearable: Boolean = true
)
