package com.zukatune.app.data.auth

import android.content.Context
import com.zukatune.app.model.SpotifyAccountInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SpotifyAuthSession(
    val spDc: String,
    val spKey: String = "",
    val account: SpotifyAccountInfo? = null
) {
    val isLoggedIn: Boolean
        get() = spDc.isNotBlank()
}

class SpotifyAccountStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _session = MutableStateFlow(readStoredSession())
    val session: StateFlow<SpotifyAuthSession?> = _session.asStateFlow()

    val isLoggedIn: Boolean
        get() = _session.value?.isLoggedIn == true

    fun currentCredentials(): Pair<String, String>? {
        val current = _session.value?.takeIf { it.isLoggedIn } ?: return null
        return current.spDc to current.spKey
    }

    fun saveLogin(
        spDc: String,
        spKey: String = "",
        account: SpotifyAccountInfo? = null
    ): Boolean {
        val cleanDc = spDc.trim()
        if (cleanDc.isBlank()) return false
        val cleanKey = spKey.trim()

        prefs.edit()
            .putString(KEY_SP_DC, AndroidAuthCrypto.encrypt(cleanDc) ?: cleanDc)
            .putString(
                KEY_SP_KEY,
                if (cleanKey.isNotEmpty()) AndroidAuthCrypto.encrypt(cleanKey) ?: cleanKey else null
            )
            .apply {
                if (account != null) {
                    putString(KEY_USER_ID, account.id)
                    putString(KEY_DISPLAY_NAME, account.displayName)
                    putString(KEY_EMAIL, account.email)
                    putString(KEY_AVATAR, account.avatarUrl)
                }
            }
            .apply()

        _session.value = SpotifyAuthSession(
            spDc = cleanDc,
            spKey = cleanKey,
            account = account ?: _session.value?.account
        )
        return true
    }

    fun updateAccountInfo(account: SpotifyAccountInfo) {
        val current = _session.value ?: return
        prefs.edit()
            .putString(KEY_USER_ID, account.id)
            .putString(KEY_DISPLAY_NAME, account.displayName)
            .putString(KEY_EMAIL, account.email)
            .putString(KEY_AVATAR, account.avatarUrl)
            .apply()
        _session.value = current.copy(account = account)
    }

    fun logout() {
        prefs.edit().clear().apply()
        _session.value = null
    }

    private fun readStoredSession(): SpotifyAuthSession? {
        val rawDc = prefs.getString(KEY_SP_DC, null)?.trim() ?: return null
        var needsMigration = false
        val spDc = if (AndroidAuthCrypto.isEncrypted(rawDc)) {
            AndroidAuthCrypto.decrypt(rawDc)?.trim() ?: return null
        } else {
            needsMigration = true
            rawDc
        }
        if (spDc.isBlank()) return null

        val rawKey = prefs.getString(KEY_SP_KEY, null)?.trim()
        val spKey = when {
            rawKey.isNullOrBlank() -> ""
            AndroidAuthCrypto.isEncrypted(rawKey) -> AndroidAuthCrypto.decrypt(rawKey)?.trim().orEmpty()
            else -> {
                needsMigration = true
                rawKey
            }
        }

        if (needsMigration) {
            val encDc = AndroidAuthCrypto.encrypt(spDc)
            if (encDc != null) {
                prefs.edit()
                    .putString(KEY_SP_DC, encDc)
                    .putString(
                        KEY_SP_KEY,
                        if (spKey.isNotEmpty()) AndroidAuthCrypto.encrypt(spKey) ?: spKey else null
                    )
                    .apply()
            }
        }

        val name = prefs.getString(KEY_DISPLAY_NAME, null)
        val account = if (!name.isNullOrBlank()) {
            SpotifyAccountInfo(
                id = prefs.getString(KEY_USER_ID, "").orEmpty(),
                displayName = name,
                email = prefs.getString(KEY_EMAIL, "").orEmpty(),
                avatarUrl = prefs.getString(KEY_AVATAR, "").orEmpty()
            )
        } else {
            null
        }

        return SpotifyAuthSession(spDc = spDc, spKey = spKey, account = account)
    }

    companion object {
        const val PREFS_NAME = "zukatune_spotify_auth"
        private const val KEY_SP_DC = "sp_dc"
        private const val KEY_SP_KEY = "sp_key"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_DISPLAY_NAME = "display_name"
        private const val KEY_EMAIL = "email"
        private const val KEY_AVATAR = "avatar"
    }
}
