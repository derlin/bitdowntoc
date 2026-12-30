package ch.derlin.bitdowntoc

// Obsidian matches the source heading, including Markdown link destinations.
// The text to display and the text needed to navigate can therefore differ.
internal class ObsidianLinks {
    private class Heading(val level: Int, val title: String, val parent: Heading?) {
        val key = title.matchKey()
        val label = title.label()
        val descendants = mutableMapOf<String, Int>()

        fun target(): String {
            val source = if (label.matchKey() == key) label else title.replace(markup, " ").replace(spaces, " ")
            val target = if (reserved.containsMatchIn(source)) {
                source.replace(reserved, " ").replace(spaces, " ").trim()
            } else source.trim()
            if (key.isEmpty() || target.matchKey() != key) {
                throw BitException("Invalid Obsidian heading: $title")
            }
            return target
        }
    }

    private val root = Heading(0, "", null)
    private var current = root
    private val entries = mutableListOf<Heading>()

    // Index all headings, even those before [TOC] or beyond --max-level.
    fun add(level: Int, title: String, include: Boolean) {
        while (current !== root && current.level >= level) current = current.parent!!
        current = Heading(level, title, current)
        var ancestor = current.parent
        while (ancestor != null) {
            val counts = ancestor.descendants
            counts[current.key] = (counts[current.key] ?: 0) + 1
            ancestor = ancestor.parent
        }
        if (include) entries += current
    }

    // Only resolve after seeing the whole note: a later duplicate also affects the first link.
    fun render(index: Int): String {
        val heading = entries[index]
        val label = heading.label
        if (label.isEmpty() || "]]" in label || "[[" in label) {
            throw BitException("Invalid Obsidian link text: ${heading.title}")
        }
        var target = heading.target()
        var part = heading
        while (root.descendants[part.key] != 1) {
            val parent = part.parent!!
            if (parent.descendants[part.key] != 1) {
                throw BitException("Ambiguous Obsidian heading: ${heading.title}")
            }
            target = "${parent.target()}#$target"
            part = parent
        }
        // A trailing ']' would close the wikilink early. Obsidian trims the alias.
        if (label.endsWith(']')) return "[[#$target|$label ]]"
        return if (target == label) "[[#$target]]" else "[[#$target|$label]]"
    }

    private companion object {
        // Match Obsidian's stripHeading and stripHeadingForLink respectively.
        val punctuation = Regex("""[!"#$%&()*+,.:;<=>?@^\x60{|}~/\[\]\\\s]+""")
        val reserved = Regex("""[#|^:\\]|%%|\[\[|\]\]""")
        val markup = Regex("""[\x60*\[\]()]""")
        val spaces = Regex("""\s+""")
        val code = Regex("""(\x60+)(.+?)\1""")
        val wiki = Regex("""\[\[(?:[^\]|]*\|)?([^\]]+)\]\]""")
        val link = Regex("""\[([^\]]+)\]\([^()]*(?:\([^()]*\)[^()]*)*\)""")
        val emphasis = Regex("""(\*{1,3})(\S(?:.*?\S)?)\1""")

        fun String.matchKey() = replace(punctuation, " ").trim().lowercase()

        fun String.plainText() = replace(wiki, "$1").replace(link, "$1")
            .removeUnderscoreBoldAndItalics().replace(emphasis, "$2")

        // Markdown syntax inside a code span is literal.
        fun String.label(): String {
            val text = StringBuilder()
            var start = 0
            for (span in code.findAll(this)) {
                text.append(substring(start, span.range.first).plainText())
                text.append(span.groupValues[2])
                start = span.range.last + 1
            }
            return text.append(substring(start).plainText()).toString().trim()
        }
    }
}
