package com.seniorlauncher.midia.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.seniorlauncher.midia.data.model.CaregiverNote
import com.seniorlauncher.midia.data.model.MedicationIntakeRecord
import com.seniorlauncher.midia.data.model.MiDiaConfig
import com.seniorlauncher.midia.data.model.defaultRadioStations
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.miDiaDataStore: DataStore<Preferences> by preferencesDataStore(name = "mi_dia_prefs")

class MiDiaConfigStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private object Keys {
        val CONFIG_JSON = stringPreferencesKey("config_json")
        val FAVORITE_IDS = stringSetPreferencesKey("favorite_memory_ids")
        val LAST_NOTE_JSON = stringPreferencesKey("last_caregiver_note_json")
        val LAST_TG_UPDATE_ID = longPreferencesKey("last_tg_update_id")
        val BRAIN_DONE_EPOCH_DAYS = stringSetPreferencesKey("brain_done_epoch_days")
        val MEDICATION_HISTORY_JSON = stringPreferencesKey("medication_history_json")
    }

    val configFlow: Flow<MiDiaConfig> = context.miDiaDataStore.data.map { prefs ->
        val raw = prefs[Keys.CONFIG_JSON]
        val parsed = if (raw.isNullOrBlank()) {
            MiDiaConfig()
        } else {
            runCatching { json.decodeFromString<MiDiaConfig>(raw) }.getOrElse { MiDiaConfig() }
        }
        migrateLegacyConfig(parsed)
    }

    /**
     * Actualiza automáticamente enlaces de radio antiguos que dejaron de emitir.
     */
    private fun migrateLegacyConfig(cfg: MiDiaConfig): MiDiaConfig {
        val hasDeadRne = cfg.radioStations.any { it.streamUrl.contains("rtvelivestream.akamaized.net") }
        val fixedStations = if (hasDeadRne) {
            val defaultsById = defaultRadioStations().associateBy { it.id }
            cfg.radioStations.map { st ->
                if (st.streamUrl.contains("rtvelivestream.akamaized.net") && defaultsById.containsKey(st.id)) {
                    defaultsById.getValue(st.id)
                } else {
                    st
                }
            }
        } else {
            cfg.radioStations
        }
        val fixedRss = if (cfg.newsRssUrl.contains("api2.rtve.es/rss/temas_noticias.xml")) {
            "https://www.20minutos.es/rss/"
        } else {
            cfg.newsRssUrl
        }
        return cfg.copy(
            radioStations = fixedStations,
            newsRssUrl = fixedRss
        )
    }

    val favoriteIdsFlow: Flow<Set<String>> = context.miDiaDataStore.data.map { prefs ->
        prefs[Keys.FAVORITE_IDS] ?: emptySet()
    }

    val lastNoteFlow: Flow<CaregiverNote?> = context.miDiaDataStore.data.map { prefs ->
        val raw = prefs[Keys.LAST_NOTE_JSON]
        if (raw.isNullOrBlank()) null
        else runCatching { json.decodeFromString<CaregiverNote>(raw) }.getOrNull()
    }

    val brainDoneEpochDaysFlow: Flow<Set<Long>> = context.miDiaDataStore.data.map { prefs ->
        (prefs[Keys.BRAIN_DONE_EPOCH_DAYS] ?: emptySet()).mapNotNull { it.toLongOrNull() }.toSet()
    }

    val medicationHistoryFlow: Flow<List<MedicationIntakeRecord>> = context.miDiaDataStore.data.map { prefs ->
        val raw = prefs[Keys.MEDICATION_HISTORY_JSON]
        if (raw.isNullOrBlank()) emptyList()
        else runCatching { json.decodeFromString<List<MedicationIntakeRecord>>(raw) }.getOrElse { emptyList() }
    }

    suspend fun recordMedicationTaken(record: MedicationIntakeRecord) {
        context.miDiaDataStore.edit { prefs ->
            val current = prefs[Keys.MEDICATION_HISTORY_JSON]?.let {
                runCatching { json.decodeFromString<List<MedicationIntakeRecord>>(it) }.getOrNull()
            } ?: emptyList()
            // Evitar duplicado para el mismo medicamento el mismo día
            val filtered = current.filterNot {
                it.medicationId == record.medicationId && it.epochDay == record.epochDay
            }
            val updated = (listOf(record) + filtered).take(400)
            prefs[Keys.MEDICATION_HISTORY_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun undoMedicationTaken(medicationId: String, epochDay: Long) {
        context.miDiaDataStore.edit { prefs ->
            val current = prefs[Keys.MEDICATION_HISTORY_JSON]?.let {
                runCatching { json.decodeFromString<List<MedicationIntakeRecord>>(it) }.getOrNull()
            } ?: emptyList()
            val updated = current.filterNot {
                it.medicationId == medicationId && it.epochDay == epochDay
            }
            prefs[Keys.MEDICATION_HISTORY_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun clearMedicationHistory() {
        context.miDiaDataStore.edit { prefs ->
            prefs[Keys.MEDICATION_HISTORY_JSON] = "[]"
        }
    }

    suspend fun markBrainExerciseDone(epochDay: Long): Boolean {
        var newlyCompletedToday = false
        context.miDiaDataStore.edit { prefs ->
            val current = (prefs[Keys.BRAIN_DONE_EPOCH_DAYS] ?: emptySet()).toMutableSet()
            val key = epochDay.toString()
            if (!current.contains(key)) {
                current.add(key)
                newlyCompletedToday = true
            }
            prefs[Keys.BRAIN_DONE_EPOCH_DAYS] = current
        }
        return newlyCompletedToday
    }

    suspend fun getConfig(): MiDiaConfig = configFlow.first()

    suspend fun updateConfig(transform: (MiDiaConfig) -> MiDiaConfig) {
        context.miDiaDataStore.edit { prefs ->
            val current = prefs[Keys.CONFIG_JSON]?.let {
                runCatching { json.decodeFromString<MiDiaConfig>(it) }.getOrNull()
            } ?: MiDiaConfig()
            val updated = transform(current)
            prefs[Keys.CONFIG_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun saveConfig(config: MiDiaConfig) {
        context.miDiaDataStore.edit { prefs ->
            prefs[Keys.CONFIG_JSON] = json.encodeToString(config)
        }
    }

    fun exportConfigJson(config: MiDiaConfig): String = json.encodeToString(config)

    suspend fun importConfigJson(rawJson: String): Result<MiDiaConfig> {
        return runCatching {
            val parsed = json.decodeFromString<MiDiaConfig>(rawJson.trim())
            saveConfig(parsed)
            parsed
        }
    }

    suspend fun toggleFavorite(memoryId: String): Boolean {
        var nowFavorite = false
        context.miDiaDataStore.edit { prefs ->
            val current = (prefs[Keys.FAVORITE_IDS] ?: emptySet()).toMutableSet()
            if (current.contains(memoryId)) {
                current.remove(memoryId)
                nowFavorite = false
            } else {
                current.add(memoryId)
                nowFavorite = true
            }
            prefs[Keys.FAVORITE_IDS] = current
        }
        return nowFavorite
    }

    suspend fun saveCaregiverNote(note: CaregiverNote) {
        context.miDiaDataStore.edit { prefs ->
            prefs[Keys.LAST_NOTE_JSON] = json.encodeToString(note)
            if (note.updateId > 0L) {
                prefs[Keys.LAST_TG_UPDATE_ID] = note.updateId
            }
        }
    }

    suspend fun acknowledgeCaregiverNote() {
        context.miDiaDataStore.edit { prefs ->
            val current = prefs[Keys.LAST_NOTE_JSON]?.let {
                runCatching { json.decodeFromString<CaregiverNote>(it) }.getOrNull()
            } ?: return@edit
            prefs[Keys.LAST_NOTE_JSON] = json.encodeToString(current.copy(acknowledged = true))
        }
    }

    suspend fun getLastTelegramUpdateId(): Long {
        return context.miDiaDataStore.data.first()[Keys.LAST_TG_UPDATE_ID] ?: 0L
    }

    suspend fun setLastTelegramUpdateId(updateId: Long) {
        context.miDiaDataStore.edit { prefs ->
            prefs[Keys.LAST_TG_UPDATE_ID] = updateId
        }
    }
}
