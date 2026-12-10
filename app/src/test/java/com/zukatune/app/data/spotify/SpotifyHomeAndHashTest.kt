package com.zukatune.app.data.spotify

import com.zukatune.app.data.network.NetworkClient
import com.zukatune.app.model.SpotifyHomeItem
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifyHomeAndHashTest {

    @Test
    fun `all SpotifyHashStore entries contain valid 64-char sha256 hashes`() {
        val store = SpotifyHashStore()
        val requiredOps = listOf(
            "profileAttributes",
            "libraryV3",
            "fetchPlaylist",
            "fetchLibraryTracks",
            "getAlbum",
            "searchDesktop",
            "queryArtistOverview",
            "home",
            "homeSection",
            "queryWhatsNewFeed",
            "recents"
        )
        for (op in requiredOps) {
            val candidates = store.candidatesFor(op)
            assertTrue("Expected at least one hash for $op", candidates.isNotEmpty())
            for (hash in candidates) {
                assertTrue(
                    "Invalid SHA-256 hash for $op: $hash (len=${hash.length})",
                    SpotifyHashStore.isValidSha256(hash)
                )
            }
        }
        for ((op, entry) in store.allOperations()) {
            assertTrue("Primary hash invalid for $op", SpotifyHashStore.isValidSha256(entry.hash))
            entry.fallbackHashes.forEach { fb ->
                assertTrue("Fallback hash invalid for $op", SpotifyHashStore.isValidSha256(fb))
            }
        }
    }

    @Test
    fun `extractHashesFromBundle parses minified web-player query definitions`() {
        val sampleJs = """
            let a=new i.l("home","query","b15801631eddd11480e2ffff75f2e7e68678c3f2fa4e9893829ee6b7dff1ff0b",null),
            b=new i.l("libraryV3","query","83c39c86ce0bd2f045ba068154ef1bf7a75483951fa1c7f1bf28a77b9540f38c",null),
            c=new i.l("fetchLibraryTracks","query","087278b20b743578a6262c2b0b4bcd20d879c503cc359a2285baf083ef944240",null);
        """.trimIndent()

        val extracted = SpotifyHashStore.extractHashesFromBundle(sampleJs)
        assertEquals(3, extracted.size)
        assertEquals("b15801631eddd11480e2ffff75f2e7e68678c3f2fa4e9893829ee6b7dff1ff0b", extracted["home"])
        assertEquals("83c39c86ce0bd2f045ba068154ef1bf7a75483951fa1c7f1bf28a77b9540f38c", extracted["libraryV3"])
        assertEquals("087278b20b743578a6262c2b0b4bcd20d879c503cc359a2285baf083ef944240", extracted["fetchLibraryTracks"])
    }

    @Test
    fun `extractCookieValue extracts sp_t from Set-Cookie headers`() {
        val headers = listOf(
            "sp_landing=https%3A%2F%2Fopen.spotify.com%2F; Path=/; HttpOnly",
            "sp_t=4580f71a-b1d2-4f16-9154-b753c60f91d0; Max-Age=31536000; Path=/; Domain=.spotify.com; Secure"
        )
        assertEquals(
            "4580f71a-b1d2-4f16-9154-b753c60f91d0",
            SpotifyAuthClient.extractCookieValue(headers, "sp_t")
        )
    }

    @Test
    fun `parseHomeFeedJson parses greeting, shortcuts, mixed music sections, and skips unknown types`() {
        val raw = """
            {
              "data": {
                "home": {
                  "greeting": { "transformedLabel": "Good evening" },
                  "sectionContainer": {
                    "sections": {
                      "items": [
                        {
                          "uri": "spotify:section:shortcuts",
                          "data": { "__typename": "HomeShortsSectionData" },
                          "sectionItems": {
                            "items": [
                              {
                                "uri": "spotify:album:alb1",
                                "content": {
                                  "__typename": "AlbumResponseWrapper",
                                  "data": {
                                    "__typename": "Album",
                                    "uri": "spotify:album:alb1",
                                    "name": "Breach",
                                    "albumType": "ALBUM",
                                    "artists": { "items": [{ "profile": { "name": "Twenty One Pilots" } }] },
                                    "coverArt": { "sources": [{ "url": "https://i.scdn.co/alb1", "width": 300 }] }
                                  }
                                }
                              },
                              {
                                "uri": "spotify:episode:ep1",
                                "content": { "__typename": "UnknownType" }
                              }
                            ]
                          }
                        },
                        {
                          "uri": "spotify:section:jumpback",
                          "data": {
                            "__typename": "HomeGenericSectionData",
                            "title": { "transformedLabel": "Jump back in" },
                            "subtitle": { "transformedLabel": "<b>Fresh</b> picks" }
                          },
                          "sectionItems": {
                            "items": [
                              {
                                "uri": "spotify:playlist:pl1",
                                "content": {
                                  "__typename": "PlaylistResponseWrapper",
                                  "data": {
                                    "__typename": "Playlist",
                                    "uri": "spotify:playlist:pl1",
                                    "name": "Daily Mix 1",
                                    "description": "<a href=spotify:artist:1>Billie Eilish</a> and more",
                                    "ownerV2": { "data": { "name": "Spotify" } },
                                    "images": { "items": [{ "sources": [{ "url": "https://i.scdn.co/pl1", "width": 300 }] }] }
                                  }
                                }
                              },
                              {
                                "uri": "spotify:artist:art1",
                                "content": {
                                  "__typename": "ArtistResponseWrapper",
                                  "data": {
                                    "__typename": "Artist",
                                    "uri": "spotify:artist:art1",
                                    "profile": { "name": "AURORA" },
                                    "visuals": { "avatarImage": { "sources": [{ "url": "https://i.scdn.co/art1", "width": 320 }] } }
                                  }
                                }
                              },
                              {
                                "uri": "spotify:track:trk1",
                                "content": {
                                  "__typename": "TrackResponseWrapper",
                                  "data": {
                                    "__typename": "Track",
                                    "uri": "spotify:track:trk1",
                                    "name": "Midwest Indigo",
                                    "artists": { "items": [{ "profile": { "name": "Twenty One Pilots" } }] },
                                    "albumOfTrack": {
                                      "uri": "spotify:album:clancy",
                                      "name": "Clancy",
                                      "coverArt": { "sources": [{ "url": "https://i.scdn.co/clancy", "width": 300 }] }
                                    },
                                    "duration": { "totalMilliseconds": 196266 }
                                  }
                                }
                              }
                            ]
                          }
                        }
                      ]
                    }
                  }
                }
              }
            }
        """.trimIndent()

        val root = NetworkClient.json.parseToJsonElement(raw).jsonObject
        val feed = SpotifyApiClient.parseHomeFeedJson(root)

        assertFalse(feed.isEmpty)
        assertEquals("Good evening", feed.greeting)
        assertEquals(2, feed.sections.size)

        val shortcuts = feed.sections[0]
        assertTrue(shortcuts.isShortcuts)
        assertEquals(1, shortcuts.items.size)
        val shortcutAlbum = shortcuts.items[0] as SpotifyHomeItem.AlbumItem
        assertEquals("alb1", shortcutAlbum.album.id)
        assertEquals("Breach", shortcutAlbum.album.title)
        assertEquals("Twenty One Pilots", shortcutAlbum.album.artistName)

        val jumpBack = feed.sections[1]
        assertEquals("Jump back in", jumpBack.title)
        assertEquals("Fresh picks", jumpBack.subtitle)
        assertEquals(3, jumpBack.items.size)

        val plItem = jumpBack.items[0] as SpotifyHomeItem.PlaylistItem
        assertEquals("pl1", plItem.playlist.id)
        assertEquals("Daily Mix 1", plItem.playlist.title)
        assertEquals("Billie Eilish and more", plItem.playlist.description)

        val artItem = jumpBack.items[1] as SpotifyHomeItem.ArtistItem
        assertEquals("art1", artItem.artist.id)
        assertEquals("AURORA", artItem.artist.name)

        val trkItem = jumpBack.items[2] as SpotifyHomeItem.TrackItem
        assertEquals("trk1", trkItem.track.id)
        assertEquals("Midwest Indigo", trkItem.track.title)
        assertEquals(196266, trkItem.track.durationMs)
    }

    @Test
    fun `parseWhatsNewReleasesJson and parseGqlAlbumWrapper handle isoString release date`() {
        val raw = """
            {
              "data": {
                "whatsNewFeedItems": {
                  "items": [
                    {
                      "content": {
                        "__typename": "AlbumResponseWrapper",
                        "data": {
                          "__typename": "Album",
                          "uri": "spotify:album:0dZEIWwlJsgywXmbYl8cd5",
                          "name": "The Author",
                          "albumType": "SINGLE",
                          "date": { "isoString": "2026-05-01T00:00:00Z", "precision": "DAY" },
                          "artists": { "items": [{ "profile": { "name": "Halsey" } }] },
                          "coverArt": { "sources": [{ "url": "https://i.scdn.co/rel1", "width": 300 }] }
                        }
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val root = NetworkClient.json.parseToJsonElement(raw).jsonObject
        val releases = SpotifyApiClient.parseWhatsNewReleasesJson(root)

        assertEquals(1, releases.size)
        assertEquals("0dZEIWwlJsgywXmbYl8cd5", releases[0].id)
        assertEquals("The Author", releases[0].title)
        assertEquals("Halsey", releases[0].artistName)
        assertEquals("2026", releases[0].year)
        assertEquals("https://i.scdn.co/rel1", releases[0].thumbnailUrl)
    }

    @Test
    fun `parseRecentsTracksJson extracts track entities and ignores non-track entities`() {
        val raw = """
            {
              "data": {
                "lists": [
                  {
                    "__typename": "List",
                    "items": {
                      "items": [
                        {
                          "entity": {
                            "_uri": "spotify:track:trkRecent1",
                            "data": {
                              "__typename": "Entity",
                              "entityTypeTrait": { "__typename": "EntityTypeTrait", "type": "ENTITY_TYPE_TRACK" },
                              "identityTrait": {
                                "__typename": "IdentityTrait",
                                "name": "Blinding Lights",
                                "contributors": { "items": [{ "name": "The Weeknd" }] },
                                "contentHierarchyParent": {
                                  "__typename": "Entity",
                                  "uri": "spotify:album:afterHours",
                                  "identityTrait": { "__typename": "IdentityTrait", "name": "After Hours" }
                                }
                              },
                              "visualIdentityTrait": {
                                "__typename": "VisualIdentityTrait",
                                "squareCoverImage": {
                                  "image": {
                                    "data": {
                                      "__typename": "ImageV2",
                                      "sources": [{ "url": "https://i.scdn.co/ah", "maxWidth": 300 }]
                                    }
                                  }
                                }
                              },
                              "consumptionExperienceTrait": {
                                "__typename": "ConsumptionExperienceTrait",
                                "duration": { "seconds": 200, "nanoSeconds": 500000000 }
                              }
                            }
                          }
                        },
                        {
                          "entity": {
                            "_uri": "spotify:playlist:plSkip",
                            "data": {
                              "__typename": "Entity",
                              "entityTypeTrait": { "__typename": "EntityTypeTrait", "type": "ENTITY_TYPE_PLAYLIST" },
                              "identityTrait": { "__typename": "IdentityTrait", "name": "Some Playlist" }
                            }
                          }
                        }
                      ]
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        val root = NetworkClient.json.parseToJsonElement(raw).jsonObject
        val tracks = SpotifyApiClient.parseRecentsTracksJson(root)

        assertEquals(1, tracks.size)
        val track = tracks[0]
        assertNotNull(track)
        assertEquals("trkRecent1", track.id)
        assertEquals("Blinding Lights", track.title)
        assertEquals("The Weeknd", track.artist)
        assertEquals("After Hours", track.album)
        assertEquals("afterHours", track.albumId)
        assertEquals(200_500, track.durationMs)
        assertEquals("https://i.scdn.co/ah", track.thumbnailUrl)
    }
}
