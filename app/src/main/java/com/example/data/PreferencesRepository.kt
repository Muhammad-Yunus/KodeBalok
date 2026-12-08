package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.model.Esp32Board
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "blockoli_prefs")

data class UserSettings(
    val nickname: String = "",
    val board: Esp32Board = Esp32Board.ESP32_DEVKIT,
    val compilerServerUrl: String = BuildConfig.COMPILER_SERVER_URL,
    val compilerApiKey: String = BuildConfig.COMPILER_API_KEY,
    val lastEspIp: String = "192.168.4.1",
    val lastEspHttpPort: String = "80",
    val lastOtaPort: String = "3232",
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val NICKNAME = stringPreferencesKey("nickname")
        val BOARD = stringPreferencesKey("board")
        val COMPILER_URL = stringPreferencesKey("compiler_url")
        val COMPILER_API_KEY = stringPreferencesKey("compiler_api_key")
        val ESP_IP = stringPreferencesKey("esp_ip")
        val ESP_HTTP_PORT = stringPreferencesKey("esp_http_port")
        val OTA_PORT = stringPreferencesKey("ota_port")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val boardName = prefs[Keys.BOARD] ?: Esp32Board.ESP32_DEVKIT.name
        UserSettings(
            nickname = prefs[Keys.NICKNAME] ?: "",
            board = Esp32Board.entries.firstOrNull { it.name == boardName } ?: Esp32Board.ESP32_DEVKIT,
            compilerServerUrl = prefs[Keys.COMPILER_URL] ?: BuildConfig.COMPILER_SERVER_URL,
            compilerApiKey = prefs[Keys.COMPILER_API_KEY] ?: BuildConfig.COMPILER_API_KEY,
            lastEspIp = prefs[Keys.ESP_IP] ?: "192.168.4.1",
            lastEspHttpPort = prefs[Keys.ESP_HTTP_PORT] ?: "80",
            lastOtaPort = prefs[Keys.OTA_PORT] ?: "3232",
        )
    }

    suspend fun setNickname(nickname: String) {
        context.dataStore.edit { it[Keys.NICKNAME] = nickname.trim() }
    }

    suspend fun setBoard(board: Esp32Board) {
        context.dataStore.edit { it[Keys.BOARD] = board.name }
    }

    suspend fun setCompilerUrl(url: String) {
        context.dataStore.edit { it[Keys.COMPILER_URL] = url.trim() }
    }

    suspend fun setCompilerConfig(url: String, apiKey: String) {
        context.dataStore.edit {
            it[Keys.COMPILER_URL] = url.trim()
            it[Keys.COMPILER_API_KEY] = apiKey.trim()
        }
    }

    suspend fun setEspEndpoint(ip: String, httpPort: String, otaPort: String) {
        context.dataStore.edit {
            it[Keys.ESP_IP] = ip.trim()
            it[Keys.ESP_HTTP_PORT] = httpPort.trim().ifBlank { "80" }
            it[Keys.OTA_PORT] = otaPort.trim().ifBlank { "3232" }
        }
    }
}
