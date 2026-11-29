package com.splishsplash.toonshelf.data

import org.json.JSONObject

/**
 * Your profile picture, as friends see it on your shared shelf: a small photo (a square JPEG,
 * base64, so it travels inside the file), a Pokémon (by national Pokédex number), or neither, which
 * shows your initial on [color].
 */
data class Avatar(val photo: String? = null, val dex: Int? = null, val color: Int = 0) {
    val isEmpty: Boolean get() = photo == null && dex == null && color == 0

    fun toJson(): JSONObject = JSONObject().apply {
        photo?.let { put("photo", it) }
        dex?.let { put("dex", it) }
        put("color", color)
    }

    companion object {
        /** Photos bigger than this (base64 characters) are dropped when reading a file: about 60 KB. */
        private const val MAX_PHOTO = 80_000

        fun fromJson(o: JSONObject?): Avatar {
            if (o == null) return Avatar()
            return Avatar(
                photo = o.optString("photo").takeIf { it.isNotBlank() && it.length <= MAX_PHOTO },
                dex = o.optInt("dex", 0).takeIf { it in 1..2000 },
                color = o.optInt("color", 0).coerceIn(0, 99),
            )
        }
    }
}
