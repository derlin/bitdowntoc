package ch.derlin.bitdowntoc

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.CliktError
import com.github.ajalt.clikt.core.PrintMessage
import com.github.ajalt.clikt.core.context
import com.github.ajalt.clikt.core.main
import com.github.ajalt.clikt.output.MordantHelpFormatter
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.arguments.default
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.eagerOption
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.nullableFlag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.enum
import com.github.ajalt.clikt.parameters.types.int
import com.github.ajalt.clikt.parameters.types.path
import java.io.File
import java.nio.file.Path
import java.util.Properties

private const val GIT_PROPERTIES_FILE = "git.properties"

internal fun ensure(condition: Boolean, msg: () -> String) {
    if (!condition) throw CliktError(msg())
}

class Cli(
    // easy way to override the behavior during tests
    private val readFromStdin: () -> String = { System.`in`.reader().readText() },
) : CliktCommand(name = "bitdowntoc") {

    init {
        context {
            helpFormatter = { MordantHelpFormatter(it, requiredOptionMarker = "*") }
        }
        eagerOption("--version", help = "Show version and exit") {
            throw PrintMessage(versionMessage())
        }
    }

    // arguments cannot be null, so use an empty string
    // Note: we cannot use an InputStream, because we need the filename for the --inplace option
    private val path: String by argument(help = "Markdown file, or '-' to read from stdin").default("")

    private val indentChars: String by BitOptions.indentChars.cliOption()
    private val indentSpaces: Int by BitOptions.indentSpaces.cliOptionInt()

    // these options can also be set by a profile: null means not given on the command line
    private val concatSpaces: Boolean? by BitOptions.concatSpaces.cliOptionNullableBool()
    private val anchorsPrefix: String? by BitOptions.anchorsPrefix.cliOptionNullable()
    private val generateAnchors: Boolean? by BitOptions.generateAnchors.cliOptionNullableBool()
    private val anchorAlgorithm: AnchorAlgorithm? by BitOptions.anchorAlgorithm.cliAlgoOption()
    private val commentStyle: CommentStyle? by BitOptions.commentStyle.cliCommentOption()
    private val linkStyle: LinkStyle? by BitOptions.linkStyle.cliLinkOption()

    private val trimToIndent: Boolean by BitOptions.trimTocIndent.cliOptionBool()
    private val oneshot: Boolean by BitOptions.oneShot.cliOptionBool()
    private val maxLevel: Int by BitOptions.maxLevel.cliOptionInt()

    private val tocOnly: Boolean by option("--toc-only", help = "Only output the TOC")
        .flag(default = false)

    private val profile: BitProfiles? by option("-p", "--profile", help = "Load default options for a specific site")
        .enum<BitProfiles>()

    private val inplace: Boolean by option(
        "--inplace",
        "-i",
        help = "Overwrite input file. This is incompatible with reading from stdin"
    )
        .flag(default = false)

    private val outputFile: Path? by option(
        "-o",
        "--output-file",
        help = "Write the output to a file instead of stdout"
    )
        .path(mustExist = false, canBeDir = false)

    override fun run() {
        ensure(path.isNotBlank()) {
            "Missing argument PATH.\n  Use '-' for stdin."
        }

        // empty means stdin
        val inputFile = path
            .let { if (it == "-") null else File(it) }
            ?.also {
                ensure(it.exists()) { "Path $it doesn't exist." }
                ensure(it.isFile()) { "Path $it is not a file." }
            }

        ensure(!(inputFile == null && inplace)) {
            "--inplace is incompatible with reading from stdin"
        }
        ensure(!(inplace && outputFile != null)) {
            "--inplace and --output are mutually exclusive options"
        }

        val inputText = inputFile?.readText() ?: readFromStdin()
        val output = if (inplace) inputFile else outputFile?.toFile()
        val params = BitGenerator.Params(
            indentChars = indentChars,
            indentSpaces = indentSpaces,
            trimTocIndent = trimToIndent,
            oneShot = oneshot,
            maxLevel = maxLevel
        ).let {
            profile?.applyToParams(it) ?: it
        }.let {
            // explicit options take precedence over the profile
            it.copy(
                generateAnchors = generateAnchors ?: it.generateAnchors,
                anchorAlgorithm = anchorAlgorithm ?: it.anchorAlgorithm,
                anchorsPrefix = anchorsPrefix ?: it.anchorsPrefix,
                commentStyle = commentStyle ?: it.commentStyle,
                linkStyle = linkStyle ?: it.linkStyle,
                concatSpaces = concatSpaces ?: it.concatSpaces,
            )
        }

        try {
            BitGenerator.getWarnings(params, tocOnly)
                ?.forEach { echo(it, err = true) }
            BitGenerator.generate(inputText, params, tocOnly).let {
                (output?.writeText(it)) ?: echo(it)
            }
        } catch (e: BitException) {
            throw CliktError("[Error] ${e.message}")
        }
    }

    private fun BitOption<String>.cliOptionNullable() = option("--$id", help = "$help (default: '$default')")

    private fun BitOption<String>.cliOption() = cliOptionNullable().default(default)

    private fun BitOption<Int>.cliOptionInt() = option("--$id", help = "$help (default: '$default')")
        .int()
        .default(default)

    private fun BitOption<Boolean>.cliOptionBool() = option("--$id", help = "$help (default: $default)")
        .flag("--no-$id", default = default)

    private fun BitOption<Boolean>.cliOptionNullableBool() = option("--$id", help = "$help (default: $default)")
        .nullableFlag("--no-$id")

    private fun BitOption<CommentStyle>.cliCommentOption() = option("--$id", help = "$help (default: $default)")
        .enum<CommentStyle>(ignoreCase = true)

    private fun BitOption<LinkStyle>.cliLinkOption() = option("--$id", help = "$help (default: $default)")
        .enum<LinkStyle>(ignoreCase = true)

    private fun BitOption<AnchorAlgorithm>.cliAlgoOption() = option("--$id", help = "$help (default: $default)")
        .enum<AnchorAlgorithm>(ignoreCase = true)

}

internal fun versionMessage(): String =
    with(Properties()) {
        // git.properties is generated on build by gradle (see gradle-git-properties plugin)
        load(Cli::class.java.classLoader.getResourceAsStream(GIT_PROPERTIES_FILE))
        "BitDownToc Version: ${getProperty("git.build.version")} (sha: ${getProperty("git.commit.id")}).\nDetails:\n" +
                this.entries.joinToString("\n") { (k, v) -> "  ${k.toString().substringAfter("git.")}=$v" }
    }


fun main(args: Array<String>) = Cli().main(args)
