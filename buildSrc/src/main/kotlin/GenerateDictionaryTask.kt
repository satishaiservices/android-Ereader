import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.sql.DriverManager
import java.util.zip.ZipFile

abstract class GenerateDictionaryTask : DefaultTask() {

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val wordnetClasspath: ConfigurableFileCollection

    @get:OutputFile
    abstract val outputDbFile: RegularFileProperty

    private data class SynsetInfo(
        val words: List<String>,
        val definition: String,
        val example: String
    )

    private data class DictRow(
        val word: String,
        val lemma: String,
        val phonetic: String,
        val partOfSpeech: String,
        val definition: String,
        val usageExample: String,
        val synonyms: String
    )

    @TaskAction
    fun generate() {
        val jarFile = wordnetClasspath.files.firstOrNull {
            it.name.contains("extjwnl-data-wn31") && it.name.endsWith(".jar")
        } ?: wordnetClasspath.files.firstOrNull { it.name.endsWith(".jar") }
            ?: error("WordNet 3.1 JAR (extjwnl-data-wn31) not found in wordnetData configuration.")

        val outFile = outputDbFile.get().asFile
        outFile.parentFile.mkdirs()
        val tempOut = File(outFile.parentFile, "${outFile.name}.tmp")
        if (tempOut.exists()) tempOut.delete()

        val ipaMap = loadOptionalCmuIpa()
        val entriesByKey = LinkedHashMap<String, DictRow>(130_000)

        ZipFile(jarFile).use { zip ->
            val entryLookup = zip.entries().asSequence()
                .filter { !it.isDirectory }
                .associateBy { it.name.substringAfterLast('/').lowercase() }

            val posConfigs = listOf(
                Triple("noun", "data.noun", "index.noun"),
                Triple("verb", "data.verb", "index.verb"),
                Triple("adjective", "data.adj", "index.adj"),
                Triple("adverb", "data.adv", "index.adv")
            )

            val primarySenseByLemmaPos = HashMap<String, DictRow>(150_000)
            val singleWordCandidates = ArrayList<DictRow>(90_000)
            val compoundCandidates = ArrayList<DictRow>(80_000)

            for ((posName, dataFileName, indexFileName) in posConfigs) {
                val dataEntry = entryLookup[dataFileName]
                    ?: error("Missing $dataFileName in ${jarFile.name}")
                val indexEntry = entryLookup[indexFileName]
                    ?: error("Missing $indexFileName in ${jarFile.name}")

                val synsets = HashMap<String, SynsetInfo>(90_000)
                BufferedReader(InputStreamReader(zip.getInputStream(dataEntry), StandardCharsets.UTF_8)).use { reader ->
                    reader.lineSequence().forEach { line ->
                        if (line.startsWith("  ") || line.isBlank()) return@forEach
                        val parsed = parseDataLine(line) ?: return@forEach
                        synsets[parsed.first] = parsed.second
                    }
                }

                BufferedReader(InputStreamReader(zip.getInputStream(indexEntry), StandardCharsets.UTF_8)).use { reader ->
                    reader.lineSequence().forEach { line ->
                        if (line.startsWith("  ") || line.isBlank()) return@forEach
                        val tokens = line.split(' ')
                        if (tokens.size < 7) return@forEach
                        val rawLemma = tokens[0]
                        val synsetCnt = tokens[2].toIntOrNull() ?: return@forEach
                        val pCnt = tokens[3].toIntOrNull() ?: return@forEach
                        val offsetStart = 6 + pCnt
                        if (synsetCnt <= 0 || offsetStart >= tokens.size) return@forEach

                        val primaryOffset = tokens[offsetStart]
                        val synset = synsets[primaryOffset] ?: return@forEach

                        val cleanWord = rawLemma.replace('_', ' ')
                        val synonyms = synset.words
                            .filter { !it.equals(cleanWord, ignoreCase = true) }
                            .distinct()
                            .take(6)
                            .joinToString(", ")

                        val row = DictRow(
                            word = cleanWord,
                            lemma = cleanWord,
                            phonetic = resolveIpa(cleanWord, ipaMap),
                            partOfSpeech = posName,
                            definition = synset.definition,
                            usageExample = synset.example,
                            synonyms = synonyms
                        )

                        primarySenseByLemmaPos["${rawLemma.lowercase()}|$posName"] = row
                        if (!cleanWord.contains(' ')) {
                            singleWordCandidates += row
                        } else {
                            compoundCandidates += row
                        }
                    }
                }
            }

            // Include irregular inflections from WordNet *.exc files
            val excConfigs = listOf(
                "noun.exc" to "noun",
                "verb.exc" to "verb",
                "adj.exc" to "adjective",
                "adv.exc" to "adverb"
            )
            val excCandidates = ArrayList<DictRow>(5_000)
            for ((excFile, posName) in excConfigs) {
                val excEntry = entryLookup[excFile] ?: continue
                BufferedReader(InputStreamReader(zip.getInputStream(excEntry), StandardCharsets.UTF_8)).use { reader ->
                    reader.lineSequence().forEach { line ->
                        val parts = line.trim().split(' ')
                        if (parts.size < 2) return@forEach
                        val inflected = parts[0].replace('_', ' ')
                        val baseKey = "${parts[1].lowercase()}|$posName"
                        val baseRow = primarySenseByLemmaPos[baseKey] ?: return@forEach
                        excCandidates += baseRow.copy(
                            word = inflected,
                            lemma = baseRow.lemma,
                            phonetic = resolveIpa(inflected, ipaMap)
                        )
                    }
                }
            }

            fun addRow(row: DictRow) {
                val key = "${row.word.lowercase()}|${row.partOfSpeech}"
                if (!entriesByKey.containsKey(key)) {
                    entriesByKey[key] = row
                }
            }

            // 1. Add all single words + irregular inflections first
            singleWordCandidates.forEach(::addRow)
            excCandidates.forEach(::addRow)

            // 2. Fill up to ~120,000 entries with 2-word / hyphenated lexical phrases
            val targetCount = 120_000
            for (row in compoundCandidates) {
                if (entriesByKey.size >= targetCount) break
                if (row.word.count { it == ' ' } <= 2) {
                    addRow(row)
                }
            }
            if (entriesByKey.size < targetCount) {
                for (row in compoundCandidates) {
                    if (entriesByKey.size >= targetCount) break
                    addRow(row)
                }
            }
        }

        writeSqliteDatabase(tempOut, entriesByKey.values)
        if (outFile.exists()) outFile.delete()
        if (!tempOut.renameTo(outFile)) {
            tempOut.copyTo(outFile, overwrite = true)
            tempOut.delete()
        }
        logger.lifecycle("Generated offline WordNet 3.1 dictionary: ${entriesByKey.size} entries -> ${outFile.absolutePath} (${outFile.length() / 1024} KB)")
    }

