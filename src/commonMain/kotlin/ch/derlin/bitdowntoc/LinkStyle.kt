package ch.derlin.bitdowntoc

enum class LinkStyle(private val format: (text: String, anchor: String) -> String) {
    // spaces are not allowed in the destination of a Markdown link
    MARKDOWN({ text, anchor -> "[$text](#${anchor.replace(" ", "%20")})" }),
    WIKILINK({ text, anchor -> if (text == anchor) "[[#$anchor]]" else "[[#$anchor|$text]]" });

    /** Without an [anchor], only the text is shown. */
    fun toLink(text: String, anchor: String?): String =
        if (anchor == null) text else format(text, anchor)
}
