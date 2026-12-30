package com.motologic.garage.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.garageDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "motologic_garage_prefs",
)

data class GaragePreferencesState(
    val reminderEnabled: Boolean = DEFAULT_REMINDER_ENABLED,
    val reminderThresholdPercent: Int = DEFAULT_REMINDER_THRESHOLD_PERCENT,
    val lastSyncedAtMillis: Long = DEFAULT_LAST_SYNCED_AT_MILLIS,
    val seenHistoryEventIds: Set<String> = emptySet(),
) {
    companion object {
        const val DEFAULT_REMINDER_ENABLED = true
        const val DEFAULT_REMINDER_THRESHOLD_PERCENT = 30
        const val DEFAULT_LAST_SYNCED_AT_MILLIS = 0L
    }
}

interface GaragePreferencesStore {
    val preferencesFlow: Flow<GaragePreferencesState>
    val reminderEnabled: Flow<Boolean>
    val reminderThresholdPercent: Flow<Int>
    val lastSyncedAtMillis: Flow<Long>

    suspend fun setReminderEnabled(enabled: Boolean)
    suspend fun setReminderThresholdPercent(thresholdPercent: Int)
    suspend fun setLastSyncedAtMillis(timestampMillis: Long)
    suspend fun markHistoryEventsSeen(eventIds: Set<String>) = Unit
}

class GaragePreferences(
    context: Context,
) : GaragePreferencesStore {

    private val dataStore: DataStore<Preferences> = context.applicationContext.garageDataStore

    private object Keys {
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_THRESHOLD_PERCENT = intPreferencesKey("reminder_threshold_percent")
        val LAST_SYNCED_AT_MILLIS = longPreferencesKey("last_synced_at_millis")
        val SEEN_HISTORY_EVENT_IDS = stringSetPreferencesKey("seen_history_event_ids")
    }

    override val preferencesFlow: Flow<GaragePreferencesState> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            GaragePreferencesState(
                reminderEnabled = prefs[Keys.REMINDER_ENABLED]
                    ?: GaragePreferencesState.DEFAULT_REMINDER_ENABLED,
                reminderThresholdPercent = (prefs[Keys.REMINDER_THRESHOLD_PERCENT]
                    ?: GaragePreferencesState.DEFAULT_REMINDER_THRESHOLD_PERCENT)
                    .coerceIn(5, 50),
                lastSyncedAtMillis = prefs[Keys.LAST_SYNCED_AT_MILLIS]
                    ?: GaragePreferencesState.DEFAULT_LAST_SYNCED_AT_MILLIS,
                seenHistoryEventIds = prefs[Keys.SEEN_HISTORY_EVENT_IDS] ?: emptySet(),
            )
        }

    override val reminderEnabled: Flow<Boolean> = preferencesFlow.map { it.reminderEnabled }

    override val reminderThresholdPercent: Flow<Int> = preferencesFlow.map { it.reminderThresholdPercent }

    override val lastSyncedAtMillis: Flow<Long> = preferencesFlow.map { it.lastSyncedAtMillis }

    override suspend fun setReminderEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.REMINDER_ENABLED] = enabled
        }
    }

    override suspend fun setReminderThresholdPercent(thresholdPercent: Int) {
        val clamped = thresholdPercent.coerceIn(5, 50)
        dataStore.edit { prefs ->
            prefs[Keys.REMINDER_THRESHOLD_PERCENT] = clamped
        }
    }

    override suspend fun setLastSyncedAtMillis(timestampMillis: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_SYNCED_AT_MILLIS] = timestampMillis.coerceAtLeast(0L)
        }
    }

    override suspend fun markHistoryEventsSeen(eventIds: Set<String>) {
        if (eventIds.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.SEEN_HISTORY_EVENT_IDS] ?: emptySet()
            prefs[Keys.SEEN_HISTORY_EVENT_IDS] = (current + eventIds).take(500).toSet()
        }
    }
}
