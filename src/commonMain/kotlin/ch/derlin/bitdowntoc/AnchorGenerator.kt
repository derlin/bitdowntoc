package ch.derlin.bitdowntoc

// This is quite impossible to do it right in Kotlin common,
// but both JS and Java have workarounds
expect fun String.removeDiacritics(): String

enum class AnchorAlgorithm(private val generator: AnchorGenerator) {
    DEFAULT(DefaultAnchorGenerator),
    DEVTO(DevToAnchorGenerator),
    HASHNODE(HashnodeAnchoreGenerator);

    fun toAnchor(title: String, concatSpaces: Boolean = true): String = generator.toAnchor(title)
        .let { if (concatSpaces) it.concatSpaces() else it } // usually, concatSpace is only false for GitHub

    fun escapeTitle(title: String) =
        title.stripMarkdownLinks()

    fun deduplicate(heading: Heading, previous: List<Heading>): String? =
        generator.deduplicate(heading, previous)
}

/** A heading of the document. The [anchor] includes the prefix, but is not deduplicated. */
data class Heading(val level: Int, val title: String, val anchor: String)

interface AnchorGenerator {
    fun toAnchor(title: String): String

    /**
     * Get the final anchor of a [heading], given all the [previous] ones (including those not in the TOC).
     * Return null if it is not possible to link to this heading.
     */
    fun deduplicate(heading: Heading, previous: List<Heading>): String? {
        val count = previous.count { it.anchor == heading.anchor }
        return if (count == 0) heading.anchor else "${heading.anchor}-$count"
    }
}

object DefaultAnchorGenerator : AnchorGenerator {

    // same as \p{Word} in Ruby, used by GitHub. Marks include U+FE0F, which GitHub keeps after stripping an emoji such as ⚖️.
    private val nonWordCharactersRegex = Regex("[^\\p{L}\\p{M}\\p{Nd}\\p{Pc}\\s-]")

    override fun toAnchor(title: String): String =
        title
            .lowercase()
            // text in `` is sanitized (no special chars), but the text is kept
            .transformInlineCode { it.stripNonWordCharacters() }
            // Remove italic and bold using '_' instead of '*'
            .removeUnderscoreBoldAndItalics()
            // other HTML tags <*> are removed
            .stripHtmlTags()
            // for markdown links [a](b), only the text "a" part is kept
            .stripMarkdownLinks()
            // the trim happens before removing characters, so text ending with e.g. " !" will have a trailing "-"
            .trim()
            // everything but letters (any language), marks, digits, underscores and dashes is removed
            .stripNonWordCharacters()
            // finally, spaces are converted to dashes
            // (+ consecutive spaces are merged into one on GitLab, but this is done by the calling function)
            .spacesToDash()

    fun String.stripNonWordCharacters() =
        replace(nonWordCharactersRegex, "")
}


object DevToAnchorGenerator : AnchorGenerator {
    /**
     * The actual implementation is here: https://github.com/forem/forem/blob/main/app/lib/redcarpet/render/html_rouge.rb
     * ```ruby
     * def slugify(string)
     *   stripped_string = ActionView::Base.full_sanitizer.sanitize string
     *   stripped_string.downcase.gsub(EmojiRegex::RGIEmoji, "").strip.gsub(/[[:punct:]]/u, "").gsub(/\s+/, "-")
     *  end
     * ```
     *
     * IMPORTANT: dev.to doesn't handle duplicate anchors (it just adds the same ID multiple times) !
     **/

