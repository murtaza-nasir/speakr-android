package io.github.murtazanasir.speakr.data.auth

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.browser.customtabs.CustomTabsIntent
import io.github.murtazanasir.speakr.BuildConfig
import io.github.murtazanasir.speakr.data.api.NativeAuthConfigDto
import io.github.murtazanasir.speakr.data.api.NativeSsoExchangeCodeRequestDto
import io.github.murtazanasir.speakr.data.api.SpeakrApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest
import java.security.SecureRandom

@Serializable
data class PendingSsoAuth(
    val serverUrl: String,
    val mode: String, // "server_pkce" or "direct_oidc"
    val codeVerifier: String,
    val state: String,
    val redirectUri: String,
    val tokenEndpoint: String? = null,
    val clientId: String? = null,
)

/**
 * Handles both server-mediated PKCE SSO (zero extra OIDC client setup) and direct native OIDC
 * PKCE (when the server configures SSO_NATIVE_CLIENT_ID), using Chrome Custom Tabs and a single
 * redirect URI (${applicationId}:/oauth2redirect).
 */
class NativeSsoFlow(
    private val context: Context,
    private val sessionStore: SessionStore,
    private val authManager: AuthManager,
    private val okHttp: OkHttpClient,
    private val apiFactory: (baseUrl: String, token: String?) -> SpeakrApi,
) {
    private val json = Json { ignoreUnknownKeys = true }

    val redirectUri: String = "${BuildConfig.APPLICATION_ID}:/oauth2redirect"

    private fun deviceTokenName(): String {
        val model = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Phone"
        return "Speakr Android ($model)".take(100)
    }

    suspend fun launchSso(serverUrl: String, config: NativeAuthConfigDto) {
        val normalized = SpeakrApi.normalizeServerUrl(serverUrl)
        val verifier = generateCodeVerifier()
        val challenge = computeS256Challenge(verifier)
        val state = generateRandomUrlSafe(18)

        val (launchUri, pending) = if (
            config.ssoMode == "direct_oidc" &&
            !config.oidcDiscoveryUrl.isNullOrBlank() &&
            !config.oidcClientId.isNullOrBlank()
        ) {
            val (authEndpoint, tokenEndpoint) = discoverOidcEndpoints(config.oidcDiscoveryUrl)
            val uri = Uri.parse(authEndpoint).buildUpon()
                .appendQueryParameter("client_id", config.oidcClientId)
                .appendQueryParameter("redirect_uri", redirectUri)
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("scope", config.oidcScopes)
                .appendQueryParameter("code_challenge", challenge)
                .appendQueryParameter("code_challenge_method", "S256")
                .appendQueryParameter("state", state)
                .build()
            uri to PendingSsoAuth(
                serverUrl = normalized,
                mode = "direct_oidc",
                codeVerifier = verifier,
                state = state,
                redirectUri = redirectUri,
                tokenEndpoint = tokenEndpoint,
                clientId = config.oidcClientId,
            )
        } else {
            val uri = Uri.parse("$normalized/auth/sso/login").buildUpon()
                .appendQueryParameter("native_challenge", challenge)
                .appendQueryParameter("native_redirect", redirectUri)
                .build()
            uri to PendingSsoAuth(
                serverUrl = normalized,
                mode = "server_pkce",
                codeVerifier = verifier,
                state = state,
                redirectUri = redirectUri,
            )
        }

        sessionStore.savePendingSso(json.encodeToString(pending))
        openCustomTab(launchUri)
    }

    suspend fun completeCallback(callbackUri: Uri): SignInResult {
        val raw = sessionStore.consumePendingSso()
            ?: throw IllegalStateException("No pending SSO sign-in found")
        val pending = json.decodeFromString<PendingSsoAuth>(raw)

        val error = callbackUri.getQueryParameter("error")
        if (!error.isNullOrBlank()) {
            val desc = callbackUri.getQueryParameter("error_description") ?: error
            throw IllegalStateException("SSO sign-in failed: $desc")
        }
        val code = callbackUri.getQueryParameter("code")
            ?: throw IllegalStateException("Missing authorization code from SSO callback")

        return if (pending.mode == "direct_oidc") {
            val returnedState = callbackUri.getQueryParameter("state")
            if (returnedState != pending.state) {
                throw IllegalStateException("SSO state mismatch")
            }
            val tokenEndpoint = pending.tokenEndpoint ?: throw IllegalStateException("Missing OIDC token endpoint")
            val clientId = pending.clientId ?: throw IllegalStateException("Missing OIDC client ID")
            val accessToken = exchangeDirectOidcCode(tokenEndpoint, clientId, code, pending.codeVerifier, pending.redirectUri)
            authManager.signInWithSsoAccessToken(pending.serverUrl, accessToken)
        } else {
            val api = apiFactory(pending.serverUrl, null)
            val login = api.exchangeNativeSsoCode(
                NativeSsoExchangeCodeRequestDto(
                    code = code,
                    codeVerifier = pending.codeVerifier,
                    redirectUri = pending.redirectUri,
                    tokenName = deviceTokenName(),
                ),
            )
            authManager.signInWithToken(pending.serverUrl, login.token)
        }
    }

    private suspend fun discoverOidcEndpoints(discoveryUrl: String): Pair<String, String> =
        withContext(Dispatchers.IO) {
            val req = Request.Builder().url(discoveryUrl).get().build()
            okHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("OIDC discovery failed (${resp.code})")
                val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val authEp = obj["authorization_endpoint"]?.jsonPrimitive?.content
                    ?: throw IllegalStateException("Missing authorization_endpoint")
                val tokenEp = obj["token_endpoint"]?.jsonPrimitive?.content
                    ?: throw IllegalStateException("Missing token_endpoint")
                authEp to tokenEp
            }
        }

    private suspend fun exchangeDirectOidcCode(
        tokenEndpoint: String,
        clientId: String,
        code: String,
        codeVerifier: String,
        redirectUri: String,
    ): String = withContext(Dispatchers.IO) {
        val form = FormBody.Builder()
            .add("grant_type", "authorization_code")
            .add("client_id", clientId)
            .add("code", code)
            .add("code_verifier", codeVerifier)
            .add("redirect_uri", redirectUri)
            .build()
        val req = Request.Builder().url(tokenEndpoint).post(form).build()
        okHttp.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("OIDC token exchange failed (${resp.code})")
            val obj = json.parseToJsonElement(body).jsonObject
            obj["access_token"]?.jsonPrimitive?.content
                ?: throw IllegalStateException("Missing access_token in OIDC response")
        }
    }

    private fun openCustomTab(uri: Uri) {
        runCatching {
            val customTabs = CustomTabsIntent.Builder().setShowTitle(true).build()
            customTabs.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            customTabs.launchUrl(context, uri)
        }.onFailure {
            val fallback = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(fallback)
        }
    }

    companion object {
        fun generateCodeVerifier(): String = generateRandomUrlSafe(32)

        fun computeS256Challenge(verifier: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
            return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        }

        private fun generateRandomUrlSafe(byteCount: Int): String {
            val bytes = ByteArray(byteCount)
            SecureRandom().nextBytes(bytes)
            return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        }
    }
}
