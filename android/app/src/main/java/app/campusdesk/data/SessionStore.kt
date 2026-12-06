package app.campusdesk.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.sessionDataStore by preferencesDataStore(name = "campus_session")

sealed interface SessionState {
    data object Unknown : SessionState
    data object SignedOut : SessionState
    data class SignedIn(val token: String, val name: String, val email: String) : SessionState
}

class SessionStore(private val context: Context) {
    val state: Flow<SessionState> = context.sessionDataStore.data
        .map { prefs ->
            val token = prefs[Keys.TOKEN]
            if (token.isNullOrBlank()) {
                SessionState.SignedOut
            } else {
                SessionState.SignedIn(
                    token = token,
                    name = prefs[Keys.NAME].orEmpty(),
                    email = prefs[Keys.EMAIL].orEmpty(),
                )
            }
        }
        .catch { error ->
            if (error is IOException) emit(SessionState.SignedOut) else throw error
        }

    suspend fun token(): String? = context.sessionDataStore.data.first()[Keys.TOKEN]?.takeIf { it.isNotBlank() }

    suspend fun baseUrl(): String = context.sessionDataStore.data.first()[Keys.BASE] ?: EMULATOR

    suspend fun rememberBase(url: String) {
        context.sessionDataStore.edit { it[Keys.BASE] = url }
    }

    suspend fun save(token: String, name: String, email: String, baseUrl: String) {
        context.sessionDataStore.edit {
            it[Keys.TOKEN] = token
            it[Keys.NAME] = name
            it[Keys.EMAIL] = email
            it[Keys.BASE] = baseUrl
        }
    }

    suspend fun rememberName(name: String) {
        context.sessionDataStore.edit { it[Keys.NAME] = name }
    }

    suspend fun clearAuth() {
        context.sessionDataStore.edit {
            it.remove(Keys.TOKEN)
            it.remove(Keys.NAME)
            it.remove(Keys.EMAIL)
        }
    }

    private object Keys {
        val TOKEN = stringPreferencesKey("token")
        val NAME = stringPreferencesKey("name")
        val EMAIL = stringPreferencesKey("email")
        val BASE = stringPreferencesKey("base_url")
    }

    companion object {
        const val EMULATOR = "http://10.0.2.2:8741"
        const val USB = "http://127.0.0.1:8741"
    }
}
