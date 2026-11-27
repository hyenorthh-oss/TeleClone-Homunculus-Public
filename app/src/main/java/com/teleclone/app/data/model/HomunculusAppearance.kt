package com.teleclone.app.data.model

import androidx.compose.runtime.Immutable

enum class HomunculusVariant(
    val storageKey: String,
    val displayName: String,
    val shortLabel: String,
) {
    DARK(
        storageKey = "DARK",
        displayName = "Homunculus Dark (Padrão)",
        shortLabel = "Preto",
    ),
    LILAS(
        storageKey = "LILAS",
        displayName = "Homunculus Lilás",
        shortLabel = "Lilás",
    );

    fun toggled(): HomunculusVariant = if (this == DARK) LILAS else DARK

    companion object {
        fun fromStorageKey(key: String?): HomunculusVariant =
            entries.firstOrNull { it.storageKey == key } ?: DARK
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
    val variant: HomunculusVariant = HomunculusVariant.DARK,
    val backdropMode: HomunculusBackdropMode = HomunculusBackdropMode.AUTO,
)
