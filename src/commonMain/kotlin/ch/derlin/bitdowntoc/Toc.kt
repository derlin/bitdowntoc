package ch.derlin.bitdowntoc

import ch.derlin.bitdowntoc.AnchorAlgorithm.DEFAULT


class Toc(
    val concatSpaces: Boolean = false,
    levelBoundaries: Pair<Int, Int>? = null,
    val anchorsGenerator: AnchorAlgorithm = DEFAULT,
    val anchorsPrefix: String = "",
    val linkStyle: LinkStyle = LinkStyle.MARKDOWN,
) {

    internal val headings: MutableList<Heading> = mutableListOf()
    internal val entries: MutableList<TocEntry> = mutableListOf()
    internal val levelBoundaries = levelBoundaries ?: Pair(0, Int.MAX_VALUE)

    /** The [link] is null if the heading cannot be linked to. */
    data class TocEntry(val indent: Int, val title: String, val link: String?)

    internal fun shouldBeAdded(indent: Int): Boolean =
        levelBoundaries.let { (min, max) -> indent in min..max }

    fun addTocEntry(indent: Int, title: String, ignore: Boolean = false): TocEntry? {
        val anchor = anchorsPrefix + anchorsGenerator.toAnchor(title, concatSpaces = concatSpaces)
        val heading = Heading(indent, title, anchor)

        val entry = if (ignore || !shouldBeAdded(indent)) null else {
            val link = anchorsGenerator.deduplicate(heading, headings)
            TocEntry(indent - 1, anchorsGenerator.escapeTitle(title), link)
        }

        // always keep track of the headings, to properly handle duplicates even if skipped
        headings += heading
        return entry?.also { entries += it }
    }

    fun generateToc(indentCharacters: String, indentSpaces: Int, trimTocIndent: Boolean): String {
        if (this.entries.isEmpty()) return ""
        val minIndent = if (trimTocIndent) entries.minOf { it.indent } else 0
        return entries.joinToString("\n") { (indent, text, link) ->
            (indent - minIndent).let {
                " ".repeat(it * indentSpaces) + "${indentCharacters[it % indentCharacters.length]} ${linkStyle.toLink(text, link)}"
            }
        }
    }
}
