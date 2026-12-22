package io.github.murtazanasir.speakr.data.auth

import io.github.murtazanasir.speakr.data.api.CapabilitiesDto
import io.github.murtazanasir.speakr.data.api.NativeAuthConfigDto
import io.github.murtazanasir.speakr.data.api.NativeLoginRequestDto
import io.github.murtazanasir.speakr.data.api.SpeakrApi
import io.github.murtazanasir.speakr.data.api.SsoStatusDto
import io.github.murtazanasir.speakr.data.api.TokenExchangeRequestDto
import io.github.murtazanasir.speakr.data.api.UserProfileDto

data class ServerProbeResult(
    val normalizedUrl: String,
    val reachable: Boolean,
    val ssoStatus: SsoStatusDto? = null,
    val nativeConfig: NativeAuthConfigDto? = null,
    val error: String? = null,
)

data class SignInResult(
    val session: StoredSession,
    val user: UserProfileDto,
    val capabilities: CapabilitiesDto,
)

class AuthManager(
    private val sessionStore: SessionStore,
    private val apiFactory: (baseUrl: String, token: String?) -> SpeakrApi,
) {
    /** Called before the sign-in of another account while data of the previous one is on the device. */
    var onAccountChanged: suspend () -> Unit = {}

    suspend fun probeServer(rawUrl: String): ServerProbeResult {
        val url = SpeakrApi.normalizeServerUrl(rawUrl)
        if (url.isBlank()) {
            return ServerProbeResult("", false, error = "Enter a server URL")
        }
        val probeApi = apiFactory(url, null)
        return try {
            val sso = probeApi.getSsoStatus()
            val nativeCfg = probeApi.getNativeAuthConfig()
            ServerProbeResult(
                normalizedUrl = url,
                reachable = true,
                ssoStatus = sso,
                nativeConfig = nativeCfg,
            )
        } catch (e: Exception) {
            ServerProbeResult(
                normalizedUrl = url,
                reachable = false,
                error = e.message ?: "Could not reach Speakr server",
            )
        }
    }

    suspend fun signInWithToken(rawUrl: String, rawToken: String): SignInResult {
        val url = SpeakrApi.normalizeServerUrl(rawUrl)
        val token = rawToken.trim()
        require(url.isNotBlank()) { "Server URL is required" }
        require(token.isNotBlank()) { "API token is required" }

        val authedApi = apiFactory(url, token)
        val user = authedApi.getCurrentUser()
        val caps = authedApi.getCapabilities()
        val stored = StoredSession(
            serverUrl = url,
            token = token,
            username = user.username,
            displayName = user.name?.takeIf { it.isNotBlank() } ?: user.username,
            email = user.email.orEmpty(),
            isAdmin = user.isAdmin,
        )
        val previous = sessionStore.session.value
        if (previous.username.isNotBlank() && !previous.isSameAccount(url, user.username, user.email)) {
            onAccountChanged()
        }
        sessionStore.save(stored)
        return SignInResult(stored, user, caps)
    }

    suspend fun signInWithPassword(rawUrl: String, username: String, password: String): SignInResult {
        val url = SpeakrApi.normalizeServerUrl(rawUrl)
        val unauthedApi = apiFactory(url, null)
        val login = unauthedApi.loginWithPassword(
            NativeLoginRequestDto(
                username = username.trim(),
                password = password,
                tokenName = "Speakr Android",
            ),
        )
        return signInWithToken(url, login.token)
    }

    suspend fun signInWithSsoAccessToken(rawUrl: String, ssoAccessToken: String): SignInResult {
        val url = SpeakrApi.normalizeServerUrl(rawUrl)
        val unauthedApi = apiFactory(url, null)
        val exchanged = unauthedApi.exchangeSsoToken(
            ssoAccessToken = ssoAccessToken,
            req = TokenExchangeRequestDto(name = "Speakr Android"),
        )
        return signInWithToken(url, exchanged.token)
    }

    suspend fun signOut(revokeOnServer: Boolean = true) {
        val current = sessionStore.session.value
        if (revokeOnServer && current.isSignedIn) {
            runCatching { apiFactory(current.serverUrl, current.token).revokeCurrentToken() }
        }
        sessionStore.clear()
    }
}
