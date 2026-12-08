package com.zukatune.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AccountSourceHierarchyTest {

    @Test
    fun `when both YT Music and Spotify logged in slider follows hierarchy without add account`() {
        val slides = AccountSourceHierarchy.resolveSlides(ytLoggedIn = true, spotifyLoggedIn = true)
        assertEquals(
            listOf(AccountSource.YT_MUSIC, AccountSource.SPOTIFY, AccountSource.LOCAL),
            slides.map { it.source }
        )
    }

    @Test
    fun `when only YT Music logged in slider orders YT Music then Lokal then Tambah Spotify`() {
        val slides = AccountSourceHierarchy.resolveSlides(ytLoggedIn = true, spotifyLoggedIn = false)
        assertEquals(
            listOf(AccountSource.YT_MUSIC, AccountSource.LOCAL, AccountSource.ADD_ACCOUNT),
            slides.map { it.source }
        )
        assertEquals(AccountSource.SPOTIFY, slides.last().missingTarget)
    }

    @Test
    fun `when only Spotify logged in slider orders Spotify then Lokal then Tambah YT Music`() {
        val slides = AccountSourceHierarchy.resolveSlides(ytLoggedIn = false, spotifyLoggedIn = true)
        assertEquals(
            listOf(AccountSource.SPOTIFY, AccountSource.LOCAL, AccountSource.ADD_ACCOUNT),
            slides.map { it.source }
        )
        assertEquals(AccountSource.YT_MUSIC, slides.last().missingTarget)
    }

    @Test
    fun `when neither logged in slider prioritizes Lokal then Tambahkan Akun`() {
        val slides = AccountSourceHierarchy.resolveSlides(ytLoggedIn = false, spotifyLoggedIn = false)
        assertEquals(
            listOf(AccountSource.LOCAL, AccountSource.ADD_ACCOUNT),
            slides.map { it.source }
        )
        assertEquals(null, slides.last().missingTarget)
    }

    @Test
    fun `coerceSelection preserves valid current selection and falls back on logout`() {
        assertEquals(
            AccountSource.SPOTIFY,
            AccountSourceHierarchy.coerceSelection(
                current = AccountSource.SPOTIFY,
                ytLoggedIn = true,
                spotifyLoggedIn = true
            )
        )
        assertEquals(
            AccountSource.YT_MUSIC,
            AccountSourceHierarchy.coerceSelection(
                current = AccountSource.SPOTIFY,
                ytLoggedIn = true,
                spotifyLoggedIn = false
            )
        )
        assertEquals(
            AccountSource.LOCAL,
            AccountSourceHierarchy.coerceSelection(
                current = AccountSource.YT_MUSIC,
                ytLoggedIn = false,
                spotifyLoggedIn = false
            )
        )
    }
}
