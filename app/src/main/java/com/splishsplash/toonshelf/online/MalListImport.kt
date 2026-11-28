package com.splishsplash.toonshelf.online

import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.MetaSource
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.importer.ImportDraft
import com.splishsplash.toonshelf.importer.ImportFormat
import com.splishsplash.toonshelf.importer.ParseResult
import org.json.JSONObject
import java.io.IOException

/**
 * Pulls a public MyAnimeList list by username with the Client ID — no sign-in. The entries go
 * through the normal import preview, so nothing is saved until you tap Import.
 */
object MalListImport {
    class PrivateListException : IOException("MyAnimeList won't share that list: set it to public in MAL's list settings, then try again.")
    class BadClientIdException : IOException(
        "MyAnimeList says that Client ID isn't valid. Paste the Client ID from myanimelist.net › Account Settings › API (not your username)."
    )

    /** MAL Client IDs are 32 letters and digits (hex). */
    fun looksLikeClientId(s: String?): Boolean = s != null && Regex("[0-9a-fA-F]{32}").matches(s.trim())

    @Throws(IOException::class)
    fun fetch(username: String, clientId: String, kind: MediaKind): ParseResult {
        val anime = kind == MediaKind.ANIME
        val path = if (anime) "animelist" else "mangalist"
        val listFields = if (anime) "list_status{status,score,num_episodes_watched,comments,updated_at}"
        else "list_status{status,score,num_chapters_read,comments,updated_at}"
        val count = if (anime) "num_episodes" else "num_chapters"
        var url: String? = "https://api.myanimelist.net/v2/users/${Http.enc(username.trim())}/$path?limit=1000&nsfw=true" +
            "&fields=" + "$listFields,alternative_titles,$count,media_type,start_date,main_picture,status,genres" +
                (if (anime) ",average_episode_duration" else "")
                .replace("{", "%7B").replace("}", "%7D")
        val drafts = ArrayList<ImportDraft>()
        var page = 0
        while (url != null && page < 20) {
            val json = try {
                Http.request(MetaSource.MYANIMELIST, url, headers = mapOf("X-MAL-CLIENT-ID" to clientId.trim()))
            } catch (e: KeyRejectedException) {
                throw if (e.invalidKey) BadClientIdException() else PrivateListException()
            } ?: throw IOException("No MyAnimeList user called $username")
            val o = JSONObject(json)
            drafts += parsePage(o, kind)
            url = o.optJSONObject("paging")?.optString("next")?.ifEmpty { null }
            page++
        }
        return ParseResult(ImportFormat.MAL_ACCOUNT, drafts, listOf("From ${username.trim()}'s MyAnimeList ${if (anime) "anime" else "manga"} list."))
    }

    /** One page of a user list: each item is a node plus the user's list_status. */
    fun parsePage(o: JSONObject, kind: MediaKind): List<ImportDraft> {
        val data = o.optJSONArray("data") ?: return emptyList()
        return (0 until data.length()).mapNotNull { i ->
            val item = data.optJSONObject(i) ?: return@mapNotNull null
            val node = item.optJSONObject("node") ?: return@mapNotNull null
            val r = MyAnimeListSource.parseNode(node, kind) ?: return@mapNotNull null
            val ls = item.optJSONObject("list_status") ?: JSONObject()
            val status = ReadStatus.fromWord(ls.optString("status").ifEmpty { null })
            val progress = (if (kind == MediaKind.ANIME) ls.optInt("num_episodes_watched") else ls.optInt("num_chapters_read")).takeIf { it > 0 }
            val score = ls.optInt("score").takeIf { it > 0 }?.toDouble()
            val comic = OnlineMapping.enrich(
                Comic(title = r.mainTitle, kind = kind, status = status ?: ReadStatus.PLAN_TO_READ),
                r, now = 0,
            ).copy(
                chapter = progress?.toDouble(),
                score = score,
                review = ls.optString("comments").trim(),
                updatedAt = 0,
            )
            ImportDraft(comic, statusSet = status != null, line = i + 1, kindSet = true)
        }
    }
}
