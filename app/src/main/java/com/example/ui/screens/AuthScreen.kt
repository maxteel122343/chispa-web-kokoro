package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.remote.AuthUiState
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaWhite
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.ErrorRedSoft
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SparkAmber
import com.example.ui.theme.SparkAmberSoft
import com.example.ui.theme.SparkOrange
import com.example.ui.theme.SparkOrangeDark
import com.example.ui.theme.SparkOrangeSoft

@Composable
fun AuthScreen(
    authState: AuthUiState,
    isBusy: Boolean,
    errorMessage: String?,
    infoMessage: String?,
    onSignIn: (email: String, password: String) -> Unit,
    onSignUp: (email: String, password: String) -> Unit,
    onClearMessages: () -> Unit,
    onContinueOffline: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onContinueOffline)

    var isSignUpMode by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    val isSupabaseReady = authState !is AuthUiState.NotConfigured

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onContinueOffline,
                    modifier = Modifier.testTag("auth_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Voltar",
                        tint = InkPrimary,
                    )
                }
                Text(
                    text = if (isSignUpMode) stringResource(R.string.signup_title) else stringResource(R.string.login_title),
                    style = MaterialTheme.typography.headlineMedium.copy(color = InkPrimary),
                )
            }

            Text(
                text = "Sincronize seu XP, streak e memórias do tutor entre o Android e a versão web. Você também pode usar o app 100% offline.",
                style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
            )

            if (!isSupabaseReady) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SparkAmberSoft.copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, SparkAmber.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = "Supabase não configurado",
                            tint = SparkOrangeDark,
                        )
                        Text(
                            text = "Supabase ainda não configurado. Adicione SUPABASE_URL e SUPABASE_ANON_KEY no painel de Secrets do AI Studio para ativar login e sincronização.",
                            style = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary),
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = ChispaWhite,
                border = BorderStroke(1.dp, ChispaBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Mode switcher
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("auth_mode_login"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (!isSignUpMode) SparkOrangeSoft else ChispaCream,
                            border = BorderStroke(1.dp, if (!isSignUpMode) SparkOrange else ChispaBorder),
                            onClick = {
                                isSignUpMode = false
                                onClearMessages()
                            },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Entrar",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = if (!isSignUpMode) SparkOrangeDark else InkSecondary,
                                    ),
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("auth_mode_signup"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSignUpMode) SparkOrangeSoft else ChispaCream,
                            border = BorderStroke(1.dp, if (isSignUpMode) SparkOrange else ChispaBorder),
                            onClick = {
                                isSignUpMode = true
                                onClearMessages()
                            },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Criar conta",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = if (isSignUpMode) SparkOrangeDark else InkSecondary,
                                    ),
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("E-mail") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Rounded.Email, contentDescription = null, tint = InkMuted)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_email_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SparkOrange,
                            unfocusedBorderColor = ChispaBorder,
                        ),
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Senha (mín. 6 caracteres)") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Rounded.Lock, contentDescription = null, tint = InkMuted)
                        },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPassword) "Ocultar senha" else "Mostrar senha",
                                    tint = InkMuted,
                                )
                            }
                        },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_password_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SparkOrange,
                            unfocusedBorderColor = ChispaBorder,
                        ),
                    )

                    errorMessage?.let { err ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ErrorRedSoft,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium.copy(color = ErrorRed),
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    infoMessage?.let { info ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SparkOrangeSoft,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = info,
                                style = MaterialTheme.typography.bodyMedium.copy(color = SparkOrangeDark),
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (isSignUpMode) onSignUp(email, password) else onSignIn(email, password)
                        },
                        enabled = isSupabaseReady && !isBusy && email.isNotBlank() && password.length >= 6,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SparkOrange),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("auth_submit_button"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = ChispaWhite,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(
                                text = if (isSignUpMode) "Criar conta" else "Entrar",
                                style = MaterialTheme.typography.titleMedium.copy(color = ChispaWhite),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            TextButton(
                onClick = onContinueOffline,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("auth_continue_offline"),
            ) {
                Text(
                    text = stringResource(R.string.continue_offline),
                    style = MaterialTheme.typography.labelLarge.copy(color = InkSecondary),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
