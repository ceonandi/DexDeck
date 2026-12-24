package com.dexdeck.app.data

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
import kotlin.random.Random

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "dexdeck_prefs")

enum class AppMode {
    UNSET, HOST, CLIENT
}

class AppPreferences(private val context: Context) {

    private object Keys {
        val MODE = stringPreferencesKey("mode")
        val PIN = stringPreferencesKey("pin")
        val HOST_IP = stringPreferencesKey("host_ip")
        val HOST_PORT = intPreferencesKey("host_port")
        val LAST_PIN = stringPreferencesKey("last_pin")
        val SERVER_RUNNING = booleanPreferencesKey("server_running")
    }

    val modeFlow: Flow<AppMode> = context.dataStore.data.map { prefs ->
        when (prefs[Keys.MODE]) {
            "HOST" -> AppMode.HOST
            "CLIENT" -> AppMode.CLIENT
            else -> AppMode.UNSET
        }
    }

    val pinFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.PIN] ?: "0000"
    }

    val hostIpFlow: Flow<String> = context.dataStore.data.map { it[Keys.HOST_IP] ?: "" }
    val hostPortFlow: Flow<Int> = context.dataStore.data.map { it[Keys.HOST_PORT] ?: 8765 }
    val lastPinFlow: Flow<String> = context.dataStore.data.map { it[Keys.LAST_PIN] ?: "" }
    val serverRunningFlow: Flow<Boolean> = context.dataStore.data.map { it[Keys.SERVER_RUNNING] ?: false }

    suspend fun ensurePin(): String {
        val existing = context.dataStore.data.first()[Keys.PIN]
        if (!existing.isNullOrBlank()) return existing
        val pin = generateDefaultPin()
        context.dataStore.edit { it[Keys.PIN] = pin }
        return pin
    }

    suspend fun setMode(mode: AppMode) {
        context.dataStore.edit { it[Keys.MODE] = mode.name }
    }

    suspend fun setPin(pin: String) {
        context.dataStore.edit { it[Keys.PIN] = pin }
    }

    suspend fun setHostConnection(ip: String, port: Int, pin: String) {
        context.dataStore.edit {
            it[Keys.HOST_IP] = ip
            it[Keys.HOST_PORT] = port
            it[Keys.LAST_PIN] = pin
        }
    }

    suspend fun setServerRunning(running: Boolean) {
        context.dataStore.edit { it[Keys.SERVER_RUNNING] = running }
    }

    companion object {
        fun generateDefaultPin(): String {
            return Random.nextInt(1000, 9999).toString()
        }
    }
}
