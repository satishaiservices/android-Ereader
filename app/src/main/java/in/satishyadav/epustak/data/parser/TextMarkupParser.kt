package `in`.satishyadav.epustak.data.parser

import `in`.satishyadav.epustak.domain.model.BookFormat
import `in`.satishyadav.epustak.domain.model.DocumentBlock
import `in`.satishyadav.epustak.domain.model.ParsedBookContent
import `in`.satishyadav.epustak.domain.model.ReflowableSection
import `in`.satishyadav.epustak.domain.model.StyledRun
import `in`.satishyadav.epustak.domain.model.TocEntry

/**
 * Clean parser for TXT, Markdown (.md), HTML (.html/.htm), and RTF (.rtf) documents.
 */
object TextMarkupParser {

    private const val BLOCKS_PER_SECTION = 45

    fun parseTextFormat(
        rawText: String,
        title: String,
        format: BookFormat
    ): ParsedBookContent.Reflowable {
        val blocks = when (format) {
            BookFormat.HTML -> parseHtmlBlocks(rawText)
            BookFormat.MD -> parseMarkdownBlocks(rawText)
            BookFormat.RTF -> parseRtfBlocks(rawText)
            else -> rawText
                .replace("\r\n", "\n")
                .split(Regex("\n{2,}"))
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .map { DocumentBlock.Paragraph(listOf(StyledRun(it))) }
        }

        val safeBlocks = blocks.ifEmpty {
            listOf(DocumentBlock.Paragraph(listOf(StyledRun("(This document is empty.)"))))
        }

        val sections = safeBlocks.chunked(BLOCKS_PER_SECTION).mapIndexed { index, chunk ->
            val secTitle = chunk.filterIsInstance<DocumentBlock.Heading>().firstOrNull()?.text
                ?: "Section ${index + 1}"
            ReflowableSection(index = index, title = secTitle, blocks = chunk)
        }

        return ParsedBookContent.Reflowable(
            title = title,
            author = format.label,
            tocEntries = sections.map { TocEntry(it.title, it.index) },
            sections = sections
        )
    }

    fun parseMarkdownBlocks(markdown: String): List<DocumentBlock> {
        val lines = markdown.replace("\r\n", "\n").lines()
        val blocks = mutableListOf<DocumentBlock>()
        val bulletItems = mutableListOf<List<StyledRun>>()
        val tableBuffer = mutableListOf<List<String>>()
        val paragraphBuffer = StringBuilder()

        fun flushParagraph() {
            val txt = paragraphBuffer.toString().trim()
            paragraphBuffer.setLength(0)
            if (txt.isNotEmpty()) {
                blocks += DocumentBlock.Paragraph(parseInlineMarkdownRuns(txt))
            }
        }

        fun flushBullets() {
            if (bulletItems.isNotEmpty()) {
                blocks += DocumentBlock.BulletList(bulletItems.toList())
                bulletItems.clear()
            }
        }

        fun flushTable() {
            if (tableBuffer.isNotEmpty()) {
                val filtered = tableBuffer.filterNot { row ->
                    row.all { cell -> cell.matches(Regex("^:?-{2,}:?$")) }
                }
                if (filtered.isNotEmpty()) {
                    blocks += DocumentBlock.TableBlock(filtered.first(), filtered.drop(1))
                }
                tableBuffer.clear()
            }
        }

        for (rawLine in lines) {
            val line = rawLine.trimEnd()
            val trimmed = line.trim()

            when {
                trimmed.isEmpty() -> {
                    flushParagraph()
                    flushBullets()
                    flushTable()
                }
                trimmed.startsWith("#") -> {
                    flushParagraph()
                    flushBullets()
                    flushTable()
                    val level = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 6)
                    val text = trimmed.drop(level).trim()
                    if (text.isNotEmpty()) blocks += DocumentBlock.Heading(level, text)
                }
                trimmed.startsWith("|") && trimmed.endsWith("|") -> {
                    flushParagraph()
                    flushBullets()
                    val cells = trimmed.trim('|').split('|').map { it.trim() }
                    tableBuffer += cells
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.matches(Regex("^\\d+\\.\\s+.*")) -> {
                    flushParagraph()
                    flushTable()
                    val itemText = trimmed.replaceFirst(Regex("^([-*]|\\d+\\.)\\s+"), "")
                    bulletItems += parseInlineMarkdownRuns(itemText)
                }
                else -> {
                    flushBullets()
                    flushTable()
                    if (paragraphBuffer.isNotEmpty()) paragraphBuffer.append(' ')
                    paragraphBuffer.append(trimmed)
                }
            }
        }

        flushParagraph()
        flushBullets()
        flushTable()
        return blocks
    }

