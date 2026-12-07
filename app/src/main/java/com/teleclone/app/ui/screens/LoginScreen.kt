package com.teleclone.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Pin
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.teleclone.app.data.model.AuthState
import com.teleclone.app.data.model.HomunculusBackdropMode
import com.teleclone.app.data.model.HomunculusVariant
import com.teleclone.app.ui.homunculus.AlchemicalCard
import com.teleclone.app.ui.homunculus.BottomAlchemicalStrip
import com.teleclone.app.ui.homunculus.HomunculusHeader
import com.teleclone.app.ui.homunculus.HomunculusVariantTogglePill
import com.teleclone.app.ui.homunculus.MangaBackdrop
import com.teleclone.app.ui.homunculus.RainbowStatusBox
import com.teleclone.app.ui.homunculus.TopWhiteFlame
import com.teleclone.app.ui.theme.LocalHomunculusPalette

@Composable
fun LoginScreen(
    authState: AuthState,
    lastStep: AuthState,
    errorMessage: String?,
    variant: HomunculusVariant,
    backdropMode: HomunculusBackdropMode,
    onToggleVariant: () -> Unit,
    onSubmitApiCredentials: (String, String) -> Unit,
    onSubmitPhone: (String) -> Unit,
    onSubmitCode: (String) -> Unit,
    onSubmitPassword: (String) -> Unit,
    onResetApiCredentials: () -> Unit,
) {
    val palette = LocalHomunculusPalette.current

    var apiIdInput by remember { mutableStateOf("") }
    var apiHashInput by remember { mutableStateOf("") }
    var phoneInput by remember { mutableStateOf("") }
    var codeInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    val effectiveStep = when (authState) {
        is AuthState.Error -> lastStep
        else -> authState
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        cursorColor = palette.accentPrimary,
        focusedBorderColor = palette.accentPrimary,
        unfocusedBorderColor = palette.borderSubtle,
        focusedContainerColor = palette.surfaceElevated,
        unfocusedContainerColor = palette.surfaceElevated,
        focusedLabelColor = palette.accentPrimary,
        unfocusedLabelColor = palette.textSecondary,
    )

    Box(modifier = Modifier.fillMaxSize()) {
        MangaBackdrop(backdropMode = backdropMode, initialSlotIndex = 0)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            TopWhiteFlame(
                modifier = Modifier.align(Alignment.TopCenter),
            )

            HomunculusVariantTogglePill(
                variant = variant,
                onToggle = onToggleVariant,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 26.dp),
            )

            AlchemicalCard(
                cornerRadius = 8.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                ) {
                    androidx.compose.foundation.layout.Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        HomunculusHeader(
                            compact = false,
                            showGratitude = true,
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        val subtitle = when (effectiveStep) {
                            is AuthState.WaitApiCredentials -> "Configure suas credenciais de API (my.telegram.org)"
                            is AuthState.WaitPhoneNumber -> "Entre com seu número do Telegram"
                            is AuthState.WaitCode -> "Digite o código enviado pelo Telegram"
                            is AuthState.WaitPassword -> "Verificação em duas etapas (2FA)"
                            is AuthState.Loading -> "Conectando aos servidores MTProto..."
                            else -> "Autenticação"
                        }

                        RainbowStatusBox(
                            statusText = subtitle,
                            showFire = effectiveStep is AuthState.Loading,
                            fireAlpha = 0.6f,
                            textStyle = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )

                        AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                            Column {
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.danger.copy(alpha = 0.14f))
                                        .border(1.dp, palette.danger, RoundedCornerShape(12.dp))
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = palette.danger,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = errorMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        when (effectiveStep) {
                            is AuthState.Loading -> {
                                CircularProgressIndicator(
                                    color = palette.accentPrimary,
                                    modifier = Modifier.size(40.dp),
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Aguarde...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                )
                            }

                            is AuthState.WaitApiCredentials -> {
                                OutlinedTextField(
                                    value = apiIdInput,
                                    onValueChange = { apiIdInput = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("API_ID") },
                                    placeholder = { Text("Ex: 12345678", color = palette.textSecondary) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Key, contentDescription = null, tint = palette.textSecondary)
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = apiHashInput,
                                    onValueChange = { apiHashInput = it },
                                    label = { Text("API_HASH") },
                                    placeholder = { Text("Hash de 32 caracteres", color = palette.textSecondary) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = palette.textSecondary)
                                    },
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                Spacer(modifier = Modifier.height(20.dp))

                                Button(
                                    onClick = { onSubmitApiCredentials(apiIdInput, apiHashInput) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (palette.isDark) palette.accentPrimary else palette.accentDeep,
                                        contentColor = palette.onAccent,
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp),
                                ) {
                                    Text(
                                        text = "Continuar",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.onAccent,
                                    )
                                }
                            }

                            is AuthState.WaitPhoneNumber -> {
                                OutlinedTextField(
                                    value = phoneInput,
                                    onValueChange = { phoneInput = it },
                                    label = { Text("Telefone") },
                                    placeholder = { Text("+5511999999999", color = palette.textSecondary) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Phone, contentDescription = null, tint = palette.textSecondary)
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                Spacer(modifier = Modifier.height(20.dp))

                                Button(
                                    onClick = { onSubmitPhone(phoneInput) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (palette.isDark) palette.accentPrimary else palette.accentDeep,
                                        contentColor = palette.onAccent,
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp),
                                ) {
                                    Text(
                                        text = "Enviar Código",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.onAccent,
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                TextButton(onClick = onResetApiCredentials) {
                                    Text(
                                        text = "Alterar API_ID / API_HASH",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                    )
                                }
                            }

                            is AuthState.WaitCode -> {
                                OutlinedTextField(
                                    value = codeInput,
                                    onValueChange = { codeInput = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Código SMS / Telegram") },
                                    placeholder = { Text("12345", color = palette.textSecondary) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Pin, contentDescription = null, tint = palette.textSecondary)
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                Spacer(modifier = Modifier.height(20.dp))

                                Button(
                                    onClick = { onSubmitCode(codeInput) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (palette.isDark) palette.accentPrimary else palette.accentDeep,
                                        contentColor = palette.onAccent,
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp),
                                ) {
                                    Text(
                                        text = "Verificar Código",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.onAccent,
                                    )
                                }
                            }

                            is AuthState.WaitPassword -> {
                                OutlinedTextField(
                                    value = passwordInput,
                                    onValueChange = { passwordInput = it },
                                    label = { Text("Senha 2FA") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = palette.textSecondary)
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                            Icon(
                                                imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = null,
                                                tint = palette.textSecondary,
                                            )
                                        }
                                    },
                                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                Spacer(modifier = Modifier.height(20.dp))

                                Button(
                                    onClick = { onSubmitPassword(passwordInput) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (palette.isDark) palette.accentPrimary else palette.accentDeep,
                                        contentColor = palette.onAccent,
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp),
                                ) {
                                    Text(
                                        text = "Desbloquear Conta",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.onAccent,
                                    )
                                }
                            }

                            else -> {
                                CircularProgressIndicator(color = palette.accentPrimary)
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        BottomAlchemicalStrip()
                    }
                }
            }
        }
    }
}