    // dev.to removes emojis up to Unicode 14 and keeps newer ones such as 🩵.
    // Generated from the "fully-qualified" lines of https://unicode.org/Public/emoji/latest/emoji-test.txt
    private val removedEmojisRegex = Regex(
        "👨[🏻-🏿]‍❤️‍💋‍👨[🏻-🏿]|👩[🏻-🏿]‍❤️‍💋‍👨[🏻-🏿]|👩[🏻-🏿]‍❤️‍💋‍👩[🏻-🏿]|🧑[🏻-🏿]‍❤️‍💋‍🧑[🏻-🏿]|👨[🏻-🏿]‍❤️‍👨[🏻-🏿]|👨‍❤️‍💋‍👨|👩[🏻-🏿]‍❤️‍👨[🏻-🏿]|👩[🏻-🏿]‍❤️‍👩[🏻-🏿]|👩‍❤️‍💋‍👨|👩‍❤️‍💋‍👩|🧑[🏻-🏿]‍❤️‍🧑[🏻-🏿]|🏴󠁧󠁢󠁥󠁮󠁧󠁿|🏴󠁧󠁢󠁳󠁣󠁴󠁿|🏴󠁧󠁢󠁷󠁬󠁳󠁿|👨[🏻-🏿]‍🤝‍👨[🏻-🏿]|👨‍👨‍👦‍👦|👨‍👨‍👧‍👦|👨‍👨‍👧‍👧|👨‍👩‍👦‍👦|👨‍👩‍👧‍👦|👨‍👩‍👧‍👧|👩[🏻-🏿]‍🤝‍👨[🏻-🏿]|👩[🏻-🏿]‍🤝‍👩[🏻-🏿]|👩‍👩‍👦‍👦|👩‍👩‍👧‍👦|👩‍👩‍👧‍👧|🧑[🏻-🏿]‍🤝‍🧑[🏻-🏿]|👨‍❤️‍👨|👩‍❤️‍👨|👩‍❤️‍👩|⛹[🏻-🏿]‍♀️|⛹[🏻-🏿]‍♂️|⛹️‍♀️|⛹️‍♂️|🏃[🏻-🏿]‍♀️|🏃[🏻-🏿]‍♂️|🏄[🏻-🏿]‍♀️|🏄[🏻-🏿]‍♂️|🏊[🏻-🏿]‍♀️|🏊[🏻-🏿]‍♂️|🏋[🏻-🏿]‍♀️|🏋[🏻-🏿]‍♂️|🏋️‍♀️|🏋️‍♂️|🏌[🏻-🏿]‍♀️|🏌[🏻-🏿]‍♂️|🏌️‍♀️|🏌️‍♂️|🏳️‍⚧️|👁️‍🗨️|👨[🏻-🏿]‍⚕️|👨[🏻-🏿]‍⚖️|👨[🏻-🏿]‍✈️|👨‍👦‍👦|👨‍👧‍👦|👨‍👧‍👧|👨‍👨‍👦|👨‍👨‍👧|👨‍👩‍👦|👨‍👩‍👧|👩[🏻-🏿]‍⚕️|👩[🏻-🏿]‍⚖️|👩[🏻-🏿]‍✈️|👩‍👦‍👦|👩‍👧‍👦|👩‍👧‍👧|👩‍👩‍👦|👩‍👩‍👧|👮[🏻-🏿]‍♀️|👮[🏻-🏿]‍♂️|👰[🏻-🏿]‍♀️|👰[🏻-🏿]‍♂️|👱[🏻-🏿]‍♀️|👱[🏻-🏿]‍♂️|👳[🏻-🏿]‍♀️|👳[🏻-🏿]‍♂️|👷[🏻-🏿]‍♀️|👷[🏻-🏿]‍♂️|💁[🏻-🏿]‍♀️|💁[🏻-🏿]‍♂️|💂[🏻-🏿]‍♀️|💂[🏻-🏿]‍♂️|💆[🏻-🏿]‍♀️|💆[🏻-🏿]‍♂️|💇[🏻-🏿]‍♀️|💇[🏻-🏿]‍♂️|🕵[🏻-🏿]‍♀️|🕵[🏻-🏿]‍♂️|🕵️‍♀️|🕵️‍♂️|🙅[🏻-🏿]‍♀️|🙅[🏻-🏿]‍♂️|🙆[🏻-🏿]‍♀️|🙆[🏻-🏿]‍♂️|🙇[🏻-🏿]‍♀️|🙇[🏻-🏿]‍♂️|🙋[🏻-🏿]‍♀️|🙋[🏻-🏿]‍♂️|🙍[🏻-🏿]‍♀️|🙍[🏻-🏿]‍♂️|🙎[🏻-🏿]‍♀️|🙎[🏻-🏿]‍♂️|🚣[🏻-🏿]‍♀️|🚣[🏻-🏿]‍♂️|🚴[🏻-🏿]‍♀️|🚴[🏻-🏿]‍♂️|🚵[🏻-🏿]‍♀️|🚵[🏻-🏿]‍♂️|🚶[🏻-🏿]‍♀️|🚶[🏻-🏿]‍♂️|🤦[🏻-🏿]‍♀️|🤦[🏻-🏿]‍♂️|🤵[🏻-🏿]‍♀️|🤵[🏻-🏿]‍♂️|🤷[🏻-🏿]‍♀️|🤷[🏻-🏿]‍♂️|🤸[🏻-🏿]‍♀️|🤸[🏻-🏿]‍♂️|🤹[🏻-🏿]‍♀️|🤹[🏻-🏿]‍♂️|🤽[🏻-🏿]‍♀️|🤽[🏻-🏿]‍♂️|🤾[🏻-🏿]‍♀️|🤾[🏻-🏿]‍♂️|🦸[🏻-🏿]‍♀️|🦸[🏻-🏿]‍♂️|🦹[🏻-🏿]‍♀️|🦹[🏻-🏿]‍♂️|🧍[🏻-🏿]‍♀️|🧍[🏻-🏿]‍♂️|🧎[🏻-🏿]‍♀️|🧎[🏻-🏿]‍♂️|🧏[🏻-🏿]‍♀️|🧏[🏻-🏿]‍♂️|🧑[🏻-🏿]‍⚕️|🧑[🏻-🏿]‍⚖️|🧑[🏻-🏿]‍✈️|🧑‍🤝‍🧑|🧔[🏻-🏿]‍♀️|🧔[🏻-🏿]‍♂️|🧖[🏻-🏿]‍♀️|🧖[🏻-🏿]‍♂️|🧗[🏻-🏿]‍♀️|🧗[🏻-🏿]‍♂️|🧘[🏻-🏿]‍♀️|🧘[🏻-🏿]‍♂️|🧙[🏻-🏿]‍♀️|🧙[🏻-🏿]‍♂️|🧚[🏻-🏿]‍♀️|🧚[🏻-🏿]‍♂️|🧛[🏻-🏿]‍♀️|🧛[🏻-🏿]‍♂️|🧜[🏻-🏿]‍♀️|🧜[🏻-🏿]‍♂️|🧝[🏻-🏿]‍♀️|🧝[🏻-🏿]‍♂️|🫱[🏻-🏿]‍🫲[🏻-🏿]|\\*️⃣|❤️‍🔥|❤️‍🩹|🏃‍♀️|🏃‍♂️|🏄‍♀️|🏄‍♂️|🏊‍♀️|🏊‍♂️|🏳️‍🌈|🏴‍☠️|🐻‍❄️|👨[🏻-🏿]‍🌾|👨[🏻-🏿]‍🍳|👨[🏻-🏿]‍🍼|👨[🏻-🏿]‍🎓|👨[🏻-🏿]‍🎤|👨[🏻-🏿]‍🎨|👨[🏻-🏿]‍🏫|👨[🏻-🏿]‍🏭|👨[🏻-🏿]‍💻|👨[🏻-🏿]‍💼|👨[🏻-🏿]‍🔧|👨[🏻-🏿]‍🔬|👨[🏻-🏿]‍🚀|👨[🏻-🏿]‍🚒|👨[🏻-🏿]‍🦯|👨[🏻-🏿]‍🦰|👨[🏻-🏿]‍🦱|👨[🏻-🏿]‍🦲|👨[🏻-🏿]‍🦳|👨[🏻-🏿]‍🦼|👨[🏻-🏿]‍🦽|👨‍⚕️|👨‍⚖️|👨‍✈️|👩[🏻-🏿]‍🌾|👩[🏻-🏿]‍🍳|👩[🏻-🏿]‍🍼|👩[🏻-🏿]‍🎓|👩[🏻-🏿]‍🎤|👩[🏻-🏿]‍🎨|👩[🏻-🏿]‍🏫|👩[🏻-🏿]‍🏭|👩[🏻-🏿]‍💻|👩[🏻-🏿]‍💼|👩[🏻-🏿]‍🔧|👩[🏻-🏿]‍🔬|👩[🏻-🏿]‍🚀|👩[🏻-🏿]‍🚒|👩[🏻-🏿]‍🦯|👩[🏻-🏿]‍🦰|👩[🏻-🏿]‍🦱|👩[🏻-🏿]‍🦲|👩[🏻-🏿]‍🦳|👩[🏻-🏿]‍🦼|👩[🏻-🏿]‍🦽|👩‍⚕️|👩‍⚖️|👩‍✈️|👮‍♀️|👮‍♂️|👯‍♀️|👯‍♂️|👰‍♀️|👰‍♂️|👱‍♀️|👱‍♂️|👳‍♀️|👳‍♂️|👷‍♀️|👷‍♂️|💁‍♀️|💁‍♂️|💂‍♀️|💂‍♂️|💆‍♀️|💆‍♂️|💇‍♀️|💇‍♂️|😶‍🌫️|🙅‍♀️|🙅‍♂️|🙆‍♀️|🙆‍♂️|🙇‍♀️|🙇‍♂️|🙋‍♀️|🙋‍♂️|🙍‍♀️|🙍‍♂️|🙎‍♀️|🙎‍♂️|🚣‍♀️|🚣‍♂️|🚴‍♀️|🚴‍♂️|🚵‍♀️|🚵‍♂️|🚶‍♀️|🚶‍♂️|🤦‍♀️|🤦‍♂️|🤵‍♀️|🤵‍♂️|🤷‍♀️|🤷‍♂️|🤸‍♀️|🤸‍♂️|🤹‍♀️|🤹‍♂️|🤼‍♀️|🤼‍♂️|🤽‍♀️|🤽‍♂️|🤾‍♀️|🤾‍♂️|🦸‍♀️|🦸‍♂️|🦹‍♀️|🦹‍♂️|🧍‍♀️|🧍‍♂️|🧎‍♀️|🧎‍♂️|🧏‍♀️|🧏‍♂️|🧑[🏻-🏿]‍🌾|🧑[🏻-🏿]‍🍳|🧑[🏻-🏿]‍🍼|🧑[🏻-🏿]‍🎄|🧑[🏻-🏿]‍🎓|🧑[🏻-🏿]‍🎤|🧑[🏻-🏿]‍🎨|🧑[🏻-🏿]‍🏫|🧑[🏻-🏿]‍🏭|🧑[🏻-🏿]‍💻|🧑[🏻-🏿]‍💼|🧑[🏻-🏿]‍🔧|🧑[🏻-🏿]‍🔬|🧑[🏻-🏿]‍🚀|🧑[🏻-🏿]‍🚒|🧑[🏻-🏿]‍🦯|🧑[🏻-🏿]‍🦰|🧑[🏻-🏿]‍🦱|🧑[🏻-🏿]‍🦲|🧑[🏻-🏿]‍🦳|🧑[🏻-🏿]‍🦼|🧑[🏻-🏿]‍🦽|🧑‍⚕️|🧑‍⚖️|🧑‍✈️|🧔‍♀️|🧔‍♂️|🧖‍♀️|🧖‍♂️|🧗‍♀️|🧗‍♂️|🧘‍♀️|🧘‍♂️|🧙‍♀️|🧙‍♂️|🧚‍♀️|🧚‍♂️|🧛‍♀️|🧛‍♂️|🧜‍♀️|🧜‍♂️|🧝‍♀️|🧝‍♂️|🧞‍♀️|🧞‍♂️|🧟‍♀️|🧟‍♂️|#️⃣|0️⃣|1️⃣|2️⃣|3️⃣|4️⃣|5️⃣|6️⃣|7️⃣|8️⃣|9️⃣|🐈‍⬛|🐕‍🦺|👨‍🌾|👨‍🍳|👨‍🍼|👨‍🎓|👨‍🎤|👨‍🎨|👨‍🏫|👨‍🏭|👨‍👦|👨‍👧|👨‍💻|👨‍💼|👨‍🔧|👨‍🔬|👨‍🚀|👨‍🚒|👨‍🦯|👨‍🦰|👨‍🦱|👨‍🦲|👨‍🦳|👨‍🦼|👨‍🦽|👩‍🌾|👩‍🍳|👩‍🍼|👩‍🎓|👩‍🎤|👩‍🎨|👩‍🏫|👩‍🏭|👩‍👦|👩‍👧|👩‍💻|👩‍💼|👩‍🔧|👩‍🔬|👩‍🚀|👩‍🚒|👩‍🦯|👩‍🦰|👩‍🦱|👩‍🦲|👩‍🦳|👩‍🦼|👩‍🦽|😮‍💨|😵‍💫|🧑‍🌾|🧑‍🍳|🧑‍🍼|🧑‍🎄|🧑‍🎓|🧑‍🎤|🧑‍🎨|🧑‍🏫|🧑‍🏭|🧑‍💻|🧑‍💼|🧑‍🔧|🧑‍🔬|🧑‍🚀|🧑‍🚒|🧑‍🦯|🧑‍🦰|🧑‍🦱|🧑‍🦲|🧑‍🦳|🧑‍🦼|🧑‍🦽|©️|®️|‼️|⁉️|™️|ℹ️|↔️|↕️|↖️|↗️|↘️|↙️|↩️|↪️|⌨️|⏏️|⏭️|⏮️|⏯️|⏱️|⏲️|⏸️|⏹️|⏺️|Ⓜ️|▪️|▫️|▶️|◀️|◻️|◼️|☀️|☁️|☂️|☃️|☄️|☎️|☑️|☘️|☝[🏻-🏿]|☝️|☠️|☢️|☣️|☦️|☪️|☮️|☯️|☸️|☹️|☺️|♀️|♂️|♟️|♠️|♣️|♥️|♦️|♨️|♻️|♾️|⚒️|⚔️|⚕️|⚖️|⚗️|⚙️|⚛️|⚜️|⚠️|⚧️|⚰️|⚱️|⛈️|⛏️|⛑️|⛓️|⛩️|⛰️|⛱️|⛴️|⛷️|⛸️|⛹[🏻-🏿]|⛹️|✂️|✈️|✉️|✊[🏻-🏿]|✋[🏻-🏿]|✌[🏻-🏿]|✌️|✍[🏻-🏿]|✍️|✏️|✒️|✔️|✖️|✝️|✡️|✳️|✴️|❄️|❇️|❣️|❤️|➡️|⤴️|⤵️|⬅️|⬆️|⬇️|〰️|〽️|㊗️|㊙️|🅰️|🅱️|🅾️|🅿️|🇦🇨|🇦🇩|🇦🇪|🇦🇫|🇦🇬|🇦🇮|🇦🇱|🇦🇲|🇦🇴|🇦🇶|🇦🇷|🇦🇸|🇦🇹|🇦🇺|🇦🇼|🇦🇽|🇦🇿|🇧🇦|🇧🇧|🇧🇩|🇧🇪|🇧🇫|🇧🇬|🇧🇭|🇧🇮|🇧🇯|🇧🇱|🇧🇲|🇧🇳|🇧🇴|🇧🇶|🇧🇷|🇧🇸|🇧🇹|🇧🇻|🇧🇼|🇧🇾|🇧🇿|🇨🇦|🇨🇨|🇨🇩|🇨🇫|🇨🇬|🇨🇭|🇨🇮|🇨🇰|🇨🇱|🇨🇲|🇨🇳|🇨🇴|🇨🇵|🇨🇷|🇨🇺|🇨🇻|🇨🇼|🇨🇽|🇨🇾|🇨🇿|🇩🇪|🇩🇬|🇩🇯|🇩🇰|🇩🇲|🇩🇴|🇩🇿|🇪🇦|🇪🇨|🇪🇪|🇪🇬|🇪🇭|🇪🇷|🇪🇸|🇪🇹|🇪🇺|🇫🇮|🇫🇯|🇫🇰|🇫🇲|🇫🇴|🇫🇷|🇬🇦|🇬🇧|🇬🇩|🇬🇪|🇬🇫|🇬🇬|🇬🇭|🇬🇮|🇬🇱|🇬🇲|🇬🇳|🇬🇵|🇬🇶|🇬🇷|🇬🇸|🇬🇹|🇬🇺|🇬🇼|🇬🇾|🇭🇰|🇭🇲|🇭🇳|🇭🇷|🇭🇹|🇭🇺|🇮🇨|🇮🇩|🇮🇪|🇮🇱|🇮🇲|🇮🇳|🇮🇴|🇮🇶|🇮🇷|🇮🇸|🇮🇹|🇯🇪|🇯🇲|🇯🇴|🇯🇵|🇰🇪|🇰🇬|🇰🇭|🇰🇮|🇰🇲|🇰🇳|🇰🇵|🇰🇷|🇰🇼|🇰🇾|🇰🇿|🇱🇦|🇱🇧|🇱🇨|🇱🇮|🇱🇰|🇱🇷|🇱🇸|🇱🇹|🇱🇺|🇱🇻|🇱🇾|🇲🇦|🇲🇨|🇲🇩|🇲🇪|🇲🇫|🇲🇬|🇲🇭|🇲🇰|🇲🇱|🇲🇲|🇲🇳|🇲🇴|🇲🇵|🇲🇶|🇲🇷|🇲🇸|🇲🇹|🇲🇺|🇲🇻|🇲🇼|🇲🇽|🇲🇾|🇲🇿|🇳🇦|🇳🇨|🇳🇪|🇳🇫|🇳🇬|🇳🇮|🇳🇱|🇳🇴|🇳🇵|🇳🇷|🇳🇺|🇳🇿|🇴🇲|🇵🇦|🇵🇪|🇵🇫|🇵🇬|🇵🇭|🇵🇰|🇵🇱|🇵🇲|🇵🇳|🇵🇷|🇵🇸|🇵🇹|🇵🇼|🇵🇾|🇶🇦|🇷🇪|🇷🇴|🇷🇸|🇷🇺|🇷🇼|🇸🇦|🇸🇧|🇸🇨|🇸🇩|🇸🇪|🇸🇬|🇸🇭|🇸🇮|🇸🇯|🇸🇰|🇸🇱|🇸🇲|🇸🇳|🇸🇴|🇸🇷|🇸🇸|🇸🇹|🇸🇻|🇸🇽|🇸🇾|🇸🇿|🇹🇦|🇹🇨|🇹🇩|🇹🇫|🇹🇬|🇹🇭|🇹🇯|🇹🇰|🇹🇱|🇹🇲|🇹🇳|🇹🇴|🇹🇷|🇹🇹|🇹🇻|🇹🇼|🇹🇿|🇺🇦|🇺🇬|🇺🇲|🇺🇳|🇺🇸|🇺🇾|🇺🇿|🇻🇦|🇻🇨|🇻🇪|🇻🇬|🇻🇮|🇻🇳|🇻🇺|🇼🇫|🇼🇸|🇽🇰|🇾🇪|🇾🇹|🇿🇦|🇿🇲|🇿🇼|🈂️|🈷️|🌡️|🌤️|🌥️|🌦️|🌧️|🌨️|🌩️|🌪️|🌫️|🌬️|🌶️|🍽️|🎅[🏻-🏿]|🎖️|🎗️|🎙️|🎚️|🎛️|🎞️|🎟️|🏂[🏻-🏿]|🏃[🏻-🏿]|🏄[🏻-🏿]|🏇[🏻-🏿]|🏊[🏻-🏿]|🏋[🏻-🏿]|🏋️|🏌[🏻-🏿]|🏌️|🏍️|🏎️|🏔️|🏕️|🏖️|🏗️|🏘️|🏙️|🏚️|🏛️|🏜️|🏝️|🏞️|🏟️|🏳️|🏵️|🏷️|🐿️|👁️|👂[🏻-🏿]|👃[🏻-🏿]|👆[🏻-🏿]|👇[🏻-🏿]|👈[🏻-🏿]|👉[🏻-🏿]|👊[🏻-🏿]|👋[🏻-🏿]|👌[🏻-🏿]|👍[🏻-🏿]|👎[🏻-🏿]|👏[🏻-🏿]|👐[🏻-🏿]|👦[🏻-🏿]|👧[🏻-🏿]|👨[🏻-🏿]|👩[🏻-🏿]|👫[🏻-🏿]|👬[🏻-🏿]|👭[🏻-🏿]|👮[🏻-🏿]|👰[🏻-🏿]|👱[🏻-🏿]|👲[🏻-🏿]|👳[🏻-🏿]|👴[🏻-🏿]|👵[🏻-🏿]|👶[🏻-🏿]|👷[🏻-🏿]|👸[🏻-🏿]|👼[🏻-🏿]|💁[🏻-🏿]|💂[🏻-🏿]|💃[🏻-🏿]|💅[🏻-🏿]|💆[🏻-🏿]|💇[🏻-🏿]|💏[🏻-🏿]|💑[🏻-🏿]|💪[🏻-🏿]|📽️|🕉️|🕊️|🕯️|🕰️|🕳️|🕴[🏻-🏿]|🕴️|🕵[🏻-🏿]|🕵️|🕶️|🕷️|🕸️|🕹️|🕺[🏻-🏿]|🖇️|🖊️|🖋️|🖌️|🖍️|🖐[🏻-🏿]|🖐️|🖕[🏻-🏿]|🖖[🏻-🏿]|🖥️|🖨️|🖱️|🖲️|🖼️|🗂️|🗃️|🗄️|🗑️|🗒️|🗓️|🗜️|🗝️|🗞️|🗡️|🗣️|🗨️|🗯️|🗳️|🗺️|🙅[🏻-🏿]|🙆[🏻-🏿]|🙇[🏻-🏿]|🙋[🏻-🏿]|🙌[🏻-🏿]|🙍[🏻-🏿]|🙎[🏻-🏿]|🙏[🏻-🏿]|🚣[🏻-🏿]|🚴[🏻-🏿]|🚵[🏻-🏿]|🚶[🏻-🏿]|🛀[🏻-🏿]|🛋️|🛌[🏻-🏿]|🛍️|🛎️|🛏️|🛠️|🛡️|🛢️|🛣️|🛤️|🛥️|🛩️|🛰️|🛳️|🤌[🏻-🏿]|🤏[🏻-🏿]|🤘[🏻-🏿]|🤙[🏻-🏿]|🤚[🏻-🏿]|🤛[🏻-🏿]|🤜[🏻-🏿]|🤝[🏻-🏿]|🤞[🏻-🏿]|🤟[🏻-🏿]|🤦[🏻-🏿]|🤰[🏻-🏿]|🤱[🏻-🏿]|🤲[🏻-🏿]|🤳[🏻-🏿]|🤴[🏻-🏿]|🤵[🏻-🏿]|🤶[🏻-🏿]|🤷[🏻-🏿]|🤸[🏻-🏿]|🤹[🏻-🏿]|🤽[🏻-🏿]|🤾[🏻-🏿]|🥷[🏻-🏿]|🦵[🏻-🏿]|🦶[🏻-🏿]|🦸[🏻-🏿]|🦹[🏻-🏿]|🦻[🏻-🏿]|🧍[🏻-🏿]|🧎[🏻-🏿]|🧏[🏻-🏿]|🧑[🏻-🏿]|🧒[🏻-🏿]|🧓[🏻-🏿]|🧔[🏻-🏿]|🧕[🏻-🏿]|🧖[🏻-🏿]|🧗[🏻-🏿]|🧘[🏻-🏿]|🧙[🏻-🏿]|🧚[🏻-🏿]|🧛[🏻-🏿]|🧜[🏻-🏿]|🧝[🏻-🏿]|🫃[🏻-🏿]|🫄[🏻-🏿]|🫅[🏻-🏿]|🫰[🏻-🏿]|🫱[🏻-🏿]|🫲[🏻-🏿]|🫳[🏻-🏿]|🫴[🏻-🏿]|🫵[🏻-🏿]|🫶[🏻-🏿]|[⌚⌛⏩-⏬⏰⏳◽◾☔☕♈-♓♿⚓⚡⚪⚫⚽⚾⛄⛅⛎⛔⛪⛲⛳⛵⛺⛽✅✊✋✨❌❎❓-❕❗➕-➗➰➿⬛⬜⭐⭕🀄🃏🆎🆑-🆚🈁🈚🈯🈲-🈶🈸-🈺🉐🉑🌀-🌠🌭-🌵🌷-🍼🍾-🎓🎠-🏊🏏-🏓🏠-🏰🏴🏸-🐾👀👂-📼📿-🔽🕋-🕎🕐-🕧🕺🖕🖖🖤🗻-🙏🚀-🛅🛌🛐-🛒🛕-🛗🛝-🛟🛫🛬🛴-🛼🟠-🟫🟰🤌-🤺🤼-🥅🥇-🦯🦴-🧿🩰-🩴🩸-🩼🪀-🪆🪐-🪬🪰-🪺🫀-🫅🫐-🫙🫠-🫧🫰-🫶]"
    )