    private fun parseInlineMarkdownRuns(text: String): List<StyledRun> {
        val regex = Regex("(\\*\\*[^*]+\\*\\*|\\*[^*]+\\*|`[^`]+`)")
        val runs = mutableListOf<StyledRun>()
        var lastIdx = 0
        for (match in regex.findAll(text)) {
            if (match.range.first > lastIdx) {
                runs += StyledRun(text.substring(lastIdx, match.range.first))
            }
            val token = match.value
            when {
                token.startsWith("**") && token.endsWith("**") ->
                    runs += StyledRun(token.substring(2, token.length - 2), isBold = true)
                token.startsWith("*") && token.endsWith("*") ->
                    runs += StyledRun(token.substring(1, token.length - 1), isItalic = true)
                token.startsWith("`") && token.endsWith("`") ->
                    runs += StyledRun(token.substring(1, token.length - 1), isCode = true)
            }
            lastIdx = match.range.last + 1
        }
        if (lastIdx < text.length) {
            runs += StyledRun(text.substring(lastIdx))
        }
        return runs.ifEmpty { listOf(StyledRun(text)) }
    }

    fun extractHtmlTitle(html: String): String? {
        val heading = Regex("<h[1-3][^>]*>(.*?)</h[1-3]>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.getOrNull(1)
        val raw = heading ?: Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.getOrNull(1)
        return raw?.let { decodeHtmlEntities(it.replace(Regex("<[^>]+>"), " ")).trim() }
            ?.takeIf { it.isNotBlank() && it.length <= 120 }
    }

    fun parseHtmlBlocks(
        html: String,
        imageResolver: ((String) -> ByteArray?)? = null
    ): List<DocumentBlock> {
        val cleaned = html
            .replace(Regex("<(script|style|head)[^>]*>.*?</\\1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")

        val blocks = mutableListOf<DocumentBlock>()
        val tokenRegex = Regex(
            "<(h[1-6])[^>]*>(.*?)</\\1>|<li[^>]*>(.*?)</li>|<img[^>]*src=[\"']([^\"']+)[\"'][^>]*/?>|<(p|div|blockquote)[^>]*>(.*?)</\\5>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )

        val pendingBullets = mutableListOf<List<StyledRun>>()
        fun flushBullets() {
            if (pendingBullets.isNotEmpty()) {
                blocks += DocumentBlock.BulletList(pendingBullets.toList())
                pendingBullets.clear()
            }
        }

        val matches = tokenRegex.findAll(cleaned).toList()
        if (matches.isEmpty()) {
            val plain = decodeHtmlEntities(cleaned.replace(Regex("<[^>]+>"), " "))
                .split(Regex("\n{2,}"))
                .map { it.replace(Regex("\\s+"), " ").trim() }
                .filter { it.isNotBlank() }
            return plain.map { DocumentBlock.Paragraph(listOf(StyledRun(it))) }
        }

        for (match in matches) {
            val headingTag = match.groups[1]?.value
            val headingInner = match.groups[2]?.value
            val liInner = match.groups[3]?.value
            val imgSrc = match.groups[4]?.value
            val pInner = match.groups[6]?.value

            when {
                headingTag != null && headingInner != null -> {
                    flushBullets()
                    val level = headingTag.drop(1).toIntOrNull()?.coerceIn(1, 6) ?: 2
                    val text = stripTags(headingInner)
                    if (text.isNotBlank()) blocks += DocumentBlock.Heading(level, text)
                }
                liInner != null -> {
                    val runs = parseInlineHtmlRuns(liInner)
                    if (runs.any { it.text.isNotBlank() }) pendingBullets += runs
                }
                imgSrc != null -> {
                    flushBullets()
                    val bytes = imageResolver?.invoke(imgSrc)
                    if (bytes != null && bytes.isNotEmpty()) {
                        blocks += DocumentBlock.ImageBlock(bytes)
                    }
                }
                pInner != null -> {
                    flushBullets()
                    val runs = parseInlineHtmlRuns(pInner)
                    if (runs.any { it.text.isNotBlank() }) {
                        blocks += DocumentBlock.Paragraph(runs)
                    }
                }
            }
        }
        flushBullets()
        return blocks
    }

    private fun parseInlineHtmlRuns(fragment: String): List<StyledRun> {
        val runs = mutableListOf<StyledRun>()
        val tagRegex = Regex("<(/?)(b|strong|i|em|code)[^>]*>", RegexOption.IGNORE_CASE)
        var bold = false
        var italic = false
        var code = false
        var lastIdx = 0

        for (m in tagRegex.findAll(fragment)) {
            if (m.range.first > lastIdx) {
                val segment = stripTags(fragment.substring(lastIdx, m.range.first))
                if (segment.isNotEmpty()) runs += StyledRun(segment, bold, italic, code)
            }
            val closing = m.groupValues[1] == "/"
            when (m.groupValues[2].lowercase()) {
                "b", "strong" -> bold = !closing
                "i", "em" -> italic = !closing
                "code" -> code = !closing
            }
            lastIdx = m.range.last + 1
        }
        if (lastIdx < fragment.length) {
            val tail = stripTags(fragment.substring(lastIdx))
            if (tail.isNotEmpty()) runs += StyledRun(tail, bold, italic, code)
        }
        return runs
    }

    fun parseRtfBlocks(rtf: String): List<DocumentBlock> {
        val blocks = mutableListOf<DocumentBlock>()
        var currentRuns = mutableListOf<StyledRun>()
        var currentText = StringBuilder()

        data class RtfState(val bold: Boolean, val italic: Boolean, val skipGroup: Boolean)
        val stack = ArrayDeque<RtfState>()
        var bold = false
        var italic = false
        var skipGroup = false

        fun flushRun() {
            if (currentText.isNotEmpty()) {
                currentRuns += StyledRun(currentText.toString(), isBold = bold, isItalic = italic)
                currentText = StringBuilder()
            }
        }

        fun flushParagraph() {
            flushRun()
            val plain = currentRuns.joinToString("") { it.text }.trim()
            if (plain.isNotEmpty()) {
                blocks += DocumentBlock.Paragraph(currentRuns)
            }
            currentRuns = mutableListOf()
        }

        val skipDestinations = setOf(
            "fonttbl", "colortbl", "stylesheet", "info", "pict", "object",
            "header", "footer", "headerl", "headerr", "headerf", "footerl", "footerr", "footerf"
        )

        var i = 0
        while (i < rtf.length) {
            val ch = rtf[i]
            when (ch) {
                '{' -> {
                    stack.addLast(RtfState(bold, italic, skipGroup))
                    i++
                }
                '}' -> {
                    flushRun()
                    val prev = if (stack.isNotEmpty()) stack.removeLast() else RtfState(false, false, false)
                    bold = prev.bold
                    italic = prev.italic
                    skipGroup = prev.skipGroup
                    i++
                }
                '\\' -> {
                    if (i + 1 >= rtf.length) break
                    val next = rtf[i + 1]
                    when {
                        next == '\\' || next == '{' || next == '}' -> {
                            if (!skipGroup) currentText.append(next)
                            i += 2
                        }
                        next == '\'' && i + 3 < rtf.length -> {
                            val hex = rtf.substring(i + 2, i + 4)
                            val byteVal = hex.toIntOrNull(16)
                            if (!skipGroup && byteVal != null) {
                                currentText.append(byteVal.toChar())
                            }
                            i += 4
                        }
                        next == '*' -> {
                            skipGroup = true
                            i += 2
                        }
                        next == '~' -> {
                            if (!skipGroup) currentText.append(' ')
                            i += 2
                        }
                        next == '-' -> {
                            i += 2
                        }
                        next.isLetter() -> {
                            var j = i + 1
                            while (j < rtf.length && rtf[j].isLetter()) j++
                            val word = rtf.substring(i + 1, j)
                            var paramStart = j
                            if (j < rtf.length && (rtf[j] == '-' || rtf[j].isDigit())) {
                                j++
                                while (j < rtf.length && rtf[j].isDigit()) j++
                            }
                            val param = rtf.substring(paramStart, j).toIntOrNull()
                            if (j < rtf.length && rtf[j] == ' ') j++

                            if (word in skipDestinations) {
                                skipGroup = true
                            } else if (!skipGroup) {
                                when (word) {
                                    "par", "line" -> flushParagraph()
                                    "tab" -> currentText.append("    ")
                                    "b" -> {
                                        flushRun()
                                        bold = param != 0
                                    }
                                    "i" -> {
                                        flushRun()
                                        italic = param != 0
                                    }
                                    "u" -> {
                                        if (param != null) {
                                            val code = if (param < 0) param + 65536 else param
                                            currentText.append(code.toChar())
                                        }
                                    }
                                }
                            }
                            i = j
                        }
                        else -> i += 2
                    }
                }
                '\r', '\n' -> i++
                else -> {
                    if (!skipGroup) currentText.append(ch)
                    i++
                }
            }
        }
        flushParagraph()
        return blocks
    }

    private fun stripTags(fragment: String): String =
        decodeHtmlEntities(fragment.replace(Regex("<[^>]+>"), " "))
            .replace(Regex("[ \\t\\r\\n]+"), " ")

    private fun decodeHtmlEntities(text: String): String = text
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&mdash;", "—")
        .replace("&ndash;", "–")
        .replace("&hellip;", "…")
}
