package com.splishsplash.toonshelf.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.splishsplash.toonshelf.collection.Evolutions
import com.splishsplash.toonshelf.data.Avatar
import java.io.ByteArrayOutputStream

/** The colours a plain initial avatar can sit on. */
val AvatarColors = listOf(
    Color(0xFF5C6BC0), Color(0xFFE53935), Color(0xFF43A047), Color(0xFFFB8C00),
    Color(0xFF8E24AA), Color(0xFF00897B), Color(0xFF3949AB), Color(0xFFD81B60),
    Color(0xFF6D4C41), Color(0xFF546E7A),
)

/** A round profile picture: the photo, else the Pokémon, else the first letter of [name]. */
@Composable
fun ProfileAvatar(name: String, avatar: Avatar, size: Dp, modifier: Modifier = Modifier) {
    val bg = AvatarColors[avatar.color.mod(AvatarColors.size)]
    val photo: ImageBitmap? = remember(avatar.photo) { avatar.photo?.let(::decodeAvatarPhoto) }
    Box(modifier.size(size).clip(CircleShape).background(if (photo != null) Color.Transparent else bg), contentAlignment = Alignment.Center) {
        when {
            photo != null -> Image(photo, name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            avatar.dex != null -> AsyncImage(
                Evolutions.artwork(avatar.dex), name,
                Modifier.fillMaxSize().padding(size / 10), contentScale = ContentScale.Fit,
            )
            else -> Text(
                name.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?",
                color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.42f).sp,
            )
        }
    }
}

fun decodeAvatarPhoto(b64: String): ImageBitmap? = runCatching {
    val bytes = Base64.decode(b64, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
}.getOrNull()

/** A picked photo → a centred square, 192 px, JPEG, base64: small enough to ride along in the shelf file. */
fun encodeAvatarPhoto(bytes: ByteArray): String? = runCatching {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    var sample = 1
    while (minOf(opts.outWidth, opts.outHeight) / (sample * 2) >= 192) sample *= 2
    val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
    // Phone photos are often stored sideways with a note saying which way is up.
    val turn = runCatching {
        when (android.media.ExifInterface(bytes.inputStream()).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    }.getOrDefault(0f)
    val full = if (turn == 0f) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, android.graphics.Matrix().apply { postRotate(turn) }, true)
    val side = minOf(full.width, full.height)
    val square = Bitmap.createBitmap(full, (full.width - side) / 2, (full.height - side) / 2, side, side)
    val small = Bitmap.createScaledBitmap(square, 192, 192, true)
    val out = ByteArrayOutputStream()
    small.compress(Bitmap.CompressFormat.JPEG, 82, out)
    Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}.getOrNull()
