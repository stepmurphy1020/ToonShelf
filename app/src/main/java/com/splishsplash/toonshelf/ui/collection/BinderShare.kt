package com.splishsplash.toonshelf.ui.collection

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import coil3.SingletonImageLoader
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.online.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * A binder page as one picture to send to friends: the pockets in their places, wanted cards
 * greyed, the binder's name and page on top. Drawn off-screen, saved to the share cache.
 */
object BinderShare {
    private const val CELL_W = 300
    private const val CELL_H = 419
    private const val GAP = 18
    private const val PAD = 44
    private const val HEADER = 130
    private const val FOOTER = 60

    private suspend fun bitmapOf(context: Context, image: String?): Bitmap? {
        if (image.isNullOrBlank()) return null
        val data: Any = if (image.startsWith("/")) File(image) else image
        val req = ImageRequest.Builder(context).data(data).allowHardware(false).size(CELL_W * 2, CELL_H * 2)
            .httpHeaders(NetworkHeaders.Builder().set("User-Agent", Http.USER_AGENT).build()).build()
        return (SingletonImageLoader.get(context).execute(req) as? SuccessResult)?.image?.toBitmap()
    }

    /** Draws the page and returns a PNG in the share cache. [pockets] is the page's pockets, row by row (null = empty). */
    suspend fun render(context: Context, title: String, subtitle: String, pockets: List<Card?>, cols: Int, accent: Int): File {
        val rows = ((pockets.size + cols - 1) / cols).coerceAtLeast(1)
        val w = PAD * 2 + cols * CELL_W + (cols - 1) * GAP
        val h = HEADER + PAD + rows * CELL_H + (rows - 1) * GAP + FOOTER + PAD / 2
        val images = pockets.map { c -> c?.let { bitmapOf(context, it.imageUri ?: it.imageUrl) } }
        return withContext(Dispatchers.Default) {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val cv = Canvas(bmp)
            cv.drawColor(0xFF1E1B24.toInt())
            // A band of the binder's colour down the spine.
            cv.drawRect(0f, 0f, 14f, h.toFloat(), Paint().apply { color = accent })
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 58f; typeface = Typeface.DEFAULT_BOLD }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFB9B3C4.toInt(); textSize = 32f }
            cv.drawText(title.take(40), PAD.toFloat(), 78f, titlePaint)
            cv.drawText(subtitle, PAD.toFloat(), 118f, subPaint)
            val grey = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }); alpha = 110
            }
            val plain = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val empty = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2E2A36.toInt() }
            val nameP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 30f; typeface = Typeface.DEFAULT_BOLD }
            pockets.forEachIndexed { i, c ->
                val x = PAD + (i % cols) * (CELL_W + GAP)
                val y = HEADER + PAD / 2 + (i / cols) * (CELL_H + GAP)
                val r = RectF(x.toFloat(), y.toFloat(), (x + CELL_W).toFloat(), (y + CELL_H).toFloat())
                cv.drawRoundRect(r, 18f, 18f, empty)
                val b = images[i]
                if (c != null && b != null) {
                    cv.save()
                    val path = android.graphics.Path().apply { addRoundRect(r, 18f, 18f, android.graphics.Path.Direction.CW) }
                    cv.clipPath(path)
                    cv.drawBitmap(b, null, r, if (c.wishlist) grey else plain)
                    cv.restore()
                } else if (c != null) {
                    // No picture: the name, in the middle of the pocket.
                    val words = c.name.split(' ')
                    words.take(4).forEachIndexed { k, word -> cv.drawText(word, r.left + 20f, r.centerY() - 30f + k * 38f, nameP) }
                }
            }
            val foot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF8C8597.toInt(); textSize = 26f }
            cv.drawText("Shared from ToonShelf", PAD.toFloat(), (h - PAD / 2 - 10).toFloat(), foot)
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            dir.listFiles { f -> f.name.startsWith("binder-") }?.forEach { it.delete() }
            val f = File(dir, "binder-" + System.currentTimeMillis() + ".png")
            f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()
            f
        }
    }

    fun share(context: Context, file: File, title: String) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "Share $title"))
    }
}
