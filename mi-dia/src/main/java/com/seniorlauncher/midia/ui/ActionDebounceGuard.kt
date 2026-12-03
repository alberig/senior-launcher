package com.seniorlauncher.midia.ui

/**
 * Protección anti-doble-pulsación para acciones críticas (medicación, notas)
 * adaptada a personas mayores con bradipsiquia o temblor.
 */
class ActionDebounceGuard(private val cooldownMs: Long = 1500L) {
    private val lastActionTimestamps = HashMap<String, Long>()

    @Synchronized
    fun tryAcquire(key: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val last = lastActionTimestamps[key]
        if (last != null && (nowMillis - last) < cooldownMs) {
            return false
        }
        lastActionTimestamps[key] = nowMillis
        return true
    }
}
