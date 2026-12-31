package ch.derlin.bitdowntoc

object BitGenerator {

    private const val NL = "\n"

    private const val tocMarker = "[TOC]"

    private val headerRegex = Regex("(#+) +([^ ]+.*)")
    private val codeSpanRegex = Regex("(`+)(?!`).*?[^`]\\1(?!`)")
    private val codeStartTrimmer = Regex("^\\s*(?:(\\d+\\.)|[*+-])?\\s*")

    data class Params(
        val indentChars: String = BitOptions.indentChars.default,
        val indentSpaces: Int = BitOptions.indentSpaces.default,
        val maxLevel: Int = BitOptions.maxLevel.default,
        val generateAnchors: Boolean = BitOptions.generateAnchors.default,
        val anchorAlgorithm: AnchorAlgorithm = BitOptions.anchorAlgorithm.default,
        val anchorsPrefix: String = BitOptions.anchorsPrefix.default,
        val commentStyle: CommentStyle = BitOptions.commentStyle.default,
        val linkStyle: LinkStyle = BitOptions.linkStyle.default,
        val trimTocIndent: Boolean = BitOptions.trimTocIndent.default,
        val concatSpaces: Boolean = BitOptions.concatSpaces.default,
        val oneShot: Boolean = BitOptions.oneShot.default,
    )

    fun getWarnings(params: Params = Params(), tocOnly: Boolean = false): List<String>? {
        val warnings = mutableListOf<String>()
        if (params.generateAnchors && tocOnly) {
            warnings.add(
                "This TOC requires anchors to exist in the markdown content, " +
                        "but \"TOC only\" is enabled. This may not work as expected."
            )
        }
        return warnings.takeIf { it.isNotEmpty() }
    }

    fun generate(text: String, params: Params = Params(), tocOnly: Boolean = false): String {
        // TODO implement proper logging
        //println("Generating TOC with params: $params")

        val levels = if (params.maxLevel > 0) Pair(0, params.maxLevel) else null
        val toc = Toc(
            concatSpaces = params.concatSpaces,
            levelBoundaries = levels,
            anchorsPrefix = params.anchorsPrefix,
            anchorsGenerator = params.anchorAlgorithm,
            linkStyle = params.linkStyle
        )
        val commenter: Commenter = if (params.oneShot) NoComment() else params.commentStyle

        val lines = text.lines().let {
            // add toc placeholder if not exist
            if (it.hasToc(commenter)) it else listOf(tocMarker, "") + it
        }.toMutableList()

        val iter = lines.listIterator()

        // consume text up to the toc marker
        loop@ while (iter.hasNext()) {
            val line = iter.next().trim()
            when {
                commenter.isTocStart(line) -> {
                    iter.consumeToc(params.commentStyle)
                    iter.set(tocMarker)
                    break@loop
                }

                tocMarker == line -> {
                    break@loop
                }

                iter.consumeBlock(line) -> continue@loop

                else -> line.parseHeader(toc, ignore = true)
            }
        }
        val tocIndex = iter.previousIndex()

        while (iter.hasNext()) {
            val line = iter.next()

            if (iter.consumeBlock(line))
            else if (commenter.isAnchor(line)) iter.remove()
            else {
                line.parseHeader(toc)?.link?.let { link ->
                    if (params.generateAnchors) {
                        iter.set(commenter.toAnchor(link))
                        iter.add(line)
                    }
                }
            }
        }

        val tocString = toc.generateToc(params.indentChars, params.indentSpaces, params.trimTocIndent).let {
            if (params.oneShot) it else commenter.wrapToc(it).asText()
        }

        if (tocOnly) return tocString

        lines[tocIndex] = lines[tocIndex].replaceFirst(tocMarker, tocString)
        return lines.asText()
    }


    private fun String.parseHeader(toc: Toc, ignore: Boolean = false) =
        headerRegex.matchEntire(this)?.let {
            val indent = it.groupValues[1].length
            val title = it.groupValues[2]
            toc.addTocEntry(indent, title, ignore)
        }

    private fun Iterable<String>.hasToc(commenter: Commenter): Boolean {
        val iter = iterator()
        while (iter.hasNext()) {
            val line = iter.next().trim()
            if (line == tocMarker || commenter.isTocStart(line)) return true
            iter.consumeBlock(line)
        }
        return false
    }

    // skip code blocks and HTML comments: they may contain lines that look like headings or TOC markers
    private fun Iterator<String>.consumeBlock(line: String): Boolean =
        consumeCode('`', line) || consumeCode('~', line) || consumeHtmlCommentBlock(line)

    private fun MutableListIterator<String>.consumeToc(commenter: Commenter) {
        this.remove() // remove toc start
        while (this.hasNext()) {
            if (commenter.isTocEnd(this.next())) return
            this.remove()
        }
        throw MissingTocEndException()
    }

    private fun Iterator<String>.consumeCode(char: Char, currentLine: String): Boolean {
        val codeStart = codeStartTrimmer.replace(currentLine, "")
            // We expect at least 3 for code start (```), but 4 is also supported.
            // See https://github.com/derlin/bitdowntoc/issues/65
            .takeIf { it.startsWith("$char".repeat(3)) }
            // a backtick after the opening ones means inline code, e.g. ```code```
            ?.takeUnless { char == '`' && '`' in it.trimStart(char) }
            ?.let { trimmedLine -> trimmedLine.takeWhile { it == char } }
        if (codeStart != null) {
            while (this.hasNext() && !this.next().trim().startsWith(codeStart));
            return true
        }
        return false
    }

    private fun Iterator<String>.consumeHtmlCommentBlock(currentLine: String): Boolean {
        val codeSpans = codeSpanRegex.findAll(currentLine).map { it.range }.toList()
        val htmlCommentStart = Regex("<!--").findAll(currentLine)
            .map { it.range.first }
            .firstOrNull { start -> codeSpans.none { start in it } }

        // we only look for block comments, comments within a single line do not matter
        if (htmlCommentStart != null && currentLine.indexOf("-->", startIndex = htmlCommentStart) < 0) {
            while (this.hasNext() && !this.next().contains("-->"));
            return true
        }
        return false
    }

    private fun Iterable<String>.asText() = this.joinToString(NL)
}
