package com.seniorlauncher.domain

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Estado actual de la batería del dispositivo.
 */
data class BatteryStatus(
    val levelPercent: Int = 100,
    val isCharging: Boolean = false
) {
    val isLow: Boolean
        get() = levelPercent <= LOW_BATTERY_THRESHOLD && !isCharging

    companion object {
        const val LOW_BATTERY_THRESHOLD = 20
    }
}

/**
 * Monitoriza el nivel y estado de carga de la batería en tiempo real.
 */
class BatteryMonitor(private val context: Context) {

    private val _status = MutableStateFlow(readCurrentBattery())
    val status: StateFlow<BatteryStatus> = _status.asStateFlow()

    private var isRegistered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent != null) {
                _status.value = parseIntent(intent)
            }
        }
    }

    /** Comienza a escuchar los cambios de batería del sistema. */
    fun start() {
        if (isRegistered) return
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val sticky = context.registerReceiver(receiver, filter)
        if (sticky != null) {
            _status.value = parseIntent(sticky)
        }
        isRegistered = true
    }

    /** Detiene la escucha para evitar fugas de memoria. */
    fun stop() {
        if (!isRegistered) return
        runCatching { context.unregisterReceiver(receiver) }
        isRegistered = false
    }

    private fun readCurrentBattery(): BatteryStatus {
        val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return if (sticky != null) parseIntent(sticky) else BatteryStatus()
    }

    private fun parseIntent(intent: Intent): BatteryStatus {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val percent = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return BatteryStatus(levelPercent = percent, isCharging = isCharging)
    }
}
