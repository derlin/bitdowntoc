package ch.derlin.bitdowntoc

import ch.derlin.bitdowntoc.AnchorAlgorithm.DEFAULT


class Toc(
    val concatSpaces: Boolean = false,
    levelBoundaries: Pair<Int, Int>? = null,
    val anchorsGenerator: AnchorAlgorithm = DEFAULT,
    val anchorsPrefix: String = "",
    obsidian: Boolean = false,
) {

    private val wikilinks = if (obsidian) ObsidianLinks() else null
    internal val links: MutableMap<String, Int> = mutableMapOf()
    internal val entries: MutableList<TocEntry> = mutableListOf()
    internal val levelBoundaries = levelBoundaries ?: Pair(0, Int.MAX_VALUE)

    data class TocEntry(val indent: Int, val title: String, val link: String)

    internal fun shouldBeAdded(indent: Int): Boolean =
        levelBoundaries.let { (min, max) -> indent in min..max }

    fun addTocEntry(indent: Int, title: String, ignore: Boolean = false): TocEntry? {
        val include = !ignore && shouldBeAdded(indent)
        wikilinks?.add(indent, title, include)

        // always keep track of the links, to properly handle duplicates even if skipped
        var link = anchorsPrefix + anchorsGenerator.toAnchor(title, concatSpaces = concatSpaces)
        val linkCount = links.getOrElse(link) { 0 }
        links[link] = linkCount + 1

        return if (!include) null else {
            // add numbers at the end of the link if it is a duplicate
            if (linkCount > 0) {
                link += "-$linkCount"
            }

            // create the entry
            val entry = TocEntry(indent - 1, anchorsGenerator.escapeTitle(title), link)
            entries += entry
            entry
        }
    }

    fun generateToc(indentCharacters: String, indentSpaces: Int, trimTocIndent: Boolean): String {
        if (this.entries.isEmpty()) return ""
        val minIndent = if (trimTocIndent) entries.minOf { it.indent } else 0
        return entries.indices.joinToString("\n") { index ->
            val (indent, text, link) = entries[index]
            val level = indent - minIndent
            val item = wikilinks?.render(index) ?: "[$text](#$link)"
            " ".repeat(level * indentSpaces) + "${indentCharacters[level % indentCharacters.length]} $item"
        }
    }
}
