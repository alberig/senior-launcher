package com.seniorlauncher.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.seniorlauncher.data.model.HomeActionId
import com.seniorlauncher.data.model.LauncherConfig
import com.seniorlauncher.data.model.SeniorContact
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "senior_launcher_prefs")

/**
 * Persistencia local mediante Jetpack Preferences DataStore.
 * Almacena configuración visual, PIN con hash+sal, bloqueo por intentos fallidos,
 * contactos favoritos y paquetes de aplicaciones permitidas.
 */
class LauncherDataStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val EMERGENCY_NUMBER = stringPreferencesKey("emergency_number")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_FAILED_ATTEMPTS = intPreferencesKey("pin_failed_attempts")
        val PIN_LOCKOUT_UNTIL = longPreferencesKey("pin_lockout_until")
        val VISIBLE_HOME_BUTTONS = stringSetPreferencesKey("visible_home_buttons")
        val ALLOWED_APPS = stringSetPreferencesKey("allowed_apps")
        val CONTACTS_JSON = stringPreferencesKey("contacts_json")
    }

    /** Flujo reactivo con la configuración general del launcher. */
    val configFlow: Flow<LauncherConfig> = context.dataStore.data.map { prefs ->
        val rawButtons = prefs[Keys.VISIBLE_HOME_BUTTONS]
        val visibleButtons = if (rawButtons == null) {
            HomeActionId.entries.toSet()
        } else {
            rawButtons.mapNotNull { name ->
                runCatching { HomeActionId.valueOf(name) }.getOrNull()
            }.toSet()
        }

        LauncherConfig(
            darkTheme = prefs[Keys.DARK_THEME] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            emergencyNumber = prefs[Keys.EMERGENCY_NUMBER]?.takeIf { it.isNotBlank() } ?: "112",
            hasPinConfigured = !prefs[Keys.PIN_HASH].isNullOrEmpty() && !prefs[Keys.PIN_SALT].isNullOrEmpty(),
            visibleButtons = visibleButtons
        )
    }

    /** Flujo reactivo con la lista de contactos favoritos. */
    val contactsFlow: Flow<List<SeniorContact>> = context.dataStore.data.map { prefs ->
        val rawJson = prefs[Keys.CONTACTS_JSON] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<SeniorContact>>(rawJson) }.getOrElse { emptyList() }
    }

    /** Flujo reactivo con el conjunto de packageNames permitidos por el cuidador. */
    val allowedAppsFlow: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.ALLOWED_APPS] ?: emptySet()
    }

    /** Cambia entre tema claro y tema oscuro de alto contraste. */
    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    /** Marca el asistente inicial del cuidador como completado o pendiente. */
    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    /** Actualiza el número de llamada de emergencia (por defecto 112). */
    suspend fun setEmergencyNumber(number: String) {
        val cleaned = number.trim().ifEmpty { "112" }
        context.dataStore.edit { it[Keys.EMERGENCY_NUMBER] = cleaned }
    }

    /** Guarda los botones visibles en la pantalla principal. */
    suspend fun setVisibleHomeButtons(buttons: Set<HomeActionId>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.VISIBLE_HOME_BUTTONS] = buttons.map { it.name }.toSet()
        }
    }

    /** Guarda el conjunto de aplicaciones permitidas para el usuario senior. */
    suspend fun setAllowedApps(packageNames: Set<String>) {
        context.dataStore.edit { it[Keys.ALLOWED_APPS] = packageNames }
    }

    /** Guarda la lista completa de contactos favoritos serializada en JSON. */
    suspend fun saveContacts(contacts: List<SeniorContact>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CONTACTS_JSON] = json.encodeToString(contacts)
        }
    }

    /**
     * Configura o actualiza el PIN de 4 dígitos generando una nueva sal aleatoria
     * y reiniciando cualquier bloqueo previo.
     */
    suspend fun setPin(newPin: String) {
        require(PinSecurityHelper.isValidPinFormat(newPin)) {
            "El PIN debe tener exactamente 4 dígitos."
        }
        val salt = PinSecurityHelper.generateSalt()
        val hash = PinSecurityHelper.hashPin(newPin, salt)
        context.dataStore.edit { prefs ->
            prefs[Keys.PIN_SALT] = salt
            prefs[Keys.PIN_HASH] = hash
            prefs[Keys.PIN_FAILED_ATTEMPTS] = 0
            prefs[Keys.PIN_LOCKOUT_UNTIL] = 0L
        }
    }

    /**
     * Comprueba si actualmente existe un bloqueo temporal activo por intentos fallidos.
     */
    suspend fun getRemainingLockoutSeconds(nowMillis: Long = System.currentTimeMillis()): Int {
        val prefs = context.dataStore.data.first()
        val lockoutUntil = prefs[Keys.PIN_LOCKOUT_UNTIL] ?: 0L
        return PinSecurityHelper.remainingLockoutSeconds(lockoutUntil, nowMillis)
    }

    /**
     * Verifica el PIN introducido respetando el bloqueo de 30s tras 3 intentos fallidos.
     */
    suspend fun verifyPin(
        inputPin: String,
        nowMillis: Long = System.currentTimeMillis()
    ): PinVerificationResult {
        var result: PinVerificationResult = PinVerificationResult.NotConfigured

        context.dataStore.edit { prefs ->
            val storedHash = prefs[Keys.PIN_HASH].orEmpty()
            val storedSalt = prefs[Keys.PIN_SALT].orEmpty()
            if (storedHash.isEmpty() || storedSalt.isEmpty()) {
                result = PinVerificationResult.NotConfigured
                return@edit
            }

            val lockoutUntil = prefs[Keys.PIN_LOCKOUT_UNTIL] ?: 0L
            val remainingLock = PinSecurityHelper.remainingLockoutSeconds(lockoutUntil, nowMillis)
            if (remainingLock > 0) {
                result = PinVerificationResult.LockedOut(remainingLock)
                return@edit
            }

            if (PinSecurityHelper.matches(inputPin, storedHash, storedSalt)) {
                prefs[Keys.PIN_FAILED_ATTEMPTS] = 0
                prefs[Keys.PIN_LOCKOUT_UNTIL] = 0L
                result = PinVerificationResult.Success
            } else {
                val previousAttempts = if (lockoutUntil > 0L) 0 else (prefs[Keys.PIN_FAILED_ATTEMPTS] ?: 0)
                val newAttempts = previousAttempts + 1
                if (newAttempts >= PinSecurityHelper.MAX_FAILED_ATTEMPTS) {
                    prefs[Keys.PIN_FAILED_ATTEMPTS] = 0
                    prefs[Keys.PIN_LOCKOUT_UNTIL] = nowMillis + PinSecurityHelper.LOCKOUT_DURATION_MS
                    val lockSec = (PinSecurityHelper.LOCKOUT_DURATION_MS / 1000L).toInt()
                    result = PinVerificationResult.LockedOut(lockSec)
                } else {
                    prefs[Keys.PIN_FAILED_ATTEMPTS] = newAttempts
                    prefs[Keys.PIN_LOCKOUT_UNTIL] = 0L
                    result = PinVerificationResult.Invalid(
                        attemptsRemaining = PinSecurityHelper.MAX_FAILED_ATTEMPTS - newAttempts
                    )
                }
            }
        }

        return result
    }

    /**
     * Restablece toda la configuración a los valores iniciales de fábrica.
     */
    suspend fun resetAll() {
        context.dataStore.edit { it.clear() }
    }
}