    private fun parseDataLine(line: String): Pair<String, SynsetInfo>? {
        val barIdx = line.indexOf(" | ")
        if (barIdx <= 0) return null
        val header = line.substring(0, barIdx).trim().split(' ')
        if (header.size < 6) return null
        val offset = header[0]
        val wCnt = header[3].toIntOrNull(16) ?: return null
        val words = ArrayList<String>(wCnt)
        var idx = 4
        repeat(wCnt) {
            if (idx < header.size) {
                words += header[idx].replace('_', ' ')
            }
            idx += 2
        }

        val gloss = line.substring(barIdx + 3).trim()
        val (definition, example) = splitGloss(gloss)
        if (definition.isBlank()) return null
        return offset to SynsetInfo(words = words, definition = definition, example = example)
    }

    private fun splitGloss(gloss: String): Pair<String, String> {
        val defs = mutableListOf<String>()
        var firstExample = ""
        val current = StringBuilder()
        var inQuotes = false

        for (ch in gloss) {
            when {
                ch == '"' -> {
                    inQuotes = !inQuotes
                    current.append(ch)
                }
                ch == ';' && !inQuotes -> {
                    val part = current.toString().trim()
                    current.setLength(0)
                    if (part.startsWith("\"") && part.endsWith("\"") && part.length >= 2) {
                        if (firstExample.isEmpty()) firstExample = part.substring(1, part.length - 1).trim()
                    } else if (part.isNotBlank()) {
                        defs += part
                    }
                }
                else -> current.append(ch)
            }
        }
        val tail = current.toString().trim()
        if (tail.startsWith("\"") && tail.endsWith("\"") && tail.length >= 2) {
            if (firstExample.isEmpty()) firstExample = tail.substring(1, tail.length - 1).trim()
        } else if (tail.isNotBlank()) {
            defs += tail
        }

        return defs.joinToString("; ") to firstExample
    }

    private fun writeSqliteDatabase(dbFile: File, rows: Collection<DictRow>) {
        Class.forName("org.sqlite.JDBC")
        DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}").use { conn ->
            conn.autoCommit = false
            conn.createStatement().use { stmt ->
                stmt.execute("PRAGMA page_size = 4096;")
                stmt.execute("PRAGMA journal_mode = MEMORY;")
                stmt.execute("PRAGMA synchronous = OFF;")
                stmt.execute(
                    """
                    CREATE TABLE dictionary (
                        id INTEGER PRIMARY KEY,
                        word TEXT NOT NULL,
                        lemma TEXT NOT NULL,
                        phonetic TEXT NOT NULL,
                        part_of_speech TEXT NOT NULL,
                        definition TEXT NOT NULL,
                        usage_example TEXT NOT NULL,
                        synonyms TEXT NOT NULL
                    );
                    """.trimIndent()
                )
            }

