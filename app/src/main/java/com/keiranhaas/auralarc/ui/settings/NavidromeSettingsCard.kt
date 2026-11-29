package com.keiranhaas.auralarc.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.keiranhaas.auralarc.navidrome.NavidromeClient
import com.keiranhaas.auralarc.navidrome.NavidromeCredentials
import com.keiranhaas.auralarc.navidrome.NavidromePreferences
import com.keiranhaas.auralarc.ui.components.AuralArcCard
import com.keiranhaas.auralarc.ui.theme.AuralArcStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun NavidromeSettingsCard() {
    val context =
        LocalContext.current

    val scope =
        rememberCoroutineScope()

    val savedCredentials =
        NavidromePreferences.getCredentials(
            context
        )

    var serverUrl by remember {
        mutableStateOf(
            savedCredentials?.serverUrl ?: ""
        )
    }

    var username by remember {
        mutableStateOf(
            savedCredentials?.username ?: ""
        )
    }

    var password by remember {
        mutableStateOf(
            savedCredentials?.password ?: ""
        )
    }

    var statusText by remember {
        mutableStateOf(
            if (
                savedCredentials == null
            ) {
                "Not connected"
            } else {
                "Saved server: ${savedCredentials.serverUrl}"
            }
        )
    }

    var isTesting by remember {
        mutableStateOf(false)
    }

    AuralArcCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 10.dp,
                vertical = 8.dp
            ),
        shape = AuralArcStyle.CardShape,
        backgroundColor = AuralArcStyle.SurfaceBright,
        elevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .padding(
                    14.dp
                )
        ) {
            Text(
                text = "Navidrome",
                style = MaterialTheme.typography.titleLarge,
                color = AuralArcStyle.TextPrimary
            )

            Text(
                text = "Use your Tailscale URL, like http://100.x.x.x:4533. Do not add /rest.",
                style = MaterialTheme.typography.bodyMedium,
                color = AuralArcStyle.TextMuted
            )

            Spacer(
                modifier = Modifier.height(
                    10.dp
                )
            )

            OutlinedTextField(
                value = serverUrl,
                onValueChange = {
                    serverUrl =
                        it
                },
                label = {
                    Text(
                        text = "Server URL"
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
            )

            Spacer(
                modifier = Modifier.height(
                    8.dp
                )
            )

            OutlinedTextField(
                value = username,
                onValueChange = {
                    username =
                        it
                },
                label = {
                    Text(
                        text = "Username"
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
            )

            Spacer(
                modifier = Modifier.height(
                    8.dp
                )
            )

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password =
                        it
                },
                label = {
                    Text(
                        text = "Password"
                    )
                },
                visualTransformation =
                    PasswordVisualTransformation(),
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType =
                            KeyboardType.Password,
                        autoCorrectEnabled = false
                    ),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
            )

            Spacer(
                modifier = Modifier.height(
                    10.dp
                )
            )

            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = AuralArcStyle.TextSecondary
            )

            Spacer(
                modifier = Modifier.height(
                    10.dp
                )
            )

            AuralArcButton(
                enabled =
                !isTesting &&
                        serverUrl.isNotBlank() &&
                        username.isNotBlank() &&
                        password.isNotBlank(),
                onClick = {
                    val credentials =
                        NavidromeCredentials(
                            serverUrl =
                                serverUrl.trim(),
                            username =
                                username.trim(),
                            password =
                                password
                        )

                    isTesting =
                        true

                    statusText =
                        "Testing connection..."

                    scope.launch {
                        try {
                            val result =
                                withContext(
                                    Dispatchers.IO
                                ) {
                                    NavidromeClient(
                                        credentials
                                    ).ping()
                                }

                            if (
                                result.success
                            ) {
                                /*
                                 * Only replace the saved configuration after we have
                                 * actually received a successful authenticated API
                                 * response.
                                 */
                                NavidromePreferences.saveCredentials(
                                    context,
                                    credentials
                                )

                                statusText =
                                    "Connected successfully. Navidrome settings saved."
                            } else {
                                statusText =
                                    "Connection failed: ${result.message}"
                            }
                        } catch (e: Exception) {
                            statusText =
                                "Connection failed: ${e.message ?: "Unknown error"}"
                        } finally {
                            isTesting =
                                false
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                Text(
                    text =
                    if (
                        isTesting
                    ) {
                        "Testing..."
                    } else {
                        "Save & Test Connection"
                    }
                )
            }

            TextButton(
                onClick = {
                    NavidromePreferences.clearCredentials(
                        context
                    )

                    serverUrl =
                        ""

                    username =
                        ""

                    password =
                        ""

                    statusText =
                        "Navidrome settings cleared."
                },
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                Text(
                    text = "Clear Navidrome Settings"
                )
            }
        }
    }
}