package `in`.satishyadav.epustak.data.parser

import android.util.Xml
import `in`.satishyadav.epustak.core.security.SafUriValidator
import `in`.satishyadav.epustak.domain.model.DocumentBlock
import `in`.satishyadav.epustak.domain.model.ParsedBookContent
import `in`.satishyadav.epustak.domain.model.ReflowableSection
import `in`.satishyadav.epustak.domain.model.TocEntry
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

/**
 * Pure Kotlin ZIP + XML/XHTML EPUB parser reading container.xml, OPF spine/manifest,
 * NCX/Nav table of contents, styled text blocks, and embedded images.
 */
object EpubParser {

    private const val MAX_ENTRY_BYTES = 3 * 1024 * 1024
    private const val MAX_CHAPTERS = 250

    fun parse(inputStream: InputStream, fallbackTitle: String): ParsedBookContent.Reflowable {
        val entries = LinkedHashMap<String, ByteArray>()

        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            var count = 0
            while (entry != null && count < 600) {
                val name = entry.name
                if (!entry.isDirectory && SafUriValidator.isSafeArchiveEntryName(name)) {
                    val lower = name.lowercase()
                    val isRelevant = lower == "meta-inf/container.xml" ||
                        lower.endsWith(".opf") ||
                        lower.endsWith(".ncx") ||
                        lower.endsWith(".xhtml") ||
                        lower.endsWith(".html") ||
                        lower.endsWith(".htm") ||
                        lower.endsWith(".png") ||
                        lower.endsWith(".jpg") ||
                        lower.endsWith(".jpeg") ||
                        lower.endsWith(".webp") ||
                        lower.endsWith(".gif")
                    if (isRelevant) {
                        entries[name] = readBoundedBytes(zip, MAX_ENTRY_BYTES)
                        count++
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        if (entries.isEmpty()) {
            throw IllegalStateException("EPUB archive contains no readable content.")
        }

        val opfPath = findOpfPath(entries["META-INF/container.xml"])
            ?: entries.keys.firstOrNull { it.endsWith(".opf", ignoreCase = true) }
        val opfData = if (opfPath != null) parseOpf(opfPath, entries[opfPath]) else null

        val orderedPaths = opfData?.spinePaths?.takeIf { it.isNotEmpty() }
            ?: entries.keys.filter {
                it.endsWith(".xhtml", ignoreCase = true) ||
                    it.endsWith(".html", ignoreCase = true) ||
                    it.endsWith(".htm", ignoreCase = true)
            }.sorted()

        val sections = mutableListOf<ReflowableSection>()
        val pathToSectionIdx = HashMap<String, Int>()

        orderedPaths.take(MAX_CHAPTERS).forEachIndexed { idx, path ->
            val rawBytes = findEntry(entries, path) ?: return@forEachIndexed
            val html = rawBytes.toString(StandardCharsets.UTF_8)
            val baseDir = path.substringBeforeLast('/', "")
            val blocks = TextMarkupParser.parseHtmlBlocks(
                html = html,
                imageResolver = { src ->
                    val resolved = resolveRelativePath(baseDir, src)
                    if (resolved != null && SafUriValidator.isSafeArchiveEntryName(resolved)) {
                        findEntry(entries, resolved)
                    } else null
                }
            )
            if (blocks.isNotEmpty()) {
                val chapterTitle = blocks.filterIsInstance<DocumentBlock.Heading>().firstOrNull()?.text
                    ?: TextMarkupParser.extractHtmlTitle(html)
                    ?: "Chapter ${idx + 1}"
                val sectionIdx = sections.size
                pathToSectionIdx[path.lowercase()] = sectionIdx
                sections += ReflowableSection(
                    index = sectionIdx,
                    title = chapterTitle,
                    blocks = blocks
                )
            }
        }

        if (sections.isEmpty()) {
            throw IllegalStateException("No readable chapters found inside this EPUB.")
        }

        val tocEntries = buildToc(entries, opfData, pathToSectionIdx, sections)

        return ParsedBookContent.Reflowable(
            title = opfData?.title?.takeIf { it.isNotBlank() } ?: fallbackTitle.ifBlank { "Untitled EPUB" },
            author = opfData?.author?.takeIf { it.isNotBlank() } ?: "Unknown Author",
            tocEntries = tocEntries,
            sections = sections
        )
    }

    private fun buildToc(
        entries: Map<String, ByteArray>,
        opfData: OpfMetadata?,
        pathToSectionIdx: Map<String, Int>,
        sections: List<ReflowableSection>
    ): List<TocEntry> {
        val navBytes = opfData?.navPath?.let { findEntry(entries, it) }
        val navBaseDir = opfData?.navPath?.substringBeforeLast('/', "").orEmpty()
        if (navBytes != null) {
            val parsedNav = parseNavHtml(navBytes, navBaseDir, pathToSectionIdx)
            if (parsedNav.isNotEmpty()) return parsedNav
        }

        val ncxBytes = opfData?.ncxPath?.let { findEntry(entries, it) }
            ?: entries.entries.firstOrNull { it.key.endsWith(".ncx", ignoreCase = true) }?.value
        val ncxBaseDir = opfData?.ncxPath?.substringBeforeLast('/', "").orEmpty()
        if (ncxBytes != null) {
            val parsedNcx = parseNcx(ncxBytes, ncxBaseDir, pathToSectionIdx)
            if (parsedNcx.isNotEmpty()) return parsedNcx
        }

        return sections.map { TocEntry(title = it.title, sectionIndex = it.index) }
    }

    private fun parseNcx(
        ncxBytes: ByteArray,
        baseDir: String,
        pathToSectionIdx: Map<String, Int>
    ): List<TocEntry> {
        val toc = mutableListOf<TocEntry>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            parser.setInput(ncxBytes.inputStream(), StandardCharsets.UTF_8.name())
            var currentLabel = ""
            var inNavLabel = false
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name.lowercase()) {
                            "navlabel" -> inNavLabel = true
                            "text" -> if (inNavLabel) {
                                currentLabel = runCatching { parser.nextText().trim() }.getOrDefault("")
                            }
                            "content" -> {
                                val src = parser.getAttributeValue(null, "src")?.substringBefore('#')
                                val resolved = resolveRelativePath(baseDir, src.orEmpty())?.lowercase()
                                val sectionIdx = resolved?.let { pathToSectionIdx[it] }
                                if (sectionIdx != null && currentLabel.isNotBlank()) {
                                    toc += TocEntry(title = currentLabel, sectionIndex = sectionIdx)
                                }
                                currentLabel = ""
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name.equals("navLabel", ignoreCase = true)) {
                            inNavLabel = false
                        }
                    }
                }
                event = parser.next()
            }
        }
        return toc
    }

    private fun parseNavHtml(
        navBytes: ByteArray,
        baseDir: String,
        pathToSectionIdx: Map<String, Int>
    ): List<TocEntry> {
        val html = navBytes.toString(StandardCharsets.UTF_8)
        val linkRegex = Regex("<a[^>]*href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        return linkRegex.findAll(html).mapNotNull { match ->
            val href = match.groupValues[1].substringBefore('#')
            val label = match.groupValues[2].replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
            val resolved = resolveRelativePath(baseDir, href)?.lowercase()
            val idx = resolved?.let { pathToSectionIdx[it] }
            if (idx != null && label.isNotBlank()) TocEntry(label, idx) else null
        }.toList()
    }

    private fun findOpfPath(containerBytes: ByteArray?): String? {
        if (containerBytes == null) return null
        return runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(containerBytes.inputStream(), StandardCharsets.UTF_8.name())
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name == "rootfile") {
                    val fullPath = parser.getAttributeValue(null, "full-path")
                    if (!fullPath.isNullOrBlank() && SafUriValidator.isSafeArchiveEntryName(fullPath)) {
                        return@runCatching fullPath
                    }
                }
                event = parser.next()
            }
            null
        }.getOrNull()
    }

    private data class OpfMetadata(
        val title: String?,
        val author: String?,
        val spinePaths: List<String>,
        val ncxPath: String?,
        val navPath: String?
    )

    private fun parseOpf(opfPath: String, opfBytes: ByteArray?): OpfMetadata? {
        if (opfBytes == null) return null
        val baseDir = opfPath.substringBeforeLast('/', "")
        val manifest = HashMap<String, String>()
        val spineIds = mutableListOf<String>()
        var title: String? = null
        var author: String? = null
        var ncxPath: String? = null
        var navPath: String? = null

        return runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            parser.setInput(opfBytes.inputStream(), StandardCharsets.UTF_8.name())
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name.lowercase()) {
                        "title" -> if (title == null) title = runCatching { parser.nextText().trim() }.getOrNull()
                        "creator" -> if (author == null) author = runCatching { parser.nextText().trim() }.getOrNull()
                        "item" -> {
                            val id = parser.getAttributeValue(null, "id")
                            val href = parser.getAttributeValue(null, "href")
                            val mediaType = parser.getAttributeValue(null, "media-type")
                            val properties = parser.getAttributeValue(null, "properties").orEmpty()
                            if (!id.isNullOrBlank() && !href.isNullOrBlank()) {
                                val resolved = resolveRelativePath(baseDir, href)
                                if (resolved != null && SafUriValidator.isSafeArchiveEntryName(resolved)) {
                                    if (mediaType == "application/x-dtbncx+xml") ncxPath = resolved
                                    if (properties.contains("nav")) navPath = resolved
                                    if (mediaType == null || mediaType.contains("html", ignoreCase = true) || mediaType.contains("xml", ignoreCase = true)) {
                                        manifest[id] = resolved
                                    }
                                }
                            }
                        }
                        "itemref" -> {
                            val idref = parser.getAttributeValue(null, "idref")
                            if (!idref.isNullOrBlank()) spineIds += idref
                        }
                    }
                }
                event = parser.next()
            }
            OpfMetadata(
                title = title,
                author = author,
                spinePaths = spineIds.mapNotNull { manifest[it] },
                ncxPath = ncxPath,
                navPath = navPath
            )
        }.getOrNull()
    }

    private fun resolveRelativePath(baseDir: String, rawHref: String): String? {
        if (rawHref.isBlank()) return null
        val combined = if (baseDir.isBlank()) rawHref else "$baseDir/$rawHref"
        val parts = ArrayDeque<String>()
        for (segment in combined.split('/')) {
            when (segment) {
                "", "." -> continue
                ".." -> if (parts.isNotEmpty()) parts.removeLast() else return null
                else -> parts.addLast(segment)
            }
        }
        return parts.joinToString("/")
    }

    private fun findEntry(entries: Map<String, ByteArray>, path: String): ByteArray? =
        entries[path] ?: entries.entries.firstOrNull { it.key.equals(path, ignoreCase = true) }?.value

    private fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray {
        val buffer = ByteArray(8192)
        val out = ByteArrayOutputStream()
        var total = 0
        while (total < maxBytes) {
            val toRead = minOf(buffer.size, maxBytes - total)
            val read = input.read(buffer, 0, toRead)
            if (read <= 0) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toByteArray()
    }
}
