package com.teleclone.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.teleclone.app.data.model.HomunculusVariant
import com.teleclone.app.data.model.UserProfile
import com.teleclone.app.ui.homunculus.AlchemicalCard
import com.teleclone.app.ui.homunculus.AlchemicalDialog
import com.teleclone.app.ui.homunculus.HomunculusAssets
import com.teleclone.app.ui.homunculus.HomunculusHeader
import com.teleclone.app.ui.homunculus.HomunculusVariantTogglePill
import com.teleclone.app.ui.homunculus.RainbowStatusBox
import com.teleclone.app.ui.homunculus.TopWhiteFlame
import com.teleclone.app.ui.homunculus.rememberHomunculusSealBitmap
import com.teleclone.app.ui.theme.LocalHomunculusPalette

@Composable
fun PerfilScreen(
    userProfile: UserProfile?,
    totalClonedMessages: Int,
    variant: HomunculusVariant,
    onToggleVariant: () -> Unit,
    onLogout: () -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    val simbolo = rememberHomunculusSealBitmap(HomunculusAssets.SELO_SIMBOLO)
    val seloSemMoldura = rememberHomunculusSealBitmap(HomunculusAssets.SELO_SEM_MOLDURA)
    val sealFilter = remember(palette.sealTint) { ColorFilter.tint(palette.sealTint) }
    val neonTint = remember(palette.statusNeonAccent) { ColorFilter.tint(palette.statusNeonAccent) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        TopWhiteFlame()
        HomunculusHeader(compact = true, showGratitude = true)

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Perfil",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = palette.textPrimary,
            )
            HomunculusVariantTogglePill(
                variant = variant,
                onToggle = onToggleVariant,
            )
        }

        // User Profile Card with geometric Canvas corners
        AlchemicalCard(
            cornerRadius = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val avatarPath = userProfile?.avatarLocalPath?.takeIf { it.isNotBlank() }
                if (avatarPath != null) {
                    AsyncImage(
                        model = avatarPath,
                        contentDescription = userProfile.fullName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .border(2.dp, palette.accentPrimary, CircleShape),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(palette.surfaceElevated)
                            .border(2.dp, palette.accentPrimary, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = userProfile?.fullName ?: "Carregando perfil...",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.textPrimary,
                )

                if (!userProfile?.username.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "@${userProfile?.username}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accentPrimary,
                    )
                }

                if (!userProfile?.phoneNumber.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = userProfile?.phoneNumber.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(palette.statusBoxBackground)
                        .border(1.dp, palette.statusBoxSuccess.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = palette.statusBoxSuccess,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Conectado \u2022 MTProto Ativo",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.statusBoxSuccess,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Cloned Messages Rainbow Status Chamber
        RainbowStatusBox(
            statusText = "Mensagens Clonadas: $totalClonedMessages",
            showFire = totalClonedMessages > 0,
            fireAlpha = 0.34f,
            textStyle = MaterialTheme.typography.titleMedium,
        ) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (simbolo != null) {
                    Image(
                        bitmap = simbolo,
                        contentDescription = null,
                        colorFilter = neonTint,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        tint = palette.statusNeonAccent,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Total acumulado no banco local Room",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.statusBoxTextSecondary,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        seloSemMoldura?.let { bmp ->
            androidx.compose.foundation.Image(
                bitmap = bmp,
                contentDescription = "Selo Homunculus",
                colorFilter = sealFilter,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .padding(horizontal = 24.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        OutlinedButton(
            onClick = { showLogoutDialog = true },
            border = BorderStroke(1.dp, palette.danger),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Logout,
                contentDescription = null,
                tint = palette.danger,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Encerrar Sessão (Logout)",
                style = MaterialTheme.typography.labelLarge,
                color = palette.danger,
            )
        }
    }

    if (showLogoutDialog) {
        AlchemicalDialog(
            title = "Encerrar Sessão?",
            message = "Sua sessão MTProto será desconectada deste aparelho. Você precisará autenticar novamente para clonar.",
            confirmText = "Sair",
            isDestructive = true,
            onConfirm = {
                showLogoutDialog = false
                onLogout()
            },
            onDismiss = { showLogoutDialog = false },
        )
    }
}
