package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "credigestor_settings")

data class NotificationPreferences(
    val autoNotificationsEnabled: Boolean = true,
    val leadDaysBeforeDue: Int = 2,
    val notifyOnOverdue: Boolean = true,
    val currencySymbol: String = "$"
)

class NotificationPreferencesRepository(private val context: Context) {

    private object Keys {
        val AUTO_ENABLED = booleanPreferencesKey("auto_notifications_enabled")
        val LEAD_DAYS = intPreferencesKey("lead_days_before_due")
        val NOTIFY_OVERDUE = booleanPreferencesKey("notify_on_overdue")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
    }

    val preferencesFlow: Flow<NotificationPreferences> = context.dataStore.data.map { prefs ->
        NotificationPreferences(
            autoNotificationsEnabled = prefs[Keys.AUTO_ENABLED] ?: true,
            leadDaysBeforeDue = (prefs[Keys.LEAD_DAYS] ?: 2).coerceIn(1, 5),
            notifyOnOverdue = prefs[Keys.NOTIFY_OVERDUE] ?: true,
            currencySymbol = prefs[Keys.CURRENCY_SYMBOL] ?: "$"
        )
    }

    suspend fun getSnapshot(): NotificationPreferences = preferencesFlow.first()

    suspend fun setAutoNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_ENABLED] = enabled }
    }

    suspend fun setLeadDaysBeforeDue(days: Int) {
        context.dataStore.edit { it[Keys.LEAD_DAYS] = days.coerceIn(1, 5) }
    }

    suspend fun setNotifyOnOverdue(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFY_OVERDUE] = enabled }
    }

    suspend fun setCurrencySymbol(symbol: String) {
        context.dataStore.edit { it[Keys.CURRENCY_SYMBOL] = symbol.ifBlank { "$" } }
    }
}
