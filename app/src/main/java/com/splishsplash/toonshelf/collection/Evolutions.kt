package com.splishsplash.toonshelf.collection

import org.json.JSONObject

/**
 * A Pokémon's evolution line, from PokéAPI's evolution chain. Each stage is a list because some
 * Pokémon branch (Eevee has eight evolutions); most stages hold one Pokémon.
 */
object Evolutions {
    private class Node(val entry: DexEntry, val next: List<Node>)

    private fun node(o: JSONObject): Node? {
        val sp = o.optJSONObject("species") ?: return null
        val number = sp.optString("url").trimEnd('/').substringAfterLast('/').toIntOrNull() ?: return null
        val kids = o.optJSONArray("evolves_to")
        val next = if (kids == null) emptyList() else (0 until kids.length()).mapNotNull { kids.optJSONObject(it)?.let(::node) }
        return Node(DexEntry(number, sp.optString("name")), next)
    }

    /** The chain's url from a /pokemon-species/{n} response. */
    fun chainUrl(speciesJson: String): String? =
        JSONObject(speciesJson).optJSONObject("evolution_chain")?.optString("url")?.ifEmpty { null }

    /**
     * The line through [number]: every stage from the first Pokémon down to it, then on down while
     * there's one way to evolve. Where it branches, the next stage holds every branch.
     */
    fun line(chainJson: String, number: Int): List<List<DexEntry>> {
        val root = JSONObject(chainJson).optJSONObject("chain")?.let(::node) ?: return emptyList()
        fun path(n: Node): List<Node>? {
            if (n.entry.number == number) return listOf(n)
            for (k in n.next) path(k)?.let { return listOf(n) + it }
            return null
        }
        val p = path(root) ?: return emptyList()
        val stages = p.map { listOf(it.entry) }.toMutableList()
        var at = p.last()
        while (at.next.isNotEmpty()) {
            stages += at.next.map { it.entry }
            if (at.next.size > 1) break
            at = at.next.single()
        }
        return stages
    }

    fun artwork(number: Int) = "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/official-artwork/$number.png"
}