            val sql = """
                INSERT INTO dictionary (word, lemma, phonetic, part_of_speech, definition, usage_example, synonyms)
                VALUES (?, ?, ?, ?, ?, ?, ?);
            """.trimIndent()

            conn.prepareStatement(sql).use { ps ->
                var batchCount = 0
                for (row in rows) {
                    ps.setString(1, row.word)
                    ps.setString(2, row.lemma)
                    ps.setString(3, row.phonetic)
                    ps.setString(4, row.partOfSpeech)
                    ps.setString(5, row.definition)
                    ps.setString(6, row.usageExample)
                    ps.setString(7, row.synonyms)
                    ps.addBatch()
                    batchCount++
                    if (batchCount % 5000 == 0) {
                        ps.executeBatch()
                    }
                }
                ps.executeBatch()
            }

            conn.createStatement().use { stmt ->
                stmt.execute("CREATE INDEX idx_dictionary_word_nocase ON dictionary(word COLLATE NOCASE);")
                stmt.execute("CREATE INDEX idx_dictionary_lemma_nocase ON dictionary(lemma COLLATE NOCASE);")
                stmt.execute("PRAGMA user_version = 1;")
            }
            conn.commit()

            conn.autoCommit = true
            conn.createStatement().use { stmt ->
                stmt.execute("ANALYZE;")
                stmt.execute("VACUUM;")
            }
        }
    }

    private fun loadOptionalCmuIpa(): Map<String, String> {
        val map = HashMap<String, String>(135_000)
        try {
            val url = URL("https://raw.githubusercontent.com/menelik3/cmudict-ipa/master/cmudict-0.7b-ipa.txt")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 10000
                instanceFollowRedirects = true
            }
            if (conn.responseCode == 200) {
                BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8)).use { reader ->
                    reader.lineSequence().forEach { line ->
                        if (line.isBlank() || line.startsWith(";;;")) return@forEach
                        val tabIdx = line.indexOf('\t')
                        if (tabIdx <= 0) return@forEach
                        val rawWord = line.substring(0, tabIdx).trim()
                        if (rawWord.endsWith(")")) return@forEach
                        val rawIpa = line.substring(tabIdx + 1).trim().substringBefore(',')
                        if (rawIpa.isNotBlank()) {
                            map[rawWord.lowercase()] = "/${rawIpa.trim()}/"
                        }
                    }
                }
            }
            conn.disconnect()
        } catch (_: Throwable) {
            // Offline or network unavailable during build: deterministic English IPA fallback handles all entries
        }
        return map
    }

    private fun resolveIpa(word: String, ipaMap: Map<String, String>): String {
        val lower = word.lowercase()
        ipaMap[lower]?.let { return it }

        if (lower.contains(' ') || lower.contains('-')) {
            val parts = lower.split(' ', '-').filter { it.isNotBlank() }
            if (parts.isNotEmpty()) {
                val joined = parts.joinToString(" ") { part ->
                    (ipaMap[part] ?: approximateEnglishIpa(part)).trim('/')
                }
                return "/$joined/"
            }
        }
        return approximateEnglishIpa(lower)
    }

    private fun approximateEnglishIpa(word: String): String {
        val clean = word.lowercase().replace(Regex("[^a-z]"), "")
        if (clean.isEmpty()) return "/$word/"
        var s = clean
            .replace("tion", "ʃən")
            .replace("sion", "ʒən")
            .replace("ough", "oʊ")
            .replace("ight", "aɪt")
            .replace("ph", "f")
            .replace("sh", "ʃ")
            .replace("ch", "tʃ")
            .replace("th", "θ")
            .replace("ng", "ŋ")
            .replace("qu", "kw")
            .replace("ee", "iː")
            .replace("oo", "uː")
            .replace("ea", "iː")
            .replace("ai", "eɪ")
            .replace("ay", "eɪ")
            .replace("oa", "oʊ")
            .replace("ou", "aʊ")
            .replace("ow", "aʊ")
            .replace("ck", "k")
            .replace("c", "k")
            .replace("x", "ks")
            .replace("j", "dʒ")
            .replace("y", "j")
        if (s.length > 2 && s.endsWith("e")) {
            s = s.dropLast(1)
        }
        return "/$s/"
    }
}
