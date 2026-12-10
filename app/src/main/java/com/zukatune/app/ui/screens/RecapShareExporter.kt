package com.zukatune.app.ui.screens

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.zukatune.app.BuildConfig
import com.zukatune.app.model.RecapSnapshot
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object RecapShareExporter {

    suspend fun saveToGallery(context: Context, snapshot: RecapSnapshot): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = renderPosterBitmap(snapshot)
                val fileName = "ZukaTune_Recap_${snapshot.period.name.lowercase()}_${System.currentTimeMillis()}.png"
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val values = ContentValues().apply {
                            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ZukaTune")
                            put(MediaStore.Images.Media.IS_PENDING, 1)
                        }
                        val resolver = context.contentResolver
                        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                            ?: error("Gagal membuat file gambar di MediaStore")
                        resolver.openOutputStream(uri)?.use { out ->
                            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                                "Gagal menyimpan PNG"
                            }
                        } ?: error("Tidak dapat membuka output stream gambar")
                        values.clear()
                        values.put(MediaStore.Images.Media.IS_PENDING, 0)
                        resolver.update(uri, values, null, null)
                    } else {
                        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.cacheDir
                        val dir = File(baseDir, "ZukaTune").apply { mkdirs() }
                        val target = File(dir, fileName)
                        target.outputStream().use { out ->
                            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
                        }
                    }
                    "Gambar tersimpan di Galeri ($fileName)"
                } finally {
                    bitmap.recycle()
                }
            }
        }

    suspend fun exportShareUri(context: Context, snapshot: RecapSnapshot): Result<Uri> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = renderPosterBitmap(snapshot)
                try {
                    val shareDir = File(context.cacheDir, "recap_shares").apply { mkdirs() }
                    val cutoff = System.currentTimeMillis() - 86_400_000L
                    shareDir.listFiles()?.forEach { old ->
                        if (old.lastModified() < cutoff) old.delete()
                    }
                    val file = File(shareDir, "zukatune_recap_${UUID.randomUUID()}.png")
                    file.outputStream().use { out ->
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                            "Gagal mengekspor PNG"
                        }
                    }
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                } finally {
                    bitmap.recycle()
                }
            }
        }

    private fun renderPosterBitmap(snapshot: RecapSnapshot): Bitmap {
        val w = 1080
        val h = 1920
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f,
                0f,
                w.toFloat(),
                h.toFloat(),
                intArrayOf(
                    Color.parseColor("#0A0A0D"),
                    Color.parseColor("#211019"),
                    Color.parseColor("#0E141B")
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, 255, 77, 109)
        }
        canvas.drawCircle(920f, 240f, 340f, glowPaint)

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 22, 23, 30)
        }

        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 72f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF4D6D")
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9BA0B0")
            textSize = 34f
        }
        val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 58f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rowTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 38f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rowSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9BA0B0")
            textSize = 30f
        }

        canvas.drawText("ZukaTune Recap", 80f, 160f, headerPaint)
        canvas.drawText("${snapshot.period.label} · ${snapshot.sourceLabel}", 80f, 222f, subPaint)

        // Stats Card
        val statsRect = RectF(80f, 280f, w - 80f, 520f)
        canvas.drawRoundRect(statsRect, 32f, 32f, cardPaint)
        val totalMinutes = (snapshot.totalMs / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        val timeText = if (hours > 0) "$hours jam $mins mnt" else "$mins menit"
        canvas.drawText("TOTAL MENDENGARKAN", 120f, 352f, labelPaint)
        canvas.drawText(timeText, 120f, 424f, valuePaint)
        canvas.drawText("${snapshot.totalPlays} putar · ${snapshot.uniqueTracks} lagu unik", 120f, 480f, rowSubPaint)

        // #1 Artist Spotlight Card
        val artistRect = RectF(80f, 560f, w - 80f, 800f)
        canvas.drawRoundRect(artistRect, 32f, 32f, cardPaint)
        val topArtist = snapshot.topArtists.firstOrNull()?.title
            ?: snapshot.spotifyTopArtists.firstOrNull()?.name
            ?: "Belum ada data artis"
        canvas.drawText("ARTIS #1 FAVORIT", 120f, 632f, labelPaint)
        val ellipsizedArtist = TextUtils.ellipsize(topArtist, valuePaint, w - 260f, TextUtils.TruncateAt.END).toString()
        canvas.drawText(ellipsizedArtist, 120f, 706f, valuePaint)
        val artistSubtitle = snapshot.topArtists.firstOrNull()?.let { "${it.playCount}x diputar" }
            ?: if (snapshot.spotifyTopArtists.isNotEmpty()) "Dari Spotify Top Artists" else ""
        if (artistSubtitle.isNotBlank()) {
            canvas.drawText(artistSubtitle, 120f, 760f, subPaint)
        }

        // Top 5 Songs Card
        val songsRect = RectF(80f, 840f, w - 80f, 1700f)
        canvas.drawRoundRect(songsRect, 32f, 32f, cardPaint)
        canvas.drawText("LAGU TERATAS", 120f, 920f, subPaint)

        val rows: List<Pair<String, String>> = if (snapshot.topSongs.isNotEmpty()) {
            snapshot.topSongs.take(5).map { it.title to it.subtitle }
        } else {
            snapshot.spotifyTopTracks.take(5).map { it.title to it.artist }
        }

        if (rows.isEmpty()) {
            canvas.drawText("Putar beberapa lagu untuk mengisi recap ini", 120f, 1020f, labelPaint)
        } else {
            var y = 1020f
            rows.forEachIndexed { idx, (title, artist) ->
                val lineTitle = TextUtils.ellipsize("${idx + 1}. $title", rowTitlePaint, w - 260f, TextUtils.TruncateAt.END).toString()
                val lineSub = TextUtils.ellipsize(artist.ifBlank { "Unknown Artist" }, rowSubPaint, w - 260f, TextUtils.TruncateAt.END).toString()
                canvas.drawText(lineTitle, 120f, y, rowTitlePaint)
                canvas.drawText(lineSub, 152f, y + 44f, rowSubPaint)
                y += 132f
            }
        }

        canvas.drawText("Dibuat dengan ZukaTune v${BuildConfig.VERSION_NAME}", 80f, 1830f, labelPaint)
        return bitmap
    }
}