    // equivalent of [[:punct:]] in Ruby: Unicode punctuation and the ASCII symbols
    private val punctuationRegex = Regex("[\\p{P}$+<=>^`|~]")


    override fun toAnchor(title: String): String = title
        .lowercase()
        // HTML in `` are escaped (we thus end with extra "lt" and "gt" in the anchor), but not removed completely
        .transformInlineCode { it.escapeHtmlEntities() }
        // other HTML tags <*> are removed
        .stripHtmlTags()
        // for markdown links [a](b), only the text "a" part is kept
        .stripMarkdownLinks()
        // devto transforms <, >, & into &lt; &gt; and &amp; before stripping punctuation -> lt, gt, amp
        .escapeHtmlEntities()
        // emojis are removed, except those displayed as text by default (e.g. ✌ without U+FE0F)
        .replace(removedEmojisRegex, "")
        // weirdly enough, the trim is done before removing punctuation
        .trim()
        // backticks become "-raw-" / "-endraw-"
        // beware though: if an unclosed backtick is found before the title, it messes up the order!
        // let's assume people write good markdown...
        .replaceBackTicksWithRawMarker()
        // finally, punctuation characters are removed
        .replace(punctuationRegex, "")
        // and spaces converted to dashes (+ consecutive spaces are merged into one, but this is done by the calling function)
        .spacesToDash()

