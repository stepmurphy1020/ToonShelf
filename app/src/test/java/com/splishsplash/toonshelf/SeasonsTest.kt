package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.findCollisions
import com.splishsplash.toonshelf.data.findDuplicateGroups
import com.splishsplash.toonshelf.data.sourceKeys
import com.splishsplash.toonshelf.importer.ImportDraft
import com.splishsplash.toonshelf.importer.ImportPlanner
import com.splishsplash.toonshelf.online.MalListImport
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Seasons are separate entries on MyAnimeList; a shared name must never merge them. */
class SeasonsTest {
    private fun anime(id: Long, title: String, malId: Int?, vararg alts: String) =
        Comic(id = id, title = title, kind = MediaKind.ANIME, malId = malId, altTitles = alts.toList())

    @Test fun seasonsFromAMalListStaySeparate() {
        // Three seasons sharing the Japanese title and a synonym, as MAL often has them.
        val page = JSONObject("""{"data":[
            {"node":{"id":16498,"title":"Shingeki no Kyojin","alternative_titles":{"en":"Attack on Titan","ja":"進撃の巨人","synonyms":["AoT"]},"media_type":"tv","status":"finished_airing","num_episodes":25},
             "list_status":{"status":"completed","score":9,"num_episodes_watched":25}},
            {"node":{"id":25777,"title":"Shingeki no Kyojin Season 2","alternative_titles":{"en":"Attack on Titan Season 2","ja":"進撃の巨人","synonyms":["AoT"]},"media_type":"tv","status":"finished_airing","num_episodes":12},
             "list_status":{"status":"completed","score":8,"num_episodes_watched":12}},
            {"node":{"id":35760,"title":"Shingeki no Kyojin Season 3","alternative_titles":{"en":"Attack on Titan Season 3","ja":"進撃の巨人","synonyms":["AoT"]},"media_type":"tv","status":"finished_airing","num_episodes":12},
             "list_status":{"status":"completed","score":9,"num_episodes_watched":12}}]}""")
        val drafts = MalListImport.parsePage(page, MediaKind.ANIME)
        val rows = ImportPlanner.plan(drafts, emptyList())
        assertEquals(3, rows.size)
        assertTrue(rows.all { it.sourceCount == 1 })
        assertEquals(listOf(25.0, 12.0, 12.0), rows.map { it.draft.comic.chapter })
    }

    @Test fun sameEntryTwiceStillMerges() {
        val a = ImportDraft(anime(0, "Frieren", 52991), statusSet = false, kindSet = true)
        val b = ImportDraft(anime(0, "Sousou no Frieren", 52991), statusSet = false, kindSet = true)
        val rows = ImportPlanner.plan(listOf(a, b), emptyList())
        assertEquals(1, rows.size)
        assertEquals(2, rows[0].sourceCount)
    }

    @Test fun titlesWithoutIdsStillMergeByName() {
        val a = ImportDraft(anime(0, "Frieren", null), statusSet = false)
        val b = ImportDraft(anime(0, "frieren!", null), statusSet = false)
        assertEquals(1, ImportPlanner.plan(listOf(a, b), emptyList()).size)
    }

    @Test fun anEntryWithoutAnIdCannotChainTwoSeasonsTogether() {
        val s1 = anime(1, "Show", 100, "Show X")
        val bridge = anime(2, "Show X", null, "Show Y")
        val s2 = anime(3, "Show Y", 200)
        val groups = findDuplicateGroups(listOf(s1, bridge, s2)).map { g -> g.map { it.id } }
        assertEquals(listOf(listOf(1L, 2L)), groups)
    }

    @Test fun reimportingAfterAnOldMergeAddsTheMissingSeasons() {
        // An entry merged by the old rule: season 1's id, with season 2's titles as alternates.
        val merged = anime(1, "Attack on Titan", 16498, "Attack on Titan Season 2", "進撃の巨人")
        val s2 = ImportDraft(anime(0, "Attack on Titan Season 2", 25777, "進撃の巨人"), statusSet = true, kindSet = true)
        val rows = ImportPlanner.plan(listOf(s2), listOf(merged))
        assertTrue(rows.single().isNew)
    }

    @Test fun savingASeasonByHandIsNotACollision() {
        val shelf = listOf(anime(1, "Attack on Titan", 16498, "進撃の巨人"))
        val s2 = anime(0, "進撃の巨人", 25777)
        assertTrue(findCollisions(shelf, s2.title, s2.altTitles, s2.sourceKeys(), 0, MediaKind.ANIME).isEmpty())
        val sameShow = anime(0, "進撃の巨人", null)
        assertEquals(1, findCollisions(shelf, sameShow.title, sameShow.altTitles, sameShow.sourceKeys(), 0, MediaKind.ANIME).size)
    }
}
