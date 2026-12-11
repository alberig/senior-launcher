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
import com.seniorlauncher.data.model.SeniorAlarm
import com.seniorlauncher.data.model.SeniorContact
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(name = "senior_launcher_prefs")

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
        val ONBOARDING_STEP = intPreferencesKey("onboarding_step")
        val EMERGENCY_NUMBER = stringPreferencesKey("emergency_number")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_FAILED_ATTEMPTS = intPreferencesKey("pin_failed_attempts")
        val PIN_LOCKOUT_UNTIL = longPreferencesKey("pin_lockout_until")
        val LAST_MISSED_CALLS_CLEARED = longPreferencesKey("last_missed_calls_cleared")
        val VISIBLE_HOME_BUTTONS = stringSetPreferencesKey("visible_home_buttons")
        val HOME_BUTTON_ORDER = stringPreferencesKey("home_button_order")
        val ALLOWED_APPS = stringSetPreferencesKey("allowed_apps")
        val CONTACTS_JSON = stringPreferencesKey("contacts_json")
        val OTHER_CONTACTS_JSON = stringPreferencesKey("other_contacts_json")
        val SIMPLE_WHATSAPP_ENABLED = booleanPreferencesKey("simple_whatsapp_enabled")
        val ALLOW_GROUP_REPLY_VOICE = booleanPreferencesKey("allow_group_reply_voice")
        val CUSTOM_IN_CALL_UI_ENABLED = booleanPreferencesKey("custom_in_call_ui_enabled")
        val SAVED_ALARMS_JSON = stringPreferencesKey("saved_alarms_json")
        val CAREGIVER_SMS_REPORT_ENABLED = booleanPreferencesKey("caregiver_sms_report_enabled")
        val CAREGIVER_SMS_TARGET_PHONE = stringPreferencesKey("caregiver_sms_target_phone")
        val LAST_CAREGIVER_REPORT_EPOCH_DAY = longPreferencesKey("last_caregiver_report_epoch_day")
        val PORTAL_BASE_URL = stringPreferencesKey("portal_base_url")
        val PORTAL_API_KEY = stringPreferencesKey("portal_api_key")
        val PORTAL_DEVICE_ID = stringPreferencesKey("portal_device_id")
        val PORTAL_CONFIG_REVISION = longPreferencesKey("portal_config_revision")
        val USE_HOMELAB_WHATSAPP_BRIDGE = booleanPreferencesKey("use_homelab_whatsapp_bridge")
    }

    /** Flujo reactivo con la configuración general del launcher. */
    val configFlow: Flow<LauncherConfig> = context.launcherDataStore.data.map { prefs ->
        val rawButtons = prefs[Keys.VISIBLE_HOME_BUTTONS]
        val visibleButtons = if (rawButtons == null) {
            HomeActionId.entries.toSet()
        } else {
            rawButtons.mapNotNull { name ->
                runCatching { HomeActionId.valueOf(name) }.getOrNull()
            }.toSet()
        }

        val rawOrder = prefs[Keys.HOME_BUTTON_ORDER]
        val parsedOrder = rawOrder
            ?.split(",")
            ?.mapNotNull { name -> runCatching { HomeActionId.valueOf(name.trim()) }.getOrNull() }
            ?.distinct()
            .orEmpty()
        val fullOrder = parsedOrder + HomeActionId.entries.filterNot { it in parsedOrder }

        LauncherConfig(
            darkTheme = prefs[Keys.DARK_THEME] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            onboardingStep = (prefs[Keys.ONBOARDING_STEP] ?: 1).coerceIn(1, 5),
            emergencyNumber = prefs[Keys.EMERGENCY_NUMBER]?.takeIf { it.isNotBlank() } ?: "112",
            hasPinConfigured = !prefs[Keys.PIN_HASH].isNullOrEmpty() && !prefs[Keys.PIN_SALT].isNullOrEmpty(),
            visibleButtons = visibleButtons,
            buttonOrder = fullOrder,
            simpleWhatsAppEnabled = prefs[Keys.SIMPLE_WHATSAPP_ENABLED] ?: true,
            allowGroupReplyByVoice = prefs[Keys.ALLOW_GROUP_REPLY_VOICE] ?: false,
            customInCallUiEnabled = prefs[Keys.CUSTOM_IN_CALL_UI_ENABLED] ?: true,
            caregiverSmsReportEnabled = prefs[Keys.CAREGIVER_SMS_REPORT_ENABLED] ?: true,
            caregiverSmsTargetPhone = prefs[Keys.CAREGIVER_SMS_TARGET_PHONE].orEmpty(),
            lastCaregiverReportEpochDay = prefs[Keys.LAST_CAREGIVER_REPORT_EPOCH_DAY] ?: 0L,
            portalBaseUrl = prefs[Keys.PORTAL_BASE_URL]?.takeIf { it.isNotBlank() } ?: "https://cuidador.patunet.eu",
            portalApiKey = prefs[Keys.PORTAL_API_KEY].orEmpty(),
            portalDeviceId = prefs[Keys.PORTAL_DEVICE_ID]?.takeIf { it.isNotBlank() } ?: "mama",
            portalConfigRevision = prefs[Keys.PORTAL_CONFIG_REVISION] ?: 0L,
            useHomelabWhatsAppBridge = prefs[Keys.USE_HOMELAB_WHATSAPP_BRIDGE] ?: false
        )
    }

    suspend fun savePortalSettings(
        baseUrl: String,
        apiKey: String,
        useBridge: Boolean,
        deviceId: String = "mama"
    ) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.PORTAL_BASE_URL] = baseUrl.trim()
            prefs[Keys.PORTAL_API_KEY] = apiKey.trim()
            prefs[Keys.PORTAL_DEVICE_ID] = deviceId.trim().ifBlank { "mama" }
            prefs[Keys.USE_HOMELAB_WHATSAPP_BRIDGE] = useBridge
        }
    }

    suspend fun setPortalConfigRevision(revision: Long) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.PORTAL_CONFIG_REVISION] = revision
        }
    }

    /**
     * Aplica la configuración remota recibida del Portal del Cuidador.
     * Nunca sobrescribe `emergencyNumber` sin confirmación local en el Modo Cuidador.
     */
    suspend fun applyRemoteConfig(configJson: String, revision: Long): Boolean {
        val obj = runCatching {
            json.decodeFromString<kotlinx.serialization.json.JsonObject>(configJson)
        }.getOrNull() ?: return false

        context.launcherDataStore.edit { prefs ->
            obj["darkTheme"]?.let { elem ->
                (elem as? kotlinx.serialization.json.JsonPrimitive)?.content?.toBooleanStrictOrNull()?.let {
                    prefs[Keys.DARK_THEME] = it
                }
            }
            obj["simpleWhatsAppEnabled"]?.let { elem ->
                (elem as? kotlinx.serialization.json.JsonPrimitive)?.content?.toBooleanStrictOrNull()?.let {
                    prefs[Keys.SIMPLE_WHATSAPP_ENABLED] = it
                }
            }
            obj["allowGroupReplyByVoice"]?.let { elem ->
                (elem as? kotlinx.serialization.json.JsonPrimitive)?.content?.toBooleanStrictOrNull()?.let {
                    prefs[Keys.ALLOW_GROUP_REPLY_VOICE] = it
                }
            }
            obj["customInCallUiEnabled"]?.let { elem ->
                (elem as? kotlinx.serialization.json.JsonPrimitive)?.content?.toBooleanStrictOrNull()?.let {
                    prefs[Keys.CUSTOM_IN_CALL_UI_ENABLED] = it
                }
            }
            obj["caregiverSmsReportEnabled"]?.let { elem ->
                (elem as? kotlinx.serialization.json.JsonPrimitive)?.content?.toBooleanStrictOrNull()?.let {
                    prefs[Keys.CAREGIVER_SMS_REPORT_ENABLED] = it
                }
            }
            obj["caregiverSmsTargetPhone"]?.let { elem ->
                (elem as? kotlinx.serialization.json.JsonPrimitive)?.content?.let {
                    prefs[Keys.CAREGIVER_SMS_TARGET_PHONE] = it.trim()
                }
            }
            obj["useHomelabWhatsAppBridge"]?.let { elem ->
                (elem as? kotlinx.serialization.json.JsonPrimitive)?.content?.toBooleanStrictOrNull()?.let {
                    prefs[Keys.USE_HOMELAB_WHATSAPP_BRIDGE] = it
                }
            }
            (obj["visibleButtons"] as? kotlinx.serialization.json.JsonArray)?.let { arr ->
                val set = arr.mapNotNull {
                    (it as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim()?.takeIf { s -> s.isNotEmpty() }
                }.toSet()
                if (set.isNotEmpty()) {
                    prefs[Keys.VISIBLE_HOME_BUTTONS] = set
                }
            }
            (obj["contacts"] as? kotlinx.serialization.json.JsonArray)?.let { arr ->
                val parsed = runCatching {
                    json.decodeFromString<List<SeniorContact>>(arr.toString())
                }.getOrNull()
                if (parsed != null) {
                    prefs[Keys.CONTACTS_JSON] = json.encodeToString(parsed)
                }
            }
            prefs[Keys.PORTAL_CONFIG_REVISION] = revision
        }
        return true
    }

    /** Flujo reactivo con la lista de contactos favoritos. */
    val contactsFlow: Flow<List<SeniorContact>> = context.launcherDataStore.data.map { prefs ->
        val rawJson = prefs[Keys.CONTACTS_JSON] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<SeniorContact>>(rawJson) }.getOrElse { emptyList() }
    }

    /** Flujo reactivo con la lista de otros contactos (menos frecuentes predefinidos). */
    val otherContactsFlow: Flow<List<SeniorContact>> = context.launcherDataStore.data.map { prefs ->
        val rawJson = prefs[Keys.OTHER_CONTACTS_JSON] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<SeniorContact>>(rawJson) }.getOrElse { emptyList() }
    }

    /** Flujo reactivo con el conjunto de packageNames permitidos por el cuidador. */
    val allowedAppsFlow: Flow<Set<String>> = context.launcherDataStore.data.map { prefs ->
        prefs[Keys.ALLOWED_APPS] ?: emptySet()
    }

    /** Marca de tiempo hasta la cual el usuario ya revisó o descartó las llamadas perdidas. */
    val lastMissedCallsClearedFlow: Flow<Long> = context.launcherDataStore.data.map { prefs ->
        prefs[Keys.LAST_MISSED_CALLS_CLEARED] ?: 0L
    }

    /** Descarta los avisos de llamadas perdidas anteriores al instante indicado. */
    suspend fun setLastMissedCallsCleared(timestampMillis: Long = System.currentTimeMillis()) {
        context.launcherDataStore.edit { it[Keys.LAST_MISSED_CALLS_CLEARED] = timestampMillis }
    }

    suspend fun setCaregiverSmsReportEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.CAREGIVER_SMS_REPORT_ENABLED] = enabled }
    }

    suspend fun setCaregiverSmsTargetPhone(phone: String) {
        context.launcherDataStore.edit { it[Keys.CAREGIVER_SMS_TARGET_PHONE] = phone.trim() }
    }

    suspend fun setLastCaregiverReportEpochDay(epochDay: Long) {
        context.launcherDataStore.edit { it[Keys.LAST_CAREGIVER_REPORT_EPOCH_DAY] = epochDay }
    }

    /** Cambia entre tema claro y tema oscuro de alto contraste. */
    suspend fun setDarkTheme(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    /** Habilita o deshabilita la pantalla simplificada de WhatsApp. */
    suspend fun setSimpleWhatsAppEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.SIMPLE_WHATSAPP_ENABLED] = enabled }
    }

    /** Permite o bloquea la respuesta por voz en mensajes de grupos de WhatsApp. */
    suspend fun setAllowGroupReplyByVoice(allowed: Boolean) {
        context.launcherDataStore.edit { it[Keys.ALLOW_GROUP_REPLY_VOICE] = allowed }
    }

    /** Activa o desactiva la pantalla propia simplificada de llamadas entrantes. */
    suspend fun setCustomInCallUiEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.CUSTOM_IN_CALL_UI_ENABLED] = enabled }
    }

    /** Marca el asistente inicial del cuidador como completado o pendiente. */
    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.launcherDataStore.edit {
            it[Keys.ONBOARDING_COMPLETED] = completed
            it[Keys.ONBOARDING_STEP] = 1
        }
    }

    /** Guarda el paso actual del asistente inicial para no perder el progreso. */
    suspend fun setOnboardingStep(step: Int) {
        context.launcherDataStore.edit {
            it[Keys.ONBOARDING_STEP] = step.coerceIn(1, 5)
        }
    }

    /** Actualiza el número de llamada de emergencia (por defecto 112). */
    suspend fun setEmergencyNumber(number: String) {
        val cleaned = number.trim().ifEmpty { "112" }
        context.launcherDataStore.edit { it[Keys.EMERGENCY_NUMBER] = cleaned }
    }

    /** Guarda los botones visibles en la pantalla principal. */
    suspend fun setVisibleHomeButtons(buttons: Set<HomeActionId>) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.VISIBLE_HOME_BUTTONS] = buttons.map { it.name }.toSet()
        }
    }

    /** Guarda el orden personalizado de los botones de la pantalla principal. */
    suspend fun setHomeButtonOrder(order: List<HomeActionId>) {
        val fullOrder = order.distinct() + HomeActionId.entries.filterNot { it in order }
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.HOME_BUTTON_ORDER] = fullOrder.joinToString(",") { it.name }
        }
    }

    /** Guarda el conjunto de aplicaciones permitidas para el usuario senior. */
    suspend fun setAllowedApps(packageNames: Set<String>) {
        context.launcherDataStore.edit { it[Keys.ALLOWED_APPS] = packageNames }
    }

    /** Guarda la lista completa de contactos favoritos serializada en JSON. */
    suspend fun saveContacts(contacts: List<SeniorContact>) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.CONTACTS_JSON] = json.encodeToString(contacts)
        }
    }

    /** Guarda la lista de otros contactos serializada en JSON. */
    suspend fun saveOtherContacts(contacts: List<SeniorContact>) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.OTHER_CONTACTS_JSON] = json.encodeToString(contacts)
        }
    }

    /**
     * Configura o actualiza el PIN de 4 dígitos generando una nueva sal aleatoria.
     */
    suspend fun setPin(newPin: String) {
        require(PinSecurityHelper.isValidPinFormat(newPin)) {
            "El PIN debe tener exactamente 4 dígitos."
        }
        val salt = PinSecurityHelper.generateSalt()
        val hash = PinSecurityHelper.hashPin(newPin, salt)

        context.launcherDataStore.edit { prefs ->
            prefs[Keys.PIN_SALT] = salt
            prefs[Keys.PIN_HASH] = hash
            // Limpieza segura de la clave antigua de recuperación si existía previamente
            prefs.remove(stringPreferencesKey("pin_recovery_code"))
            prefs[Keys.PIN_FAILED_ATTEMPTS] = 0
            prefs[Keys.PIN_LOCKOUT_UNTIL] = 0L
        }
    }

    /**
     * Comprueba si actualmente existe un bloqueo temporal activo por intentos fallidos.
     */
    suspend fun getRemainingLockoutSeconds(nowMillis: Long = System.currentTimeMillis()): Int {
        val prefs = context.launcherDataStore.data.first()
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

        context.launcherDataStore.edit { prefs ->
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

    val savedAlarmsFlow: Flow<List<SeniorAlarm>> = context.launcherDataStore.data.map { prefs ->
        val raw = prefs[Keys.SAVED_ALARMS_JSON]
        if (raw.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching { json.decodeFromString<List<SeniorAlarm>>(raw) }.getOrDefault(emptyList())
        }
    }

    suspend fun saveAlarms(alarms: List<SeniorAlarm>) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.SAVED_ALARMS_JSON] = json.encodeToString(alarms)
        }
    }

    suspend fun addOrUpdateAlarm(hour: Int, minute: Int, label: String = "Alarma"): SeniorAlarm {
        val current = savedAlarmsFlow.first()
        val existingIndex = current.indexOfFirst { it.hour == hour && it.minute == minute }
        val updatedList = current.toMutableList()
        val alarm = if (existingIndex >= 0) {
            val updated = current[existingIndex].copy(isEnabled = true, label = label)
            updatedList[existingIndex] = updated
            updated
        } else {
            val newAlarm = SeniorAlarm(
                id = "${hour}_${minute}_${System.currentTimeMillis()}",
                hour = hour,
                minute = minute,
                isEnabled = true,
                label = label
            )
            updatedList.add(newAlarm)
            newAlarm
        }
        val sorted = updatedList.sortedWith(compareBy({ it.hour }, { it.minute }))
        saveAlarms(sorted)
        return alarm
    }

    suspend fun toggleAlarm(id: String, enabled: Boolean) {
        val current = savedAlarmsFlow.first()
        val updated = current.map {
            if (it.id == id) it.copy(isEnabled = enabled) else it
        }
        saveAlarms(updated)
    }

    suspend fun deleteAlarm(id: String) {
        val current = savedAlarmsFlow.first()
        val updated = current.filterNot { it.id == id }
        saveAlarms(updated)
    }

    /**
     * Devuelve los valores de hash y sal del PIN actual para realizar copias de seguridad.
     */
    suspend fun getPinSecurityData(): Pair<String, String> {
        val prefs = context.launcherDataStore.data.first()
        return Pair(prefs[Keys.PIN_HASH].orEmpty(), prefs[Keys.PIN_SALT].orEmpty())
    }

    /**
     * Restaura los valores de hash y sal del PIN desde una copia de seguridad.
     */
    suspend fun restorePinSecurityData(hash: String, salt: String) {
        if (hash.isNotEmpty() && salt.isNotEmpty()) {
            context.launcherDataStore.edit { prefs ->
                prefs[Keys.PIN_HASH] = hash
                prefs[Keys.PIN_SALT] = salt
                prefs[Keys.PIN_FAILED_ATTEMPTS] = 0
                prefs[Keys.PIN_LOCKOUT_UNTIL] = 0L
            }
        }
    }

    /**
     * Restablece toda la configuración a los valores iniciales de fábrica.
     */
    suspend fun resetAll() {
        context.launcherDataStore.edit { it.clear() }
    }
}
