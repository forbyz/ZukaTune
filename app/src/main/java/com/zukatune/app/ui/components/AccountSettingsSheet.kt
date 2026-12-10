package com.zukatune.app.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.zukatune.app.BuildConfig
import com.zukatune.app.R
import com.zukatune.app.data.auth.AuthSession
import com.zukatune.app.model.AdaptiveCachePolicy
import com.zukatune.app.model.AudioQuality
import kotlin.math.roundToInt
import com.zukatune.app.ui.theme.AccentCoral
import com.zukatune.app.ui.theme.AccentColorMode
import com.zukatune.app.ui.theme.DividerSubtle
import com.zukatune.app.ui.theme.LocalThemeSpec
import com.zukatune.app.ui.theme.PlayerLayout
import com.zukatune.app.ui.theme.PlayerStyleConfig
import com.zukatune.app.ui.theme.SurfaceDark
import com.zukatune.app.ui.theme.SurfaceElevated
import com.zukatune.app.ui.theme.TextSecondary
import com.zukatune.app.ui.theme.ThemeConfig
import com.zukatune.app.ui.theme.ThemePreset
import com.zukatune.app.ui.theme.liquidGlassSurface
import com.zukatune.app.ui.theme.oledOutlineBorder
import com.zukatune.app.ui.theme.resolveAccentColor
import com.zukatune.app.ui.theme.resolveThemeSpec
import com.zukatune.app.ui.theme.resolveZukaTuneColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSettingsSheet(
    session: AuthSession?,
    isSyncing: Boolean,
    statusMessage: String?,
    authSessionExpired: Boolean,
    autoplayEnabled: Boolean,
    preferOfficialAudio: Boolean,
    avoidMusicVideos: Boolean,
    ytHistorySyncEnabled: Boolean,
    notificationLyricsEnabled: Boolean,
    audioQuality: AudioQuality,
    onDismiss: () -> Unit,
    onLoginWithWebView: (clearCookies: Boolean) -> Unit,
    onLoginWithManualCookie: (String) -> Unit,
    onSyncLibrary: () -> Unit,
    onLogout: () -> Unit,
    onToggleAutoplay: (Boolean) -> Unit,
    onTogglePreferOfficialAudio: (Boolean) -> Unit,
    onToggleAvoidMusicVideos: (Boolean) -> Unit,
    onToggleYtHistorySync: (Boolean) -> Unit,
    onToggleNotificationLyrics: (Boolean) -> Unit,
    onSelectAudioQuality: (AudioQuality) -> Unit,
    cacheLimitMb: Int,
    effectiveCacheLimitMb: Int,
    adaptiveCacheEnabled: Boolean,
    availableStorageBytes: Long,
    cacheUsageBytes: Long,
    cacheLimitOptionsMb: List<Int>,
    cacheMessage: String?,
    onSelectCacheLimit: (Int) -> Unit,
    onToggleAdaptiveCache: (Boolean) -> Unit,
    onClearAudioCache: () -> Unit,
    onClearLyricsCache: () -> Unit,
    spotifyLoggedIn: Boolean = false,
    spotifyDisplayName: String? = null,
    onConnectSpotify: () -> Unit = {},
    onLogoutSpotify: () -> Unit = {},
    playerStyleConfig: PlayerStyleConfig = PlayerStyleConfig(),
    onUpdatePlayerStyleConfig: ((PlayerStyleConfig) -> PlayerStyleConfig) -> Unit = {},
    themeConfig: ThemeConfig = ThemeConfig(),
    onSelectThemePreset: (ThemePreset) -> Unit = {},
    onUpdateThemeConfig: ((ThemeConfig) -> ThemeConfig) -> Unit = {}
) {
    var showManualCookieDialog by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf<String?>(null) }
    var showAboutDialog by remember { mutableStateOf(false) }

    if (confirmClear != null) {
        val isAudio = confirmClear == "audio"
        AlertDialog(
            onDismissRequest = { confirmClear = null },
            title = { Text(if (isAudio) "Hapus cache lagu?" else "Hapus cache lirik?") },
            text = {
                Text(
                    if (isAudio) "Semua lagu offline akan dihapus dan harus diunduh ulang lewat streaming."
                    else "Lirik, terjemahan, romaji, dan penyesuaian sinkron lirik akan dihapus."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (isAudio) onClearAudioCache() else onClearLyricsCache()
                    confirmClear = null
                }) { Text("Hapus", color = AccentCoral) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = null }) { Text("Batal") } }
        )
    }

    if (showAboutDialog) {
        AboutDialog(onDismiss = { showAboutDialog = false })
    }

    if (showManualCookieDialog) {
        ManualCookieDialog(
            onDismiss = { showManualCookieDialog = false },
            onConfirm = { cookie ->
                showManualCookieDialog = false
                onLoginWithManualCookie(cookie)
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Pengaturan",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Spacer(Modifier.height(12.dp))

            // Playback Preferences: Putar Otomatis & Utamakan Audio Resmi
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onToggleAutoplay(!autoplayEnabled) }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_auto_awesome),
                    contentDescription = null,
                    tint = if (autoplayEnabled) AccentCoral else TextSecondary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Putar Otomatis",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                    Text(
                        text = "Lanjut putar lagu lain artis tersebut atau segenre setelah album/playlist habis",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = autoplayEnabled,
                    onCheckedChange = onToggleAutoplay,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = AccentCoral
                    )
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onTogglePreferOfficialAudio(!preferOfficialAudio) }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_album),
                    contentDescription = null,
                    tint = if (preferOfficialAudio) AccentCoral else TextSecondary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Utamakan Audio Resmi (ATV)",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                    Text(
                        text = "Ganti lagu non-studio di antrean otomatis dengan versi audio studio resmi",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = preferOfficialAudio,
                    onCheckedChange = onTogglePreferOfficialAudio,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = AccentCoral
                    )
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onToggleAvoidMusicVideos(!avoidMusicVideos) }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_music_note),
                    contentDescription = null,
                    tint = if (avoidMusicVideos) AccentCoral else TextSecondary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hindari Music Video / Video YouTube",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                    Text(
                        text = "Saring Music Video & video YouTube di Beranda, Pencarian, Spotify Match, dan Radio",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = avoidMusicVideos,
                    onCheckedChange = onToggleAvoidMusicVideos,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = AccentCoral
                    )
                )
            }

            Spacer(Modifier.height(4.dp))

            if (session?.isLoggedIn == true) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onToggleYtHistorySync(!ytHistorySyncEnabled) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = if (ytHistorySyncEnabled) AccentCoral else TextSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Catat Riwayat ke YT Music",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = Color.White
                        )
                        Text(
                            text = "Sinkronkan lagu yang diputar online ke Riwayat & Recap akun YT Music",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = ytHistorySyncEnabled,
                        onCheckedChange = onToggleYtHistorySync,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = AccentCoral
                        )
                    )
                }
                Spacer(Modifier.height(4.dp))
            }

            // Notification Lyrics Option
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onToggleNotificationLyrics(!notificationLyricsEnabled) }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_notifications),
                    contentDescription = null,
                    tint = if (notificationLyricsEnabled) AccentCoral else TextSecondary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Lirik di Notifikasi",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                    Text(
                        text = "Tampilkan lirik berjalan di notifikasi saat lagu diputar",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = notificationLyricsEnabled,
                    onCheckedChange = onToggleNotificationLyrics,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = AccentCoral
                    )
                )
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = DividerSubtle)
            Spacer(Modifier.height(12.dp))

            // Quick Account Management Card
            Text(
                text = "Akun Terhubung (Kelola lebih lengkap di tab Saya)",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
            Spacer(Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SurfaceElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AccountAvatar(
                            avatarUrl = session?.account?.avatarUrl.orEmpty(),
                            isLoggedIn = session?.isLoggedIn == true,
                            sizeDp = 40
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            val account = session?.account
                            Text(
                                text = if (session?.isLoggedIn == true) {
                                    account?.name?.ifBlank { "YouTube Music" } ?: "YouTube Music"
                                } else {
                                    "YouTube Music (Belum Login)"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (session?.isLoggedIn == true) {
                                    account?.email?.ifBlank { account.handle.ifBlank { "Terhubung" } } ?: "Terhubung"
                                } else {
                                    "Sinkronisasi Quick Picks, Favorit & Playlist YT Music"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = AccentCoral
                            )
                        }
                    }

                    if (session?.isLoggedIn == true && authSessionExpired) {
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                onDismiss()
                                onLoginWithWebView(true)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentCoral),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Sesi Google Habis • Masuk Kembali")
                        }
                    } else if (!statusMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentCoral
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    if (session?.isLoggedIn == true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onSyncLibrary,
                                enabled = !isSyncing,
                                colors = ButtonDefaults.buttonColors(containerColor = AccentCoral),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Sinkronkan")
                            }
                            OutlinedButton(
                                onClick = onLogout,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Logout")
                            }
                        }
                    } else {
                        Button(
                            onClick = {
                                onDismiss()
                                onLoginWithWebView(true)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentCoral),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Login Akun YouTube Music")
                        }
                        TextButton(
                            onClick = { showManualCookieDialog = true },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("Atau tempel Cookie YT Music manual", color = TextSecondary)
                        }
                    }

                    HorizontalDivider(color = DividerSubtle, modifier = Modifier.padding(vertical = 10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_spotify),
                            contentDescription = null,
                            tint = SpotifyGreen,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (spotifyLoggedIn) {
                                    spotifyDisplayName?.ifBlank { "Spotify Terhubung" } ?: "Spotify Terhubung"
                                } else {
                                    "Spotify (Belum Terhubung)"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "1-Ketuk tanpa Client ID",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        if (spotifyLoggedIn) {
                            TextButton(onClick = onLogoutSpotify) {
                                Text("Logout", color = AccentCoral)
                            }
                        } else {
                            TextButton(onClick = {
                                onDismiss()
                                onConnectSpotify()
                            }) {
                                Text("Hubungkan", color = SpotifyGreen, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = DividerSubtle)
            Spacer(Modifier.height(12.dp))

            // Audio Quality Quick Selector
            Text(
                text = "Kualitas Audio",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AudioQuality.entries.forEach { quality ->
                    val selected = quality == audioQuality
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) AccentCoral else SurfaceElevated,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectAudioQuality(quality) }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = quality.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = quality.description,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) Color.White.copy(alpha = 0.85f) else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = DividerSubtle)
            Spacer(Modifier.height(12.dp))

            ThemeAndPerformanceSettingsSection(
                config = themeConfig,
                onSelectPreset = onSelectThemePreset,
                onUpdateConfig = onUpdateThemeConfig
            )

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = DividerSubtle)
            Spacer(Modifier.height(12.dp))

            PlayerAppearanceSettingsSection(
                config = playerStyleConfig,
                onUpdateConfig = onUpdatePlayerStyleConfig
            )

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = DividerSubtle)
            Spacer(Modifier.height(12.dp))

            // Cache & Offline (Adaptive + Slider down to 0 MB)
            Text(
                text = "Cache & Offline",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onToggleAdaptiveCache(!adaptiveCacheEnabled) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_auto_awesome),
                    contentDescription = null,
                    tint = if (adaptiveCacheEnabled) AccentCoral else TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cache Adaptif",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                    Text(
                        text = "Sesuaikan batas cache otomatis dengan ruang penyimpanan kosong perangkat",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = adaptiveCacheEnabled,
                    onCheckedChange = onToggleAdaptiveCache,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = AccentCoral
                    )
                )
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = when {
                    effectiveCacheLimitMb <= 0 ->
                        "Cache nonaktif (0 MB). Audio streaming tidak disimpan ke penyimpanan perangkat."
                    adaptiveCacheEnabled ->
                        "Terpakai ${formatBytes(cacheUsageBytes)} dari batas adaptif ${formatLimit(effectiveCacheLimitMb)} " +
                            "(maks slider ${formatLimit(cacheLimitMb)} • ruang bebas ${formatBytes(availableStorageBytes)})."
                    else ->
                        "Terpakai ${formatBytes(cacheUsageBytes)} dari batas ${formatLimit(cacheLimitMb)}. " +
                            "Lagu yang sudah diputar penuh >= 3x atau difavoritkan bisa diputar offline."
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (effectiveCacheLimitMb <= 0) AccentCoral else TextSecondary
            )
            Spacer(Modifier.height(8.dp))

            var sliderValueMb by remember(cacheLimitMb) { mutableFloatStateOf(cacheLimitMb.toFloat()) }
            LaunchedEffect(cacheLimitMb) {
                sliderValueMb = cacheLimitMb.toFloat()
            }
            val snappedPreviewMb = AdaptiveCachePolicy.snapMb(sliderValueMb.roundToInt())
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Batas Maksimum Cache",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = if (snappedPreviewMb <= 0) "0 MB (Nonaktif)" else formatLimit(snappedPreviewMb),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = AccentCoral
                )
            }
            Slider(
                value = sliderValueMb.coerceIn(
                    AdaptiveCachePolicy.MIN_CACHE_MB.toFloat(),
                    AdaptiveCachePolicy.MAX_CACHE_MB.toFloat()
                ),
                onValueChange = { sliderValueMb = AdaptiveCachePolicy.snapMb(it.roundToInt()).toFloat() },
                onValueChangeFinished = {
                    val finalMb = AdaptiveCachePolicy.snapMb(sliderValueMb.roundToInt())
                    sliderValueMb = finalMb.toFloat()
                    onSelectCacheLimit(finalMb)
                },
                valueRange = AdaptiveCachePolicy.MIN_CACHE_MB.toFloat()..AdaptiveCachePolicy.MAX_CACHE_MB.toFloat(),
                steps = 39,
                colors = SliderDefaults.colors(
                    thumbColor = AccentCoral,
                    activeTrackColor = AccentCoral,
                    inactiveTrackColor = SurfaceElevated,
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("0 MB", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Text("2 GB", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                cacheLimitOptionsMb.forEach { option ->
                    val selected = option == cacheLimitMb
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) AccentCoral else SurfaceElevated,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                sliderValueMb = option.toFloat()
                                onSelectCacheLimit(option)
                            }
                    ) {
                        Text(
                            text = if (option == 0) "0 MB" else formatLimit(option),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { confirmClear = "audio" },
                    modifier = Modifier.weight(1f)
                ) { Text("Hapus cache lagu") }
                OutlinedButton(
                    onClick = { confirmClear = "lyrics" },
                    modifier = Modifier.weight(1f)
                ) { Text("Hapus cache lirik") }
            }
            if (!cacheMessage.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(text = cacheMessage, style = MaterialTheme.typography.labelSmall, color = AccentCoral)
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = DividerSubtle)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showAboutDialog = true }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tentang Aplikasi",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                    Text(
                        text = "ZukaTune v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

internal fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(java.util.Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    else -> "${bytes / 1024L} KB"
}

private fun formatLimit(mb: Int): String = when {
    mb <= 0 -> "0 MB"
    mb % 1000 == 0 -> "${mb / 1000} GB"
    mb >= 1000 -> String.format(java.util.Locale.US, "%.1f GB", mb / 1000.0)
    else -> "$mb MB"
}

@Composable
fun AccountAvatar(
    avatarUrl: String,
    isLoggedIn: Boolean,
    modifier: Modifier = Modifier,
    sizeDp: Int = 34
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(if (isLoggedIn) AccentCoral.copy(alpha = 0.25f) else SurfaceElevated),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Person,
            contentDescription = "Akun",
            tint = if (isLoggedIn) AccentCoral else TextSecondary,
            modifier = Modifier.size((sizeDp * 0.58f).dp)
        )
        if (avatarUrl.isNotBlank()) {
            val req = remember(avatarUrl) {
                ImageRequest.Builder(context)
                    .data(avatarUrl)
                    .size(Size(128, 128))
                    .build()
            }
            AsyncImage(
                model = req,
                contentDescription = "Foto akun",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.ic_app_logo),
                    contentDescription = "Logo ZukaTune",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Spacer(Modifier.width(12.dp))
                Text("Tentang ZukaTune", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AboutItem("Versi", "${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})")
                AboutItem("Perancang", "Forby Zuka")
                AboutItem("Pendiri", "Forby Zuka")
                Text(
                    text = "ZukaTune adalah pemutar musik dengan lirik berjalan, romaji, dan terjemahan, sinkronisasi YouTube Music & Spotify, serta pemutaran folder lokal dan offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Text(
                    text = "Dirancang oleh Forby Zuka",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
private fun AboutItem(label: String, value: String) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ManualCookieDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var cookieInput by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tempel Cookie YouTube Music") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Salin header Cookie dari music.youtube.com yang mengandung SAPISID atau __Secure-3PAPISID.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = cookieInput,
                    onValueChange = { cookieInput = it },
                    label = { Text("Cookie") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (cookieInput.isNotBlank()) onConfirm(cookieInput.trim())
                }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun PlayerAppearanceSettingsSection(
    config: PlayerStyleConfig,
    onUpdateConfig: ((PlayerStyleConfig) -> PlayerStyleConfig) -> Unit
) {
    Text(
        text = "Tampilan Pemutar",
        style = MaterialTheme.typography.labelLarge,
        color = TextSecondary
    )
    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PlayerLayout.entries.forEach { layout ->
            PlayerLayoutCard(
                layout = layout,
                selected = config.layout == layout,
                onClick = { onUpdateConfig { it.copy(layout = layout) } },
                modifier = Modifier.weight(1f)
            )
        }
    }

    Spacer(Modifier.height(10.dp))

    data class PlayerToggleSpec(
        val title: String,
        val subtitle: String,
        val checked: Boolean,
        val onToggle: (Boolean) -> Unit
    )

    val toggles = listOf(
        PlayerToggleSpec(
            title = "Latar Belakang Dinamis",
            subtitle = "Gradien warna mengikuti cover art lagu",
            checked = config.dynamicBackdrop,
            onToggle = { enabled -> onUpdateConfig { it.copy(dynamicBackdrop = enabled) } }
        ),
        PlayerToggleSpec(
            title = "Animasi Skala Cover Art",
            subtitle = "Cover membesar saat diputar & mengecil saat jeda",
            checked = config.coverScaleAnimation,
            onToggle = { enabled -> onUpdateConfig { it.copy(coverScaleAnimation = enabled) } }
        ),
        PlayerToggleSpec(
            title = "Tampilkan Sisa Waktu",
            subtitle = "Tampilkan hitung mundur (-mm:ss) di kanan seekbar",
            checked = config.showRemainingTime,
            onToggle = { enabled -> onUpdateConfig { it.copy(showRemainingTime = enabled) } }
        ),
        PlayerToggleSpec(
            title = "Geser ke Bawah untuk Tutup",
            subtitle = "Tarik layar pemutar ke bawah untuk kembali",
            checked = config.swipeToDismiss,
            onToggle = { enabled -> onUpdateConfig { it.copy(swipeToDismiss = enabled) } }
        ),
        PlayerToggleSpec(
            title = "Tampilkan Slider Volume",
            subtitle = "Kontrol volume sistem di pemutar (Immersive Mode)",
            checked = config.showVolumeSlider,
            onToggle = { enabled -> onUpdateConfig { it.copy(showVolumeSlider = enabled) } }
        ),
        PlayerToggleSpec(
            title = "Tampilkan Badge Kualitas Audio",
            subtitle = "Badge kualitas audio di bawah seekbar (Immersive Mode)",
            checked = config.showQualityBadge,
            onToggle = { enabled -> onUpdateConfig { it.copy(showQualityBadge = enabled) } }
        ),
        PlayerToggleSpec(
            title = "Tampilkan Lirik di Pemutar",
            subtitle = "1 baris lirik aktif + terjemahan di atas judul lagu (Immersive Mode)",
            checked = config.showInlineLyrics,
            onToggle = { enabled -> onUpdateConfig { it.copy(showInlineLyrics = enabled) } }
        )
    )

    toggles.forEach { spec ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { spec.onToggle(!spec.checked) }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                )
                Text(
                    text = spec.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = spec.checked,
                onCheckedChange = spec.onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = AccentCoral
                )
            )
        }
    }
}

