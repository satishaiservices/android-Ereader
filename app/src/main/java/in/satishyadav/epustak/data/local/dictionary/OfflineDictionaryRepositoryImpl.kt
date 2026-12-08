package `in`.satishyadav.epustak.data.local.dictionary

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import `in`.satishyadav.epustak.domain.model.DictionaryEntry
import `in`.satishyadav.epustak.domain.repository.DictionaryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Copies the bundled ~120k-word WordNet 3.1 SQLite dictionary from assets/dictionary.db
 * atomically to noBackupFilesDir and executes read-only indexed queries in <15 ms.
 */
class OfflineDictionaryRepositoryImpl(
    private val context: Context
) : DictionaryRepository {

    companion object {
        private const val ASSET_NAME = "dictionary.db"
        private const val EXPECTED_DB_VERSION = 1
        private val installMutex = Mutex()
    }

    @Volatile
    private var readOnlyDb: SQLiteDatabase? = null

    override suspend fun ensureReady(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            getOrOpenDatabase()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    override suspend fun lookup(query: String): Result<List<DictionaryEntry>> =
        withContext(Dispatchers.IO) {
            try {
                val cleaned = EnglishStemmer.cleanToken(query)
                if (cleaned.isBlank()) return@withContext Result.success(emptyList())

                val db = getOrOpenDatabase()
                val startNs = System.nanoTime()

                var results = queryExact(db, cleaned)
                if (results.isEmpty()) {
                    for (candidate in EnglishStemmer.candidateLemmas(cleaned)) {
                        results = queryByLemmaOrWord(db, candidate)
                        if (results.isNotEmpty()) break
                    }
                }

                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
                Result.success(results.map { it.copy(lookupDurationMs = elapsedMs) })
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(IllegalStateException("Dictionary lookup failed: ${t.message}", t))
            }
        }

    override suspend fun suggest(prefix: String, limit: Int): Result<List<String>> =
        withContext(Dispatchers.IO) {
            try {
                val cleaned = EnglishStemmer.cleanToken(prefix)
                if (cleaned.length < 2) return@withContext Result.success(emptyList())

                val db = getOrOpenDatabase()
                val upperBound = "$cleaned\uFFFF"
                val safeLimit = limit.coerceIn(1, 25).toString()

                val suggestions = ArrayList<String>()
                db.rawQuery(
                    """
                    SELECT DISTINCT word
                    FROM dictionary
                    WHERE word >= ? COLLATE NOCASE AND word < ? COLLATE NOCASE
                    ORDER BY word COLLATE NOCASE ASC
                    LIMIT ?
                    """.trimIndent(),
                    arrayOf(cleaned, upperBound, safeLimit)
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        suggestions += cursor.getString(0)
                    }
                }
                Result.success(suggestions)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }

    private suspend fun getOrOpenDatabase(): SQLiteDatabase {
        readOnlyDb?.let { if (it.isOpen) return it }

        return installMutex.withLock {
            readOnlyDb?.let { if (it.isOpen) return@withLock it }

            val targetFile = File(context.noBackupFilesDir, ASSET_NAME)
            if (!isInstalledAndValid(targetFile)) {
                installAtomically(targetFile)
            }

            SQLiteDatabase.openDatabase(
                targetFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY
            ).also { readOnlyDb = it }
        }
    }

    private fun isInstalledAndValid(file: File): Boolean {
        if (!file.exists() || file.length() < 4096L) return false
        return runCatching {
            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                val version = db.rawQuery("PRAGMA user_version;", null).use { c ->
                    if (c.moveToFirst()) c.getInt(0) else 0
                }
                version == EXPECTED_DB_VERSION
            }
        }.getOrDefault(false)
    }

    private fun installAtomically(targetFile: File) {
        val parent = targetFile.parentFile ?: context.noBackupFilesDir
        if (!parent.exists()) parent.mkdirs()

        val tempFile = File(parent, "$ASSET_NAME.tmp")
        if (tempFile.exists()) tempFile.delete()

        context.assets.open(ASSET_NAME).use { input ->
            FileOutputStream(tempFile).use { output ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                }
                output.flush()
                output.fd.sync()
            }
        }

        if (targetFile.exists()) {
            targetFile.delete()
        }
        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            tempFile.delete()
        }
    }

    private fun queryExact(db: SQLiteDatabase, word: String): List<DictionaryEntry> {
        return runEntryQuery(
            db = db,
            sql = """
                SELECT word, lemma, phonetic, part_of_speech, definition, usage_example, synonyms
                FROM dictionary
                WHERE word = ? COLLATE NOCASE
                ORDER BY id ASC
                LIMIT 8
            """.trimIndent(),
            args = arrayOf(word)
        )
    }

    private fun queryByLemmaOrWord(db: SQLiteDatabase, lemma: String): List<DictionaryEntry> {
        return runEntryQuery(
            db = db,
            sql = """
                SELECT word, lemma, phonetic, part_of_speech, definition, usage_example, synonyms
                FROM dictionary
                WHERE lemma = ? COLLATE NOCASE OR word = ? COLLATE NOCASE
                ORDER BY id ASC
                LIMIT 8
            """.trimIndent(),
            args = arrayOf(lemma, lemma)
        )
    }

    private fun runEntryQuery(
        db: SQLiteDatabase,
        sql: String,
        args: Array<String>
    ): List<DictionaryEntry> {
        val entries = ArrayList<DictionaryEntry>()
        db.rawQuery(sql, args).use { cursor ->
            while (cursor.moveToNext()) {
                val rawSynonyms = cursor.getString(6)
                entries += DictionaryEntry(
                    word = cursor.getString(0),
                    lemma = cursor.getString(1),
                    phonetic = cursor.getString(2),
                    partOfSpeech = cursor.getString(3),
                    definition = cursor.getString(4),
                    usageExample = cursor.getString(5),
                    synonyms = rawSynonyms.split(',')
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                )
            }
        }
        return entries
    }
}
