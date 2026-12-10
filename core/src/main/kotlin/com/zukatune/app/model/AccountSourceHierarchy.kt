package com.zukatune.app.model

data class SourceTabSpec(
    val source: AccountSource,
    val label: String,
    val missingTarget: AccountSource? = null
)

/**
 * Resolves the adaptive account slider order:
 * Hierarchy: `YouTube Music -> Spotify -> Lokal -> Tambahkan Akun +`.
 */
object AccountSourceHierarchy {

    fun resolveSlides(
        ytLoggedIn: Boolean,
        spotifyLoggedIn: Boolean,
        includeLocal: Boolean = true,
        allowGuestYtMusic: Boolean = false
    ): List<SourceTabSpec> {
        if (includeLocal) {
            return when {
                ytLoggedIn && spotifyLoggedIn -> listOf(
                    SourceTabSpec(AccountSource.YT_MUSIC, AccountSource.YT_MUSIC.label),
                    SourceTabSpec(AccountSource.SPOTIFY, AccountSource.SPOTIFY.label),
                    SourceTabSpec(AccountSource.LOCAL, AccountSource.LOCAL.label)
                )
                ytLoggedIn -> listOf(
                    SourceTabSpec(AccountSource.YT_MUSIC, AccountSource.YT_MUSIC.label),
                    SourceTabSpec(AccountSource.LOCAL, AccountSource.LOCAL.label),
                    SourceTabSpec(AccountSource.ADD_ACCOUNT, "Tambahkan Spotify +", missingTarget = AccountSource.SPOTIFY)
                )
                spotifyLoggedIn -> listOf(
                    SourceTabSpec(AccountSource.SPOTIFY, AccountSource.SPOTIFY.label),
                    SourceTabSpec(AccountSource.LOCAL, AccountSource.LOCAL.label),
                    SourceTabSpec(AccountSource.ADD_ACCOUNT, "Tambahkan YT Music +", missingTarget = AccountSource.YT_MUSIC)
                )
                else -> listOf(
                    SourceTabSpec(AccountSource.LOCAL, AccountSource.LOCAL.label),
                    SourceTabSpec(AccountSource.ADD_ACCOUNT, AccountSource.ADD_ACCOUNT.label, missingTarget = null)
                )
            }
        }
        return when {
            ytLoggedIn && spotifyLoggedIn -> listOf(
                SourceTabSpec(AccountSource.YT_MUSIC, AccountSource.YT_MUSIC.label),
                SourceTabSpec(AccountSource.SPOTIFY, AccountSource.SPOTIFY.label)
            )
            ytLoggedIn -> listOf(
                SourceTabSpec(AccountSource.YT_MUSIC, AccountSource.YT_MUSIC.label),
                SourceTabSpec(AccountSource.ADD_ACCOUNT, "Tambahkan Spotify +", missingTarget = AccountSource.SPOTIFY)
            )
            spotifyLoggedIn -> listOf(
                SourceTabSpec(AccountSource.SPOTIFY, AccountSource.SPOTIFY.label),
                SourceTabSpec(AccountSource.ADD_ACCOUNT, "Tambahkan YT Music +", missingTarget = AccountSource.YT_MUSIC)
            )
            allowGuestYtMusic -> listOf(
                SourceTabSpec(AccountSource.YT_MUSIC, AccountSource.YT_MUSIC.label),
                SourceTabSpec(AccountSource.ADD_ACCOUNT, AccountSource.ADD_ACCOUNT.label, missingTarget = null)
            )
            else -> listOf(
                SourceTabSpec(AccountSource.ADD_ACCOUNT, AccountSource.ADD_ACCOUNT.label, missingTarget = null)
            )
        }
    }

    fun coerceSelection(
        current: AccountSource?,
        ytLoggedIn: Boolean,
        spotifyLoggedIn: Boolean,
        includeLocal: Boolean = true,
        allowGuestYtMusic: Boolean = false
    ): AccountSource {
        val slides = resolveSlides(
            ytLoggedIn = ytLoggedIn,
            spotifyLoggedIn = spotifyLoggedIn,
            includeLocal = includeLocal,
            allowGuestYtMusic = allowGuestYtMusic
        )
        if (current != null && slides.any { it.source == current }) {
            return current
        }
        return slides.first().source
    }
}
