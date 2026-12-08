package com.zukatune.app.data.spotify

import java.util.concurrent.ConcurrentHashMap

data class SpotifyHashEntry(
    val hash: String,
    val previousHash: String? = null
)

class SpotifyHashStore {
    private val entries = ConcurrentHashMap<String, SpotifyHashEntry>().apply {
        put("profileAttributes", SpotifyHashEntry("53bcb064f6cd18c23f752bc324a791194d20df612d8e1239c735144ab0399ced"))
        put("libraryV3", SpotifyHashEntry("973e511ca44261fda7eebac8b653155e7caee3675abb4fb110cc1b8c78b091c3"))
        put("fetchPlaylist", SpotifyHashEntry("346811f856fb0b7e4f6c59f8ebea78dd081c6e2fb01b77c954b26259d5fc6763"))
        put("fetchLibraryTracks", SpotifyHashEntry("087278b20b743578a6262c2b4bcd20d879c503cc359a2285baf083ef944240"))
        put("getAlbum", SpotifyHashEntry("b9bfabef66ed756e5e13f68a942deb60bd4125ec1f1be8cc42769dc0259b4b10"))
        put("searchDesktop", SpotifyHashEntry("4801118d4a100f756e833d33984436a3899cff359c532f8fd3aaf174b60b3b49"))
        put("queryArtistOverview", SpotifyHashEntry("5b9e64f43843fa3a9b6a98543600299b0a2cbbbccfdcdcef2402eb9c1017ca4c"))
    }

    fun candidatesFor(operationName: String): List<String> {
        val entry = entries[operationName] ?: return emptyList()
        return listOfNotNull(entry.hash, entry.previousHash).distinct()
    }

    fun update(operationName: String, hash: String, previousHash: String? = null) {
        if (hash.isBlank()) return
        val old = entries[operationName]
        entries[operationName] = SpotifyHashEntry(
            hash = hash,
            previousHash = previousHash?.takeIf { it.isNotBlank() } ?: old?.hash?.takeIf { it != hash }
        )
    }
}
