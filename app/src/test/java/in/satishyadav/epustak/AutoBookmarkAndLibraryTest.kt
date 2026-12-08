package `in`.satishyadav.epustak

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import `in`.satishyadav.epustak.data.local.db.EPustakDatabase
import `in`.satishyadav.epustak.data.parser.DocumentParserEngine
import `in`.satishyadav.epustak.data.repository.BookRepositoryImpl
import `in`.satishyadav.epustak.domain.model.BookFormat
import `in`.satishyadav.epustak.domain.usecase.ImportBookUseCase
import `in`.satishyadav.epustak.domain.usecase.ImportMultipleBooksUseCase
import `in`.satishyadav.epustak.domain.usecase.ObserveLibraryUseCase
import `in`.satishyadav.epustak.presentation.library.LibraryTab
import `in`.satishyadav.epustak.presentation.library.LibraryViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import java.io.File
import java.nio.charset.StandardCharsets

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AutoBookmarkAndLibraryTest {

    class InMemorySafProvider : ContentProvider() {
        companion object {
            const val AUTHORITY = "in.satishyadav.epustak.testsaf.autobookmark"
            val files = LinkedHashMap<String, Pair<String, ByteArray>>()
        }

        override fun onCreate(): Boolean = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?
        ): Cursor {
            val key = uri.lastPathSegment.orEmpty()
            val entry = files[key]
            val cursor = MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE))
            if (entry != null) {
                cursor.addRow(arrayOf<Any>(entry.first, entry.second.size.toLong()))
            }
            return cursor
        }

        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            val key = uri.lastPathSegment.orEmpty()
            val entry = files[key] ?: throw java.io.FileNotFoundException(uri.toString())
            val tmp = File(context!!.cacheDir, "saf_${key.hashCode()}_${entry.first}")
            tmp.writeBytes(entry.second)
            return ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY)
        }
    }

    private fun openTestDb(context: Context, dbFile: File): EPustakDatabase =
        Room.databaseBuilder(context, EPustakDatabase::class.java, dbFile.absolutePath)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    if (!db.inTransaction()) {
                        runCatching { db.query("PRAGMA journal_mode=WAL;").use { it.moveToFirst() } }
                    }
                    db.execSQL("PRAGMA foreign_keys=ON;")
                }
            })
            .allowMainThreadQueries()
            .build()

    @Test
    fun `auto bookmark resumes exact position and scroll offset across DB restart and favorites filter works`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Robolectric.setupContentProvider(InMemorySafProvider::class.java, InMemorySafProvider.AUTHORITY)

        val mdContent = (1..10).joinToString("\n\n") { idx ->
            "# Chapter $idx\nParagraph body for chapter $idx with offline ePustak text."
        }.toByteArray(StandardCharsets.UTF_8)
        val txtContent = "Short plain note for library filtering.".toByteArray(StandardCharsets.UTF_8)

        InMemorySafProvider.files["doc1.md"] = "guide.md" to mdContent
        InMemorySafProvider.files["doc2.txt"] = "notes.txt" to txtContent

        val uri1 = "content://${InMemorySafProvider.AUTHORITY}/doc1.md"
        val uri2 = "content://${InMemorySafProvider.AUTHORITY}/doc2.txt"

        val dbFile = File(context.cacheDir, "epustak_autobookmark_test.db").apply { delete() }
        val db1 = openTestDb(context, dbFile)
        val parser1 = DocumentParserEngine(context)
        val repo1 = BookRepositoryImpl(
            context = context,
            bookDao = db1.bookDao(),
            bookmarkDao = db1.bookmarkDao(),
            highlightDao = db1.highlightDao(),
            annotationNoteDao = db1.annotationNoteDao(),
            parserEngine = parser1
        )

        val imported1 = repo1.importDocument(uri1).getOrThrow()
        val imported2 = repo1.importDocument(uri2).getOrThrow()

        // Update Auto-Bookmark and Favorite
        repo1.updateAutoBookmark(imported1.fileHash, positionIndex = 4, scrollOffset = 0.72f, totalUnits = 8)
        repo1.setFavorite(imported1.fileHash, isFavorite = true)

        // Verify traversal URI is rejected during import
        val traversalResult = repo1.importDocument("content://${InMemorySafProvider.AUTHORITY}/../../etc/passwd")
        assertTrue(traversalResult.isFailure)

        // Close DB and reopen to simulate app close / device reboot
        db1.close()
        val db2 = openTestDb(context, dbFile)
        val repo2 = BookRepositoryImpl(
            context = context,
            bookDao = db2.bookDao(),
            bookmarkDao = db2.bookmarkDao(),
            highlightDao = db2.highlightDao(),
            annotationNoteDao = db2.annotationNoteDao(),
            parserEngine = DocumentParserEngine(context)
        )

        val resumed = repo2.observeBook(imported1.fileHash).first()!!
        assertEquals(4, resumed.lastPositionIndex)
        assertEquals(0.72f, resumed.lastScrollOffset, 0.001f)
        assertTrue(resumed.isFavorite)

        val favorites = repo2.observeFavoriteBooks().first()
        assertEquals(1, favorites.size)
        assertEquals(imported1.fileHash, favorites.first().fileHash)

        // LibraryViewModel tab, search, and format filtering
        val vm = LibraryViewModel(
            observeLibraryUseCase = ObserveLibraryUseCase(repo2),
            importBookUseCase = ImportBookUseCase(repo2),
            importMultipleBooksUseCase = ImportMultipleBooksUseCase(repo2),
            bookRepository = repo2
        )
        vm.selectTab(LibraryTab.FAVORITES)
        vm.onSearchQueryChange("guide")
        vm.onFormatSelected(BookFormat.MD)

        val allBooks = repo2.observeBooks().first()
        assertEquals(2, allBooks.size)
        assertFalse(allBooks.first { it.fileHash == imported2.fileHash }.isFavorite)

        db2.close()
    }
}
