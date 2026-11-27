package com.teleclone.app.data.model

import androidx.compose.runtime.Immutable

enum class HomunculusVariant(
    val storageKey: String,
    val displayName: String,
    val shortLabel: String,
) {
    LILAS(
        storageKey = "LILAS",
        displayName = "Homunculus Lilás (Padrão)",
        shortLabel = "Lilás",
    ),
    DARK(
        storageKey = "DARK",
        displayName = "Homunculus Dark",
        shortLabel = "Dark",
    );

    fun toggled(): HomunculusVariant = if (this == LILAS) DARK else LILAS

    companion object {
        fun fromStorageKey(key: String?): HomunculusVariant =
            entries.firstOrNull { it.storageKey == key } ?: LILAS
    }
}

enum class HomunculusBackdropMode(
    val storageKey: String,
    val displayName: String,
    val assetPath: String?,
) {
    AUTO("AUTO", "Automático", null),
    FUNDO_1("FUNDO_1", "Painel I", "homunculus/fundos/fundo1.png"),
    FUNDO_2("FUNDO_2", "Painel II", "homunculus/fundos/fundo2.png"),
    FUNDO_3("FUNDO_3", "Painel III", "homunculus/fundos/fundo3.png"),
    FUNDO_4("FUNDO_4", "Painel IV", "homunculus/fundos/fundo4.png");

    fun resolveForSlot(slotAssetPath: String): String = assetPath ?: slotAssetPath

    companion object {
        fun fromStorageKey(key: String?): HomunculusBackdropMode =
            entries.firstOrNull { it.storageKey == key } ?: AUTO
    }
}

@Immutable
data class HomunculusAppearance(
    val variant: HomunculusVariant = HomunculusVariant.LILAS,
    val backdropMode: HomunculusBackdropMode = HomunculusBackdropMode.AUTO,
)
