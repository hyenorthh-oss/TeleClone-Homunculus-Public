package com.teleclone.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.teleclone.app.data.model.CloneSettings
import com.teleclone.app.data.model.HomunculusAppearance
import com.teleclone.app.data.model.HomunculusBackdropMode
import com.teleclone.app.data.model.HomunculusVariant
import com.teleclone.app.ui.homunculus.AlchemicalCard
import com.teleclone.app.ui.homunculus.HomunculusHeader
import com.teleclone.app.ui.homunculus.TopWhiteFlame
import com.teleclone.app.ui.theme.DarkHomunculusPalette
import com.teleclone.app.ui.theme.LilasHomunculusPalette
import com.teleclone.app.ui.theme.LocalHomunculusPalette
import java.util.Locale

@Composable
fun ConfiguracoesScreen(
    settings: CloneSettings,
    appearance: HomunculusAppearance,
    cacheSizeMb: Double,
    onSelectVariant: (HomunculusVariant) -> Unit,
    onSelectBackdrop: (HomunculusBackdropMode) -> Unit,
    onDelayChange: (Float) -> Unit,
    onIncludeTextChange: (Boolean) -> Unit,
    onIncludePhotosChange: (Boolean) -> Unit,
    onIncludeVideosChange: (Boolean) -> Unit,
    onIncludeAudioChange: (Boolean) -> Unit,
    onIncludeDocumentsChange: (Boolean) -> Unit,
    onStripMentionsChange: (Boolean) -> Unit,
    onSignatureChange: (String) -> Unit,
    onGenerateCodeIndexChange: (Boolean) -> Unit,
    onClearCache: () -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    val backdropModes = remember { HomunculusBackdropMode.entries }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "cfg_top_flame", contentType = "header") {
            Column(modifier = Modifier.fillMaxWidth()) {
                TopWhiteFlame()
                HomunculusHeader(compact = true, showGratitude = true)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Configurações",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.textPrimary,
                )
            }
        }

        item(key = "cfg_appearance", contentType = "appearance_card") {
            SettingsSectionCard(
                title = "Aparência Homunculus",
                icon = Icons.Rounded.AutoAwesome,
            ) {
                Text(
                    text = "Variante Visual",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    VariantOptionCard(
                        modifier = Modifier.weight(1f),
                        title = "Homunculus Dark",
                        subtitle = "Fundo Preto (#050505 • Padrão)",
                        baseColor = DarkHomunculusPalette.background,
                        accentColor = DarkHomunculusPalette.accentPrimary,
                        badgeColor = DarkHomunculusPalette.borderSubtle,
                        selected = appearance.variant == HomunculusVariant.DARK,
                        onClick = { onSelectVariant(HomunculusVariant.DARK) },
                    )
                    VariantOptionCard(
                        modifier = Modifier.weight(1f),
                        title = "Homunculus Lilás",
                        subtitle = "Fundo Lilás (#EEE4F5)",
                        baseColor = LilasHomunculusPalette.background,
                        accentColor = LilasHomunculusPalette.accentPrimary,
                        badgeColor = LilasHomunculusPalette.statusBoxBackground,
                        selected = appearance.variant == HomunculusVariant.LILAS,
                        onClick = { onSelectVariant(HomunculusVariant.LILAS) },
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Fundo Ilustrado (Crossfade 14s)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = backdropModes,
                        key = { it.storageKey },
                        contentType = { "backdrop_chip" },
                    ) { mode ->
                        val isSelected = appearance.backdropMode == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (isSelected) palette.accentContainer else palette.surfaceElevated)
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) palette.accentPrimary else palette.borderSubtle,
                                    shape = RoundedCornerShape(50),
                                )
                                .clickable { onSelectBackdrop(mode) }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = mode.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) palette.accentPrimary else palette.textSecondary,
                            )
                        }
                    }
                }
            }
        }

        item(key = "cfg_code_index", contentType = "settings_card") {
            SettingsSectionCard(
                title = "Índice e Códigos (#abc123)",
                icon = Icons.Rounded.Tag,
            ) {
                SettingsSwitchRow(
                    label = "Gerar índice com códigos (#abc123)",
                    checked = settings.generateCodeIndex,
                    onCheckedChange = onGenerateCodeIndexChange,
                )
                Text(
                    text = "Publica cabeçalho #código em cada bloco/tópico no destino e fixa uma mensagem-índice ao concluir.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
        }

        item(key = "cfg_cadence", contentType = "settings_card") {
            SettingsSectionCard(
                title = "Cadência Anti-Ban",
                icon = Icons.Rounded.Speed,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Intervalo entre envios",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = String.format(Locale.US, "%.1fs", settings.delaySeconds),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.accentPrimary,
                    )
                }
                Slider(
                    value = settings.delaySeconds.coerceIn(1.0f, 10.0f),
                    onValueChange = onDelayChange,
                    valueRange = 1.0f..10.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accentPrimary,
                        activeTrackColor = palette.accentPrimary,
                        inactiveTrackColor = palette.surfaceElevated,
                    ),
                )
                Text(
                    text = "Aguarda entre 1.0s e 10.0s após cada postagem para evitar FloodWait.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
        }

        item(key = "cfg_filters", contentType = "settings_card") {
            SettingsSectionCard(
                title = "Filtros de Mídia",
                icon = Icons.Rounded.FilterList,
            ) {
                SettingsSwitchRow("Texto", settings.includeText, onIncludeTextChange)
                SettingsSwitchRow("Fotos", settings.includePhotos, onIncludePhotosChange)
                SettingsSwitchRow("Vídeos", settings.includeVideos, onIncludeVideosChange)
                SettingsSwitchRow("Áudios", settings.includeAudio, onIncludeAudioChange)
                SettingsSwitchRow("Documentos", settings.includeDocuments, onIncludeDocumentsChange)
            }
        }

        item(key = "cfg_captions", contentType = "settings_card") {
            SettingsSectionCard(
                title = "Tratamento de Legenda",
                icon = Icons.Rounded.TextFields,
            ) {
                SettingsSwitchRow(
                    label = "Remover @menções e links",
                    checked = settings.stripMentionsAndLinks,
                    onCheckedChange = onStripMentionsChange,
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = settings.customSignature,
                    onValueChange = onSignatureChange,
                    label = { Text("Assinatura ao final do post") },
                    placeholder = { Text("Opcional", color = palette.textSecondary) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        cursorColor = palette.accentPrimary,
                        focusedBorderColor = palette.accentPrimary,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedContainerColor = palette.surfaceElevated,
                        unfocusedContainerColor = palette.surfaceElevated,
                        focusedLabelColor = palette.accentPrimary,
                        unfocusedLabelColor = palette.textSecondary,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item(key = "cfg_storage", contentType = "settings_card") {
            SettingsSectionCard(
                title = "Armazenamento",
                icon = Icons.Rounded.Storage,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Cache temporário em uso",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = String.format(Locale.US, "%.2f MB", cacheSizeMb),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textSecondary,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onClearCache,
                    border = BorderStroke(1.dp, palette.accentPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = null,
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Limpar Cache Temporário",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accentPrimary,
                    )
                }
            }
        }

        item(key = "cfg_version_footer", contentType = "footer") {
            Text(
                text = "TeleClone Homunculus • Versão 7.0 (V7)",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary.copy(alpha = 0.65f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 10.dp),
            )
        }
    }
}

@Composable
private fun VariantOptionCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    baseColor: Color,
    accentColor: Color,
    badgeColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) palette.accentContainer else palette.surfaceElevated)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) palette.accentPrimary else palette.borderSubtle,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(baseColor)
                    .border(1.dp, palette.borderSubtle, CircleShape),
            )
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(accentColor),
            )
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    AlchemicalCard(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.accentPrimary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.textPrimary,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accentPrimary,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.surfaceElevated,
                uncheckedBorderColor = palette.borderSubtle,
            ),
        )
    }
}
