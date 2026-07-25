package com.magec.runtime.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.magecDataStore: DataStore<Preferences> by preferencesDataStore(name = "magec_settings")

class SettingsDataStore(private val context: Context) {

    suspend fun putString(key: String, value: String) {
        context.magecDataStore.edit { prefs ->
            prefs[stringPreferencesKey(key)] = value
        }
    }

    suspend fun putLong(key: String, value: Long) {
        context.magecDataStore.edit { prefs ->
            prefs[longPreferencesKey(key)] = value
        }
    }

    suspend fun putBoolean(key: String, value: Boolean) {
        context.magecDataStore.edit { prefs ->
            prefs[booleanPreferencesKey(key)] = value
        }
    }

    fun getString(key: String, default: String = ""): Flow<String> {
        return context.magecDataStore.data.map { prefs ->
            prefs[stringPreferencesKey(key)] ?: default
        }
    }

    fun getLong(key: String, default: Long = 0L): Flow<Long> {
        return context.magecDataStore.data.map { prefs ->
            prefs[longPreferencesKey(key)] ?: default
        }
    }

    fun getBoolean(key: String, default: Boolean = false): Flow<Boolean> {
        return context.magecDataStore.data.map { prefs ->
            prefs[booleanPreferencesKey(key)] ?: default
        }
    }

    suspend fun putInt(key: String, value: Int) {
        context.magecDataStore.edit { prefs ->
            prefs[intPreferencesKey(key)] = value
        }
    }

    fun getInt(key: String, default: Int = 0): Flow<Int> {
        return context.magecDataStore.data.map { prefs ->
            prefs[intPreferencesKey(key)] ?: default
        }
    }
}