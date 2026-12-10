package com.zukatune.app.ui.theme

enum class PlayerLayout(val label: String) {
    NATIVE("Native ZukaTune"),
    APPLE_MUSIC("Immersive Mode");

    companion object {
        fun fromName(name: String?): PlayerLayout =
            entries.firstOrNull { it.name == name } ?: NATIVE
    }
}

data class PlayerStyleConfig(
    val layout: PlayerLayout = PlayerLayout.NATIVE,
    val dynamicBackdrop: Boolean = true,
    val coverScaleAnimation: Boolean = true,
    val showVolumeSlider: Boolean = true,
    val showRemainingTime: Boolean = true,
    val showQualityBadge: Boolean = true,
    val swipeToDismiss: Boolean = true,
    val showInlineLyrics: Boolean = true
)