@Composable
private fun PlayerLayoutCard(
    layout: PlayerLayout,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) AccentCoral.copy(alpha = 0.12f) else SurfaceElevated,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) AccentCoral else DividerSubtle
        ),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (layout == PlayerLayout.APPLE_MUSIC) Color(0xFF281E32) else Color(0xFF0E0F14)
                    )
                    .padding(8.dp)
            ) {
                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(AccentCoral),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (layout == PlayerLayout.APPLE_MUSIC) {
                        Box(
                            modifier = Modifier
                                .size(width = 16.dp, height = 2.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(Color.White.copy(alpha = 0.45f))
                        )
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color.White.copy(alpha = 0.25f))
                        )
                        Box(
                            modifier = Modifier
                                .width(42.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.7f))
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.8f))
                            )
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.8f))
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(SurfaceElevated)
                        )
                        Box(
                            modifier = Modifier
                                .width(40.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(AccentCoral)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(TextSecondary)
                            )
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(AccentCoral)
                            )
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(TextSecondary)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = layout.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (layout == PlayerLayout.APPLE_MUSIC) "Minimalis & dinamis" else "Klasik & lengkap",
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) AccentCoral else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ThemeAndPerformanceSettingsSection(
    config: ThemeConfig,
    onSelectPreset: (ThemePreset) -> Unit,
    onUpdateConfig: ((ThemeConfig) -> ThemeConfig) -> Unit
) {
    val context = LocalContext.current
    val previewSpec = resolveThemeSpec(config)
    val materialYouColor = if (
        config.accentMode == AccentColorMode.MATERIAL_YOU &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) {
        dynamicDarkColorScheme(context).primary
    } else {
        null
    }
    val previewAccent = when (config.accentMode) {
        AccentColorMode.DYNAMIC_COVER -> if (previewSpec.isBatterySaver) {
            resolveAccentColor(config.accentMode, null, null, true)
        } else {
            AccentCoral
        }
        else -> resolveAccentColor(config.accentMode, null, materialYouColor, previewSpec.isBatterySaver)
    }
    val previewColors = resolveZukaTuneColors(previewSpec, previewAccent)

    Text(
        text = "Tema & Performa",
        style = MaterialTheme.typography.labelLarge,
        color = TextSecondary
    )
    Spacer(Modifier.height(8.dp))

    // Mini Live Preview Card
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = previewColors.background,
        border = BorderStroke(
            width = 1.dp,
            color = if (previewSpec.trueOledBlack) previewColors.divider else previewColors.accent.copy(alpha = 0.38f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (previewSpec.enableBlur && !previewSpec.trueOledBlack) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    previewColors.accent.copy(alpha = 0.22f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(if (previewSpec.compactLists) 5.dp else 7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pratinjau Langsung",
                        style = MaterialTheme.typography.labelSmall,
                        color = previewColors.textSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = previewColors.accent.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, previewColors.accent.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = config.preset.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = previewColors.accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                // Simulated 2 song rows
                val rowHeight = if (previewSpec.compactLists) 20.dp else 25.dp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(previewColors.accent.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = if (previewSpec.compactLists) 4.dp else 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(rowHeight)
                            .clip(RoundedCornerShape(5.dp))
                            .background(previewColors.accent.copy(alpha = 0.45f))
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.58f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(previewColors.accent)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.36f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(previewColors.textSecondary.copy(alpha = 0.6f))
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = if (previewSpec.compactLists) 2.dp else 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(rowHeight)
                            .clip(RoundedCornerShape(5.dp))
                            .background(previewColors.surfaceElevated)
                            .oledOutlineBorder(RoundedCornerShape(5.dp), previewColors.divider, previewSpec.trueOledBlack)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.48f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(previewColors.textPrimary.copy(alpha = 0.85f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.30f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(previewColors.textSecondary.copy(alpha = 0.5f))
                        )
                    }
                }

                // Simulated MiniPlayerBar
                val miniShape = RoundedCornerShape(if (previewSpec.isLiquidGlass) 12.dp else 8.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (previewSpec.isLiquidGlass) {
                                Modifier.liquidGlassSurface(miniShape, previewColors.surfaceElevated, true)
                            } else {
                                Modifier
                                    .clip(miniShape)
                                    .background(previewColors.surfaceElevated)
                                    .oledOutlineBorder(miniShape, previewColors.divider, previewSpec.trueOledBlack)
                            }
                        )
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(previewColors.accent.copy(alpha = 0.65f))
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(previewColors.textPrimary.copy(alpha = 0.8f))
                            )
                            Spacer(Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(previewColors.accent)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.62f)
                                .height(2.dp)
                                .background(previewColors.accent)
                        )
                    }
                }

                // Simulated Bottom Nav Bar
                when {
                    previewSpec.isLiquidGlass -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .liquidGlassSurface(RoundedCornerShape(14.dp), previewColors.surfaceElevated, true)
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(3) { idx ->
                                    Box(
                                        modifier = Modifier
                                            .size(width = if (idx == 0) 22.dp else 13.dp, height = 6.dp)
                                            .clip(CircleShape)
                                            .background(if (idx == 0) previewColors.accent else previewColors.textSecondary.copy(alpha = 0.45f))
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .liquidGlassSurface(CircleShape, previewColors.surfaceElevated, true),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                    previewSpec.trueOledBlack -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(thickness = 1.dp, color = previewColors.divider)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(previewColors.surface)
                                    .padding(horizontal = 20.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                repeat(3) { idx ->
                                    Box(
                                        modifier = Modifier
                                            .size(width = if (idx == 0) 22.dp else 14.dp, height = 6.dp)
                                            .clip(CircleShape)
                                            .background(if (idx == 0) previewColors.accent else previewColors.textSecondary.copy(alpha = 0.45f))
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(previewColors.surface)
                                .padding(horizontal = 20.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            repeat(3) { idx ->
                                Box(
                                    modifier = Modifier
                                        .size(width = if (idx == 0) 22.dp else 14.dp, height = 6.dp)
                                        .clip(CircleShape)
                                        .background(if (idx == 0) previewColors.accent else previewColors.textSecondary.copy(alpha = 0.45f))
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    Spacer(Modifier.height(10.dp))

    // 2x2 Grid of 4 Presets
    val presetRows = listOf(
        ThemePreset.FULL_ANIMATION_BLUR to ThemePreset.LIQUID_GLASS,
        ThemePreset.MINIMAL_INSTANT to ThemePreset.BATTERY_SAVER
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        presetRows.forEach { (left, right) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemePresetCard(
                    preset = left,
                    selected = config.preset == left,
                    onClick = { onSelectPreset(left) },
                    modifier = Modifier.weight(1f)
                )
                ThemePresetCard(
                    preset = right,
                    selected = config.preset == right,
                    onClick = { onSelectPreset(right) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    Spacer(Modifier.height(12.dp))

    // Accent Color Picker
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Warna Aksen",
            style = MaterialTheme.typography.labelLarge,
            color = TextSecondary
        )
        Text(
            text = config.accentMode.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = AccentCoral
        )
    }
    Spacer(Modifier.height(8.dp))
    val availableAccents = AccentColorMode.entries.filter {
        it != AccentColorMode.MATERIAL_YOU || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        availableAccents.forEach { mode ->
            val selected = config.accentMode == mode
            val swatchBrush = when (mode) {
                AccentColorMode.DYNAMIC_COVER -> Brush.sweepGradient(
                    listOf(
                        Color(0xFFFF4D6D),
                        Color(0xFFF59E0B),
                        Color(0xFF10B981),
                        Color(0xFF3B82F6),
                        Color(0xFFA855F7),
                        Color(0xFFFF4D6D)
                    )
                )
                AccentColorMode.MATERIAL_YOU -> {
                    val dynamicColor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        dynamicDarkColorScheme(context).primary
                    } else {
                        mode.previewColor
                    }
                    Brush.linearGradient(listOf(dynamicColor, dynamicColor.copy(alpha = 0.72f)))
                }
                else -> Brush.linearGradient(listOf(mode.previewColor, mode.previewColor))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onUpdateConfig { it.copy(accentMode = mode) } }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(swatchBrush)
                        .then(
                            if (selected) {
                                Modifier.border(2.5.dp, Color.White, CircleShape)
                            } else {
                                Modifier.border(1.dp, DividerSubtle, CircleShape)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = mode.label,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) Color.White else TextSecondary,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1
                )
            }
        }
    }

    Spacer(Modifier.height(10.dp))

    if (config.isBatterySaver) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = AccentCoral.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, AccentCoral.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp)
        ) {
            Text(
                text = "Preset Hemat Baterai memaksa latar True OLED #000000 serta menonaktifkan efek blur dan animasi.",
                style = MaterialTheme.typography.labelSmall,
                color = AccentCoral,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
    }

    data class ThemeToggleSpec(
        val title: String,
        val subtitle: String,
        val checked: Boolean,
        val enabled: Boolean,
        val onToggle: (Boolean) -> Unit
    )

    val themeToggles = listOf(
        ThemeToggleSpec(
            title = "Mode True OLED (#000000)",
            subtitle = "Latar hitam pekat + garis batas tipis untuk hemat layar AMOLED",
            checked = config.trueOledBlack || config.isBatterySaver,
            enabled = !config.isBatterySaver,
            onToggle = { enabled -> onUpdateConfig { it.copy(trueOledBlack = enabled) } }
        ),
        ThemeToggleSpec(
            title = "Efek Blur Latar",
            subtitle = "Blur cover art di pemutar & layar lirik (Android 12+ hardware blur, fallback gradien di Android 7–11)",
            checked = config.enableBlur && !config.isBatterySaver,
            enabled = !config.isBatterySaver,
            onToggle = { enabled -> onUpdateConfig { it.copy(enableBlur = enabled) } }
        ),
        ThemeToggleSpec(
            title = "Animasi & Transisi",
            subtitle = "Animasi perpindahan layar, efek tekan spring, dan marquee judul",
            checked = config.enableAnimations && !config.isBatterySaver,
            enabled = !config.isBatterySaver,
            onToggle = { enabled -> onUpdateConfig { it.copy(enableAnimations = enabled) } }
        ),
        ThemeToggleSpec(
            title = "Daftar Lagu Rapat",
            subtitle = "Tampilkan lebih banyak lagu di layar dengan jarak ringkas",
            checked = config.compactLists,
            enabled = true,
            onToggle = { enabled -> onUpdateConfig { it.copy(compactLists = enabled) } }
        )
    )

    themeToggles.forEach { spec ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = spec.enabled) { spec.onToggle(!spec.checked) }
                .alpha(if (spec.enabled) 1f else 0.55f)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                )
                Text(
                    text = spec.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = spec.checked,
                enabled = spec.enabled,
                onCheckedChange = spec.onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = AccentCoral
                )
            )
        }
    }
}

@Composable
private fun ThemePresetCard(
    preset: ThemePreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSpec = LocalThemeSpec.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) AccentCoral.copy(alpha = 0.12f) else SurfaceElevated,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) AccentCoral else DividerSubtle
        ),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        when (preset) {
                            ThemePreset.FULL_ANIMATION_BLUR -> Color(0xFF1A1325)
                            ThemePreset.LIQUID_GLASS -> Color(0xFF0E1320)
                            ThemePreset.MINIMAL_INSTANT -> Color(0xFF121318)
                            ThemePreset.BATTERY_SAVER -> Color.Black
                        }
                    )
                    .oledOutlineBorder(
                        shape = RoundedCornerShape(9.dp),
                        borderColor = DividerSubtle,
                        enabled = preset == ThemePreset.BATTERY_SAVER || activeSpec.trueOledBlack
                    )
                    .padding(7.dp)
            ) {
                when (preset) {
                    ThemePreset.FULL_ANIMATION_BLUR -> {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.radialGradient(
                                        listOf(AccentCoral.copy(alpha = 0.35f), Color.Transparent)
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(26.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(AccentCoral.copy(alpha = 0.65f))
                        )
                    }
                    ThemePreset.LIQUID_GLASS -> {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .fillMaxWidth(0.86f)
                                .height(22.dp)
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(11.dp),
                                    tintColor = Color(0xFF283048),
                                    enabled = true
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 8.dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(AccentCoral)
                            )
                        }
                    }
                    ThemePreset.MINIMAL_INSTANT -> {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .fillMaxWidth(0.82f),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.9f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(AccentCoral)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.65f))
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.6f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.35f))
                            )
                        }
                    }
                    ThemePreset.BATTERY_SAVER -> {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .fillMaxWidth(0.84f)
                                .height(24.dp)
                                .border(1.dp, DividerSubtle, RoundedCornerShape(7.dp))
                                .padding(horizontal = 7.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.55f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(AccentCoral)
                            )
                        }
                    }
                }

                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(AccentCoral),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = preset.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = preset.tagline,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) AccentCoral else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