    private fun String.replaceBackTicksWithRawMarker(): String {
        var num = 0
        return map {
            if (it == '`') {
                if (num++ % 2 == 0) " raw " else " endraw "// don't use "-" since they are stripped later
            } else it
        }.joinToString("")
    }
}

object HashnodeAnchoreGenerator : AnchorGenerator {
    private val nonLetterDigitDashesOrSpaceRegex = Regex("[^a-zA-Z0-9 -]")

    override fun toAnchor(title: String): String = title
        .lowercase()
        // all HTML tags <*> are removed
        .stripHtmlTags()
        // code blocks are kept as is
        .transformInlineCode { it }
        // hashnode doesn't treat markdown links specially, so [a](https://b.com) => ahttpsbcom,
        // but transforms <, >, & into &lt; &gt; and &amp; before stripping punctuation -> lt, gt, amp
        .escapeHtmlEntities()
        // all accents are removed, but the letter stays: û => u, é => e, ...
        .removeDiacritics() // implementation-specific
        // all non-letters/digits are replaced with nothing (+ consecutive spaces are merged into one, but this is done by the calling function)
        .replace(nonLetterDigitDashesOrSpaceRegex, "")
        // and leading and trailing spaces are removed
        .trim()
        .spacesToDash()
}

private val codeRegex = Regex("`(.*?)`")
internal fun String.transformInlineCode(transform: (String) -> String) =
    codeRegex.findAll(this).fold(this) { acc, match ->
        val insideText = match.groupValues[1]
        acc.replace(match.value, "`${transform(insideText)}`")
    }


