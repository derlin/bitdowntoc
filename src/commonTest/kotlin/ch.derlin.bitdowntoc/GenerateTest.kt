package ch.derlin.bitdowntoc

import ch.derlin.bitdowntoc.BitGenerator.Params
import ch.derlin.bitdowntoc.CommentStyle.LIQUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GenerateTest {

    private val obsidian = BitProfiles.OBSIDIAN.applyToParams(Params())

    private fun obsidianToc(input: String, maxLevel: Int = -1) =
        BitGenerator.generate(input, obsidian.copy(oneShot = true, maxLevel = maxLevel), tocOnly = true)

    @Test
    fun obsidianUsesParentsForBothOccurrences() {
        val input = """
            [TOC]

            ## Windows
            ### Installation
            ## Linux
            ### Installation
        """.trimIndent()
        assertEquals(
            """
            - [[#Windows]]
               * [[#Windows#Installation|Installation]]
            - [[#Linux]]
               * [[#Linux#Installation|Installation]]
            """.trimIndent(),
            obsidianToc(input)
        )
        val output = BitGenerator.generate(input, obsidian)
        assertEquals(output, BitGenerator.generate(output, obsidian))
    }

    @Test
    fun obsidianKeepsContextOutsideTheToc() {
        val input = """
            # Windows
            ## Installation
            # Linux
            ```
            ## Example
            ```
            <!--
            ## Example
            -->
            [TOC]
            ## Installation
            ## Example
            ### Details
            ## Other
            #### Details
        """.trimIndent()
        assertEquals(
            """
            - [[#Linux#Installation|Installation]]
            - [[#Example]]
               * [[#Example#Details|Details]]
            - [[#Other]]
            """.trimIndent(),
            obsidianToc(input, maxLevel = 3)
        )
    }

    @Test
    fun obsidianIgnoresTocMarkersInExamples() {
        val input = "~~~\n[TOC]\n~~~\n<!--\n[TOC]\n-->\n## Use the [TOC]"
        val output = BitGenerator.generate(input, obsidian.copy(oneShot = true))
        assertEquals("- [[#Use the [TOC]|Use the [TOC] ]]\n\n$input", output)
    }

    @Test
    fun obsidianRejectsIndistinguishableOrEmptyTargets() {
        assertFailsWith<BitException> { obsidianToc("# Setup\n## Installation\n## *Installation*") }
        assertFailsWith<BitException> { obsidianToc("# C# et .NET\n# C et .NET") }
        assertFailsWith<BitException> { obsidianToc("## !!!") }
    }

    @Test
    fun testImplicitToc() {
        val input = "# heading"

        assertEquals(
            """
            <!-- TOC start (generated with $BITDOWNTOC_URL) -->
            
            - [heading](#heading)
            
            <!-- TOC end -->
            
            # heading
            """.trimIndent(),
            BitGenerator.generate(input, Params(generateAnchors = false))
        )
    }

    @Test
    fun testBasicGeneration() {
        val input = """
        # Title
        
        [TOC]
        
        ## heading
        
        this is a test
        ```code
        ## comment, not header
        ```
        
        ### subheading
        
        test
        
        ## title
        duplicate name
        """.trimIndent()

        assertEquals(
            """
            # Title
            
            <!-- TOC start (generated with $BITDOWNTOC_URL) -->
            
            - [heading](#heading)
               * [subheading](#subheading)
            - [title](#title-1)
            
            <!-- TOC end -->
            
            <!-- TOC --><a name="heading"></a>
            ## heading
            
            this is a test
            ```code
            ## comment, not header
            ```
            
            <!-- TOC --><a name="subheading"></a>
            ### subheading
            
            test
            
            <!-- TOC --><a name="title-1"></a>
            ## title
            duplicate name
            """.trimIndent(),
            BitGenerator.generate(input)
        )
    }

    @Test
    fun testCodeBlocks() {

        assertDoesNotChangeToc(
            """
            * list 1
              ```html
              # not a heading
              ```
            * list 2
                - sublist
                  ```
                  # not a heading either
                  ```
            ```python
            def bar() -> bool:
                return True
            ```
            """
        )

        assertDoesNotChangeToc(
            """
            ~~~
            ## comment, not header
            ~~~
            """.trimIndent()
        )

        assertDoesNotChangeToc(
            """
            ``` Python [title=no]
            ## comment, not header
            ```
            """.trimIndent()
        )

        assertDoesNotChangeToc(
            """
            <!--
            ## comment, not header
            -->

            something <!-- something
            ## html comment start end
            --> # end comment

            <!-- ## comment inline, not header -->
            """.trimIndent()
        )

        assertDoesNotChangeToc(
            """
            - ```
              ## dashes -
              ```
            + ~~~html
              ## tilde +
              ~~~
            * ~~~Python [title=no]
              ## tilde *
              ~~~
            1. ```
               ## dashes 1
               ```
            1234. ```
                  ## dashes 1234
                  ```
            """.trimIndent()
        )

        assertDoesNotChangeToc(
            """
            ````
            # Markdown
            - ```
              code
              ```

            ~~~
            code
            ~~~
            ````
            """.trimIndent()
        )

        assertFailsWith<AssertionError> {
            assertDoesNotChangeToc(
                """
            ````
            code
            ```
            """.trimIndent()
            )
        }
    }

    @Test
    fun testGenerateWithoutAnchors() {

        val input = """
        # HEADING
        
        [TOC]
        
        ## heading
        this is a test [TOC]
        ```code
        ## comment, not header
        ```
        
        ### subheading
        hello
        
        ## heading
        duplicate name
        """.trimIndent()

        assertEquals(
            """
            # HEADING
            
            <!-- TOC start (generated with $BITDOWNTOC_URL) -->
            
            - [heading](#heading-1)
               * [subheading](#subheading)
            - [heading](#heading-2)
            
            <!-- TOC end -->
            
            ## heading
            this is a test [TOC]
            ```code
            ## comment, not header
            ```
            
            ### subheading
            hello
            
            ## heading
            duplicate name
            """.trimIndent(),
            BitGenerator.generate(input, Params(generateAnchors = false))
        )
    }

    @Test
    fun testIndentCharacters() {
        val input = """
        # Some readme
        
        [TOC]
        
        ## heading
        
        this is a test
        ```code
        ## comment, not header
        ```
        
        ### subheading
        
        test
        
        ## heading
        duplicate name
        """.trimIndent()

        assertEquals(
            """
            # Some readme
            
            <!-- TOC start (generated with $BITDOWNTOC_URL) -->
            
            + [heading](#heading)
               + [subheading](#subheading)
            + [heading](#heading-1)
            
            <!-- TOC end -->
            
            <!-- TOC --><a name="heading"></a>
            ## heading
            
            this is a test
            ```code
            ## comment, not header
            ```
            
            <!-- TOC --><a name="subheading"></a>
            ### subheading
            
            test
            
            <!-- TOC --><a name="heading-1"></a>
            ## heading
            duplicate name
            """.trimIndent(),
            BitGenerator.generate(input, Params(indentChars = "+"))
        )
    }

    @Test
    fun testIndentSpaces() {
        val input = """
        # Some readme
        
        [TOC]
        
        ## heading
        
        this is a test
        ```code
        ## comment, not header
        ```
        
        ### subheading
        
        #### nested subheading
        
        test
        
        ## heading
        duplicate name
        """.trimIndent()

        assertEquals(
            """
            # Some readme
            
            <!-- TOC start (generated with $BITDOWNTOC_URL) -->
            
            - [heading](#heading)
                 * [subheading](#subheading)
                      + [nested subheading](#nested-subheading)
            - [heading](#heading-1)
            
            <!-- TOC end -->
            
            <!-- TOC --><a name="heading"></a>
            ## heading
            
            this is a test
            ```code
            ## comment, not header
            ```
            
            <!-- TOC --><a name="subheading"></a>
            ### subheading
            
            <!-- TOC --><a name="nested-subheading"></a>
            #### nested subheading
            
            test
            
            <!-- TOC --><a name="heading-1"></a>
            ## heading
            duplicate name
            """.trimIndent(),
            BitGenerator.generate(input, Params(indentSpaces = 5))
        )
    }

    @Test
    fun testNoText() {
        assertEquals(
            "<!-- TOC start (generated with $BITDOWNTOC_URL) -->\n\n\n\n<!-- TOC end -->\n\n",
            BitGenerator.generate("", Params(generateAnchors = false))
        )
    }

    @Test
    fun testNoHeadingUnderPlaceholder() {
        val input = """
        # Some readme
        
        [TOC]
        """.trimIndent()

        assertEquals(
            """
            # Some readme
            
            <!-- TOC start (generated with $BITDOWNTOC_URL) -->
            
            
            
            <!-- TOC end -->
           """.trimIndent(),
            BitGenerator.generate(input)
        )
    }

    @Test
    fun testOneShot() {
        val input = """
        # Some readme
        ## hello
        """.trimIndent()

        assertEquals(
            """
            - [Some readme](#some-readme)
               * [hello](#hello)
            
            <a name="some-readme"></a>
            # Some readme
            <a name="hello"></a>
            ## hello
           """.trimIndent(),
            BitGenerator.generate(input, Params(oneShot = true))
        )
    }

    @Test
    fun testExistingToc() {
        val input = """
            <!-- TOC start (generated with $BITDOWNTOC_URL) -->
            
            - [heading](#heading)
            
            <!-- TOC end -->
            # heading
            """.trimIndent()

        assertEquals(
            input,
            BitGenerator.generate(input, Params(generateAnchors = false))
        )
    }

    @Test
    fun testExistingTocChangeCommentStyle() {
        val input = """
            <!-- TOC start -->
            
            - [heading](#heading)
            
            <!-- TOC end -->
            <!-- TOC --> <a name="heading"></a>
            # heading
            """.trimIndent()

        assertEquals(
            """
            {%- # TOC start (generated with $BITDOWNTOC_URL) -%}
            
            - [heading](#heading)
            
            {%- # TOC end -%}
            {%- # TOC -%}<a name="heading"></a>
            # heading
            """.trimIndent(),
            BitGenerator.generate(input, Params(generateAnchors = true, commentStyle = LIQUID))
        )
    }

    @Test
    fun testMaxLevel() {
        val input = """
            # h1
            ## h2
            ### h3
            #### h4
            ##### h5
            """.trimIndent()

        assertEquals(
            """
            <!-- TOC start (generated with $BITDOWNTOC_URL) -->
            
            - [h1](#h1)
               * [h2](#h2)
            
            <!-- TOC end -->
            
            <!-- TOC --><a name="h1"></a>
            # h1
            <!-- TOC --><a name="h2"></a>
            ## h2
            ### h3
            #### h4
            ##### h5
            """.trimIndent(),
            BitGenerator.generate(input, Params(generateAnchors = true, maxLevel = 2))
        )
    }


    @Test
    fun testOnlyFirstTOCMarkerIsReplaced() {
        val input = """
            [TOC]
            # h1
            Use [TOC] to control the toc:
            ```
            [TOC]
            ```
            """.trimIndent()

        val output = """
            <!-- TOC start (generated with $BITDOWNTOC_URL) -->
            
            - [h1](#h1)
            
            <!-- TOC end -->
            # h1
            Use [TOC] to control the toc:
            ```
            [TOC]
            ```
            """.trimIndent()

        assertEquals(
            output,
            BitGenerator.generate(input, Params(generateAnchors = false))
        )
        assertEquals(
            output,
            BitGenerator.generate(output, Params(generateAnchors = false))
        )
    }

    @Test
    fun testTocMarkerWithExistingTocWorks() {
        val input = """
            <!-- TOC start (generated with $BITDOWNTOC_URL) -->
            
            - [h1](#h1)
            
            <!-- TOC end -->
            # h1
            Use [TOC] to control the toc:
            ```
            [TOC]
            ```
            """.trimIndent()

        assertEquals(
            input,
            BitGenerator.generate(input, Params(generateAnchors = false))
        )
    }

    @Test
    fun testMissingTocEnd() {
        val input = """
            <!-- TOC start (generated with $BITDOWNTOC_URL) -->
            
            - [h1](#h1)
            
            # h1
            Use [TOC] to control the toc:
            ```
            [TOC]
            ```
            """.trimIndent()

        assertFailsWith<MissingTocEndException>(message = "The document has a TOC start, but is missing a TOC end") {
            BitGenerator.generate(input, Params(generateAnchors = false))

        }
    }


    @Test
    fun testInlineTocMarkerIsNotReplaced() {
        val input = """
            Use `[TOC]` or [TOC] to place it

            [TOC]

            ## heading
        """.trimIndent()
        val expected = """
            Use `[TOC]` or [TOC] to place it

            <!-- TOC start (generated with $BITDOWNTOC_URL) -->

            - [heading](#heading)

            <!-- TOC end -->

            ## heading
        """.trimIndent()
        val params = Params(generateAnchors = false)

        assertEquals(expected, BitGenerator.generate(input, params))
        assertEquals(expected, BitGenerator.generate(expected, params))
    }

    @Test
    fun testInlineCodeDoesNotHideHeadings() {
        listOf(
            "Open with `<!--` in HTML",
            "Open with ``<!--`` in HTML",
            "`<!-- a -->` and <!-- b -->",
            "```one line```",
            "- ```one line``` in a list",
        ).forEach { line ->
            assertEquals(
                "- [before](#before)\n- [after](#after)",
                BitGenerator.generate(
                    "# before\n$line\n# after",
                    Params(generateAnchors = false, oneShot = true),
                    tocOnly = true
                ),
                line
            )
        }
    }

    @Test
    fun testCommentBlockAfterInlineCode() {
        listOf(
            "`<!--` <!--\n# hidden\n-->",
            "`<!-- a -->` <!--\n# hidden\n-->",
            "<!-- `code`\n# hidden\n-->",
        ).forEach { block ->
            assertEquals(
                "- [after](#after)",
                BitGenerator.generate(
                    "$block\n# after",
                    Params(generateAnchors = false, oneShot = true),
                    tocOnly = true
                ),
                block
            )
        }
    }

    private fun assertDoesNotChangeToc(body: String) {
        val input = "## heading 1\n${body}\n## heading 2"

        assertEquals(
            """
            <!-- TOC start (generated with $BITDOWNTOC_URL) -->
        
            - [heading 1](#heading-1)
            - [heading 2](#heading-2)
            
            <!-- TOC end -->
            """.trimIndent() + "\n\n" + input,
            BitGenerator.generate(input, Params(generateAnchors = false))
        )
    }
}
