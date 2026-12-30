package ch.derlin.bitdowntoc

import ch.derlin.bitdowntoc.AnchorAlgorithm.DEFAULT
import ch.derlin.bitdowntoc.AnchorAlgorithm.DEVTO
import ch.derlin.bitdowntoc.AnchorAlgorithm.HASHNODE
import kotlin.test.Test
import kotlin.test.assertEquals

class AnchorsGeneratorTest {

    @Test
    fun testRemoveBoldsAndItalics() {
        mapOf(
            "__hello__ _world_" to "hello world",
            "__hello__ __monde__" to "hello monde",
            "a __b__ c" to "a b c",
            "_x_ __y__ z" to "x y z",
            "__hello_" to "__hello_",
            "__ test _ x __\t__" to "__ test _ x __\t__",
            "_a_ _b_ __c__" to "a b c",
            "раз_два_три _четыре_" to "раз_два_три четыре",
        ).forEach { (input, expected) ->
            assertEquals(expected, input.removeUnderscoreBoldAndItalics())
        }
    }

    @Test
    fun testStripHtml() {
        mapOf(
            "< This is a test" to "< This is a test",
            "< hello world >" to "",
            "<hello> <world>" to " ",
            """<div>x y z</div> <a href="https://hello" style="xxx">link</a> <x>""" to "x y z link "
        ).forEach { (input, expected) ->
            assertEquals(expected, input.stripHtmlTags())
        }
    }

    @Test
    fun testStripMarkdownLinks() {
        mapOf(
            "[ This is a test ](" to "[ This is a test ](",
            "[]()" to "",
            "[hello]()" to "hello",
            "[hello](world!)" to "hello",
            "[h E l l O ](https://whatever.com/eoa#xxx?query=param)" to "h E l l O ",
        ).forEach { (input, expected) ->
            assertEquals(expected, input.stripMarkdownLinks())
        }
    }

    @Test
    fun testNonAsciiTitles() {
        mapOf(
            "Раз Два" to "раз-два",
            "中文 标题" to "中文-标题",
            "हिन्दी" to "हिन्दी",
            "Größe Œuvre Łódź" to "größe-œuvre-łódź",
            "`Раз!` два" to "раз-два",
            "\u2696\uFE0F License" to "\uFE0F-license", // the variation selector is kept
            "1\uFE0F\u20E3 One" to "1\uFE0F\u20E3-one",
            "\uD83D\uDC4B Contact" to "-contact",
        ).forEach { (input, expected) ->
            assertEquals(expected, DEFAULT.toAnchor(input))
            assertEquals(expected, DEFAULT.toAnchor(input, concatSpaces = false))
        }
    }

    @Test
    fun testDevToTitles() {
        // real anchors from dev.to, except the first (from issue #57)
        mapOf(
            "Islands Architecture: Theory and Practice \uD83C\uDFDD\uFE0F\uD83D\uDEDF" to "islands-architecture-theory-and-practice",
            "\uD83D\uDEE0\uFE0F Who's building now" to "whos-building-now",
            "\uD83D\uDDFA\uFE0F Today’s menu" to "todays-menu",
            "\uD83D\uDCF8 Meet ASNIPP (v1) — my little screen buddy" to "meet-asnipp-v1-my-little-screen-buddy",
            "\uD83E\uDE75 A note to the folks who learned the old school way" to
                    "\uD83E\uDE75-a-note-to-the-folks-who-learned-the-old-school-way",
        ).forEach { (input, expected) ->
            assertEquals(expected, DEVTO.toAnchor(input))
        }
    }

    @Test
    fun testAlgorithms() {
        listOf(
            listOf(
                " table-of Content! \uD83D\uDE03 `code` \uD83D\uDE06 \uD83D\uDE0A \uD83D\uDD4A ☮ ✌ ☕",
                "table-of-content-code-",
                "table-of-content--code------",
                "tableof-content-raw-code-endraw-\uD83D\uDD4A-☮-✌",
                "table-of-content-code"
            ),
            listOf(
                "Check out [bitdowntoc](https://bitdowntoc.ch),   It is *awesome*!",
                "check-out-bitdowntoc-it-is-awesome",
                "check-out-bitdowntoc---it-is-awesome",
                "check-out-bitdowntoc-it-is-awesome",
                "check-out-bitdowntochttpsbitdowntocch-it-is-awesome",
            ),
            listOf(
                "'Hello' means ˮBonjourˮ en français héhé â",
                "hello-means-ˮbonjourˮ-en-français-héhé-â",
                "hello-means-ˮbonjourˮ-en-français-héhé-â",
                "hello-means-ˮbonjourˮ-en-français-héhé-â",
                "hello-means-bonjour-en-francais-hehe-a",
            ),
            listOf(
                "' ' ʻ ՚ Ꞌ ꞌ ′ ″ ‴ 〃 \" ˮ",
                "-ʻ-ꞌ-ꞌ-ˮ",
                "--ʻ--ꞌ-ꞌ------ˮ",
                "-ʻ-ꞌ-ꞌ-ˮ",
                "" // NOTE: hashnode will generate random anchors when empty
            ),
            listOf(
                "`<hello href=\"test-hello\">` <hello> `&%£`",
                "hello-hreftest-hello-",
                "hello-hreftest-hello--",
                "-raw-lthello-hreftesthellogt-endraw-raw-amp£-endraw-",
                "amp"
            ),
            listOf(
                "Check out [this AWESOME REPO ❣](https://github.com/derlin/bitdowntoc) (@derlin)  ",
                "check-out-this-awesome-repo-derlin",
                "check-out-this-awesome-repo--derlin",
                "check-out-this-awesome-repo-❣-derlin",
                "check-out-this-awesome-repo-httpsgithubcomderlinbitdowntoc-derlin"
            ),
            listOf(
                "Some __bold__ ? and _i_ t __alic__ _",
                "some-bold-and-i-t-alic-_",
                "some-bold--and-i-t-alic-_",
                "some-bold-and-i-t-alic-",
                "some-bold-and-i-t-alic"
            )
        ).forEach { (input, gitlab, github, devto, hashnode) ->
            assertEquals(gitlab, DEFAULT.toAnchor(input))
            assertEquals(github, DEFAULT.toAnchor(input, concatSpaces = false))
            assertEquals(devto, DEVTO.toAnchor(input))
            // the anchor prefix "heading-" is added after!.
            assertEquals(hashnode, HASHNODE.toAnchor(input))
        }
    }
}