private val spacesRegex = Regex("\\s")
internal fun String.spacesToDash() =
    replace(spacesRegex, "-")


private val htmlTagsRegex = Regex("<.*?>")
internal fun String.stripHtmlTags() =
    replace(htmlTagsRegex, "")


private val markdownLinkRegex = Regex("\\[([^\\]]*)\\]\\([^)]*\\)")
internal fun String.stripMarkdownLinks(replacement: String = "$1") =
    replace(markdownLinkRegex, replacement)


private val concatRegex = Regex("--+")
internal fun String.concatSpaces() =
    replace(concatRegex, "-")

// \b only knows ASCII letters in JS and recent JVMs, so "раз_два_три" would lose its underscores
private const val wordChars = "\\p{L}\\p{M}\\p{Nd}_"
private val underscoreBoldAndItalicsRegexes = listOf("__", "_").map {
    Regex("(^|[^$wordChars])$it([^_\\s]|[^_\\s].*?[^_\\s])$it(?![$wordChars])")
}

internal fun String.removeUnderscoreBoldAndItalics() =
    underscoreBoldAndItalicsRegexes.fold(this) { s, regex ->
        s.replace(regex, "$1$2")
    }

internal fun String.escapeHtmlEntities() = this
    // don't use "&;" since this function can be called twice !
    .replace("&", "amp")
    .replace("<", "lt")
    .replace(">", "gt")