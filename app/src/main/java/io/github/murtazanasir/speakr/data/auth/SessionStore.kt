package io.github.murtazanasir.speakr.data.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class StoredSession(
    val serverUrl: String = "",
    val token: String = "",
    val username: String = "",
    val displayName: String = "",
    val email: String = "",
    val isAdmin: Boolean = false,
    val changesCursor: String? = null,
) {
    val isSignedIn: Boolean get() = serverUrl.isNotBlank() && token.isNotBlank()
}

class SessionStore(context: Context) {
    private val prefs: SharedPreferences = createEncryptedPrefs(context)

    private val _session = MutableStateFlow(read())
    val session: StateFlow<StoredSession> = _session.asStateFlow()

    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        return runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "speakr_secure_session",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }.getOrElse {
            // Fallback for Robolectric/JVM tests where AndroidKeyStore is unavailable.
            context.getSharedPreferences("speakr_secure_session_fallback", Context.MODE_PRIVATE)
        }
    }

    private fun read(): StoredSession = StoredSession(
        serverUrl = prefs.getString("server_url", "").orEmpty(),
        token = prefs.getString("token", "").orEmpty(),
        username = prefs.getString("username", "").orEmpty(),
        displayName = prefs.getString("display_name", "").orEmpty(),
        email = prefs.getString("email", "").orEmpty(),
        isAdmin = prefs.getBoolean("is_admin", false),
        changesCursor = prefs.getString("changes_cursor", null),
    )

    fun save(session: StoredSession) {
        prefs.edit()
            .putString("server_url", session.serverUrl)
            .putString("token", session.token)
            .putString("username", session.username)
            .putString("display_name", session.displayName)
            .putString("email", session.email)
            .putBoolean("is_admin", session.isAdmin)
            .putString("changes_cursor", session.changesCursor)
            .apply()
        _session.value = session
    }

    fun updateCursor(cursor: String?) {
        prefs.edit().putString("changes_cursor", cursor).apply()
        _session.value = _session.value.copy(changesCursor = cursor)
    }

    fun savePendingSso(json: String) {
        prefs.edit().putString("pending_sso", json).apply()
    }

    fun consumePendingSso(): String? {
        val v = prefs.getString("pending_sso", null)
        prefs.edit().remove("pending_sso").apply()
        return v
    }

    fun clear() {
        prefs.edit().clear().apply()
        _session.value = StoredSession()
    }
}
