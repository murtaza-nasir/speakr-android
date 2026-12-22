package io.github.murtazanasir.speakr.ui.onboarding

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.murtazanasir.speakr.R
import io.github.murtazanasir.speakr.data.api.NativeAuthConfigDto
import io.github.murtazanasir.speakr.data.auth.ServerProbeResult
import io.github.murtazanasir.speakr.ui.look.SpeakrCard
import io.github.murtazanasir.speakr.ui.look.speakrLook

/**
 * Two-step, server-driven onboarding (matching Nextcloud and Home Assistant):
 *  - Step 1: Enter server address and probe /api/v1/auth/native-config.
 *  - Step 2: Present only the sign-in methods enabled on that server (SSO provider button,
 *            password form when enabled, plus a secondary Personal API Token fallback).
 */
@Composable
fun OnboardingScreen(
    initialServer: String,
    probeResult: ServerProbeResult?,
    isBusy: Boolean,
    errorMessage: String?,
    onProbeServer: (String) -> Unit,
    onChangeServer: () -> Unit,
    onSignInWithToken: (serverUrl: String, token: String) -> Unit,
    onSignInWithPassword: (serverUrl: String, username: String, password: String) -> Unit,
    onSignInWithSso: (serverUrl: String, config: NativeAuthConfigDto) -> Unit,
    initialUsername: String = "",
) {
    var serverUrl by rememberSaveable { mutableStateOf(initialServer) }
    var username by rememberSaveable { mutableStateOf(initialUsername) }
    var password by rememberSaveable { mutableStateOf("") }
    var apiToken by rememberSaveable { mutableStateOf("") }
    var showTokenForm by rememberSaveable { mutableStateOf(false) }
    var showSecret by rememberSaveable { mutableStateOf(false) }

    val ctx = LocalContext.current
    val palette = speakrLook.palette
    val connected = probeResult?.reachable == true

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Apricot paper-fold S icon — never tinted
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.brandApricotBg),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.mipmap.ic_launcher_foreground),
                    contentDescription = "Speakr logo",
                    modifier = Modifier.size(64.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Speakr",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (!connected) "Connect to your self-hosted Speakr server"
                else "Choose how to sign in",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(24.dp))

            SpeakrCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(20.dp),
            ) {
                AnimatedContent(targetState = connected, label = "onboarding_step") { isConnected ->
                    if (!isConnected) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Server address",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = serverUrl,
                                onValueChange = { serverUrl = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                placeholder = { Text("https://speakr.example.com") },
                                leadingIcon = { Icon(Icons.Outlined.Dns, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { if (serverUrl.isNotBlank() && !isBusy) onProbeServer(serverUrl) },
                                ),
                                shape = speakrLook.fieldShape,
                            )

                            ErrorBanner(errorMessage)

                            Spacer(Modifier.height(18.dp))
                            Button(
                                onClick = { onProbeServer(serverUrl) },
                                enabled = !isBusy && serverUrl.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text("Checking server...")
                                } else {
                                    Text("Continue")
                                }
                            }
                        }
                    } else {
                        val cfg = probeResult?.nativeConfig
                        val ssoEnabled = cfg?.ssoEnabled == true ||
                            (cfg == null && probeResult?.ssoStatus?.ssoTokenExchange == true)
                        val providerName = cfg?.ssoProviderName?.takeIf { it.isNotBlank() } ?: "Single Sign-On"
                        val passwordEnabled = cfg?.passwordLogin ?: false
                        val effectiveTokenMode = showTokenForm || (!ssoEnabled && !passwordEnabled)

                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Connected server chip with Change button
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(speakrLook.fieldShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Outlined.CheckCircle,
                                    contentDescription = "Connected",
                                    tint = palette.success,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = probeResult?.normalizedUrl?.removePrefix("https://")?.removePrefix("http://") ?: serverUrl,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = {
                                        showTokenForm = false
                                        onChangeServer()
                                    },
                                    enabled = !isBusy,
                                ) { Text("Change") }
                            }

                            Spacer(Modifier.height(16.dp))

                            if (!effectiveTokenMode) {
                                if (ssoEnabled) {
                                    val ssoCfg = cfg ?: NativeAuthConfigDto(
                                        passwordLogin = false,
                                        ssoEnabled = true,
                                        ssoMode = "server_pkce",
                                        ssoProviderName = providerName,
                                    )
                                    Button(
                                        onClick = { onSignInWithSso(probeResult?.normalizedUrl ?: serverUrl, ssoCfg) },
                                        enabled = !isBusy,
                                        modifier = Modifier.fillMaxWidth().height(50.dp),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        if (isBusy) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Text("Signing in...")
                                        } else {
                                            Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Sign in with $providerName")
                                        }
                                    }
                                }

                                if (ssoEnabled && passwordEnabled) {
                                    Spacer(Modifier.height(16.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
                                        Text(
                                            text = "or sign in with password",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp),
                                        )
                                        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
                                    }
                                    Spacer(Modifier.height(14.dp))
                                }

                                if (passwordEnabled) {
                                    OutlinedTextField(
                                        value = username,
                                        onValueChange = { username = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        label = { Text("Username or email") },
                                        leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                        shape = speakrLook.fieldShape,
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    OutlinedTextField(
                                        value = password,
                                        onValueChange = { password = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        label = { Text("Password") },
                                        leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                                        trailingIcon = {
                                            IconButton(onClick = { showSecret = !showSecret }) {
                                                Icon(
                                                    if (showSecret) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                                    contentDescription = "Toggle password visibility",
                                                )
                                            }
                                        },
                                        visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Password,
                                            imeAction = ImeAction.Done,
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onDone = {
                                                if (!isBusy && username.isNotBlank() && password.isNotBlank()) {
                                                    onSignInWithPassword(probeResult?.normalizedUrl ?: serverUrl, username, password)
                                                }
                                            },
                                        ),
                                        shape = speakrLook.fieldShape,
                                    )

                                    ErrorBanner(errorMessage)

                                    Spacer(Modifier.height(14.dp))
                                    if (ssoEnabled) {
                                        OutlinedButton(
                                            onClick = { onSignInWithPassword(probeResult?.normalizedUrl ?: serverUrl, username, password) },
                                            enabled = !isBusy && username.isNotBlank() && password.isNotBlank(),
                                            modifier = Modifier.fillMaxWidth().height(46.dp),
                                            shape = RoundedCornerShape(12.dp),
                                        ) {
                                            Text("Sign in with password")
                                        }
                                    } else {
                                        Button(
                                            onClick = { onSignInWithPassword(probeResult?.normalizedUrl ?: serverUrl, username, password) },
                                            enabled = !isBusy && username.isNotBlank() && password.isNotBlank(),
                                            modifier = Modifier.fillMaxWidth().height(48.dp),
                                            shape = RoundedCornerShape(12.dp),
                                        ) {
                                            Text("Sign in")
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        val baseUrl = (probeResult?.normalizedUrl ?: serverUrl).trimEnd('/')
                                        TextButton(
                                            onClick = {
                                                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("$baseUrl/forgot-password"))) }
                                            },
                                        ) { Text("Forgot password?") }
                                        if (probeResult?.nativeConfig?.registrationEnabled == true) {
                                            TextButton(
                                                onClick = {
                                                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("$baseUrl/register"))) }
                                                },
                                            ) { Text("Create account") }
                                        }
                                    }
                                } else {
                                    ErrorBanner(errorMessage)
                                }

                                Spacer(Modifier.height(10.dp))
                                TextButton(
                                    onClick = { showTokenForm = true },
                                    modifier = Modifier.align(Alignment.CenterHorizontally),
                                ) {
                                    Icon(Icons.Outlined.Key, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Use Personal API Token instead")
                                }
                            } else {
                                OutlinedTextField(
                                    value = apiToken,
                                    onValueChange = { apiToken = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    label = { Text("Personal API Token") },
                                    placeholder = { Text("spk_...") },
                                    leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                                    trailingIcon = {
                                        IconButton(onClick = { showSecret = !showSecret }) {
                                            Icon(
                                                if (showSecret) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                                contentDescription = "Toggle token visibility",
                                            )
                                        }
                                    },
                                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (!isBusy && apiToken.isNotBlank()) {
                                                onSignInWithToken(probeResult?.normalizedUrl ?: serverUrl, apiToken)
                                            }
                                        },
                                    ),
                                    shape = speakrLook.fieldShape,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Create a token in Speakr web under Account → API Tokens.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                ErrorBanner(errorMessage)

                                Spacer(Modifier.height(14.dp))
                                Button(
                                    onClick = { onSignInWithToken(probeResult?.normalizedUrl ?: serverUrl, apiToken) },
                                    enabled = !isBusy && apiToken.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text("Connect with API Token")
                                }
                                if (ssoEnabled || passwordEnabled) {
                                    Spacer(Modifier.height(8.dp))
                                    TextButton(
                                        onClick = { showTokenForm = false },
                                        modifier = Modifier.align(Alignment.CenterHorizontally),
                                    ) {
                                        Text("Back to ${if (ssoEnabled) providerName else "password"} sign-in")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorBanner(message: String?) {
    if (message.isNullOrBlank()) return
    val palette = speakrLook.palette
    Spacer(Modifier.height(12.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(speakrLook.fieldShape)
            .background(palette.dangerContainer)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = palette.onDangerContainer,
        )
    }
}
