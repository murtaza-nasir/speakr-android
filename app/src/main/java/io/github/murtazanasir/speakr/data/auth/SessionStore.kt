package io.github.murtazanasir.speakr.data.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update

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

    /** The server refused the token of this account. The account is kept for the next sign-in. */
    val needsNewSignIn: Boolean get() = serverUrl.isNotBlank() && token.isBlank() && username.isNotBlank()

    fun isSameAccount(serverUrl: String, username: String, email: String?): Boolean =
        this.serverUrl == serverUrl &&
            (this.username == username || (this.email.isNotBlank() && this.email.equals(email, ignoreCase = true)))
}

/** The key without "_all" is of versions that read only a part of the recordings; without this value everything is read again. */
private const val KEY_CURSOR = "changes_cursor_all"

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
        changesCursor = prefs.getString(KEY_CURSOR, null),
    )

    fun save(session: StoredSession) {
        prefs.edit()
            .putString("server_url", session.serverUrl)
            .putString("token", session.token)
            .putString("username", session.username)
            .putString("display_name", session.displayName)
            .putString("email", session.email)
            .putBoolean("is_admin", session.isAdmin)
            .putString(KEY_CURSOR, session.changesCursor)
            .apply()
        _session.value = session
    }

    fun updateCursor(cursor: String?) {
        prefs.edit().putString(KEY_CURSOR, cursor).apply()
        _session.update { it.copy(changesCursor = cursor) }
    }

    /**
     * Removes a token that the server refused. The answer to an older request can arrive after a
     * new sign-in, so nothing is changed unless [rejected] is still the token in use.
     */
    fun removeRejectedToken(rejected: String) {
        val before = _session.getAndUpdate { if (it.token == rejected) it.copy(token = "") else it }
        if (before.token == rejected) prefs.edit().remove("token").apply()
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
