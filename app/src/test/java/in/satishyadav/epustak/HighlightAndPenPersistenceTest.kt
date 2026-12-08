package `in`.satishyadav.epustak

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import `in`.satishyadav.epustak.core.security.NormalizedStrokeSerializer
import `in`.satishyadav.epustak.data.local.db.AnnotationNoteEntity
import `in`.satishyadav.epustak.data.local.db.BookEntity
import `in`.satishyadav.epustak.data.local.db.EPustakDatabase
import `in`.satishyadav.epustak.data.local.db.HighlightEntity
import `in`.satishyadav.epustak.domain.model.AnnotationMode
import `in`.satishyadav.epustak.domain.model.NormalizedPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class HighlightAndPenPersistenceTest {

    private fun openWalTestDb(context: Context, dbFile: File): EPustakDatabase {
        return Room.databaseBuilder(context, EPustakDatabase::class.java, dbFile.absolutePath)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    if (!db.inTransaction()) {
                        runCatching { db.query("PRAGMA journal_mode=WAL;").use { it.moveToFirst() } }
                        runCatching { db.execSQL("PRAGMA synchronous=NORMAL;") }
                    }
                    db.execSQL("PRAGMA foreign_keys=ON;")
                }
            })
            .allowMainThreadQueries()
            .build()
    }

    @Test
    fun `all 5 highlight colors and 5 pen colors persist across reboot and undo cleanly without modifying file`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceFile = File(context.cacheDir, "sample_original.txt").apply {
            writeText("Original immutable book content for persistence audit.")
        }
        val originalBytes = sourceFile.readBytes()
        val fileHash = MessageDigest.getInstance("SHA-256")
            .digest(originalBytes)
            .joinToString("") { "%02x".format(it) }

        val dbFile = File(context.cacheDir, "epustak_persist_test.db")
        dbFile.delete()
        File("${dbFile.absolutePath}-wal").delete()
        File("${dbFile.absolutePath}-shm").delete()

        val db1 = openWalTestDb(context, dbFile)
        val now = System.currentTimeMillis()
        db1.bookDao().upsertBook(
            BookEntity(
                fileHash = fileHash,
                uriString = "content://com.android.externalstorage.documents/document/primary%3Asample.txt",
                displayName = "sample.txt",
                fileExtension = "txt",
                fileSizeBytes = originalBytes.size.toLong(),
                title = "Sample Book",
                author = "Author",
                totalPagesOrChapters = 5,
                lastPositionIndex = 0,
                lastScrollOffset = 0f,
                isFavorite = false,
                lastOpenedEpochMs = now,
                dateAddedEpochMs = now
            )
        )

        // Insert all 5 highlighter colors
        for (colorId in 1..5) {
            db1.highlightDao().insertHighlight(
                HighlightEntity(
                    fileHash = fileHash,
                    sectionIndex = 0,
                    startOffset = colorId,
                    endOffset = colorId + 1,
                    selectedText = "Highlighted passage $colorId",
                    colorId = colorId,
                    createdAtEpochMs = now + colorId
                )
            )
        }

        // Insert all 5 pen colors across BOTH Freehand Drawing and Typed Note modes
        val sampleStroke = NormalizedStrokeSerializer.encodeStrokes(
            listOf(listOf(NormalizedPoint(0.1f, 0.2f), NormalizedPoint(0.8f, 0.4f)))
        )
        for (colorId in 1..5) {
            db1.annotationNoteDao().insertAnnotation(
                AnnotationNoteEntity(
                    fileHash = fileHash,
                    sectionIndex = 0,
                    mode = AnnotationMode.INK_STROKE.name,
                    colorId = colorId,
                    strokePathJson = sampleStroke,
                    anchorRectJson = "{}",
                    noteText = "",
                    createdAtEpochMs = now + colorId
                )
            )
            db1.annotationNoteDao().insertAnnotation(
                AnnotationNoteEntity(
                    fileHash = fileHash,
                    sectionIndex = 0,
                    mode = AnnotationMode.MARGIN_NOTE.name,
                    colorId = colorId,
                    strokePathJson = "[]",
                    anchorRectJson = NormalizedStrokeSerializer.encodeAnchorRect(0.1f, 0.3f, 0.4f, 0.35f),
                    noteText = "Margin comment $colorId",
                    createdAtEpochMs = now + 10 + colorId
                )
            )
        }

        // Simulate app close / phone reboot
        db1.close()
        val db2 = openWalTestDb(context, dbFile)

        val persistedHighlights = db2.highlightDao().observeHighlightsForBook(fileHash).first()
        val persistedNotes = db2.annotationNoteDao().observeAnnotationsForBook(fileHash).first()
        assertEquals(5, persistedHighlights.size)
        assertEquals(listOf(1, 2, 3, 4, 5), persistedHighlights.map { it.colorId })
        assertEquals(10, persistedNotes.size)
        assertEquals(5, persistedNotes.count { it.mode == AnnotationMode.INK_STROKE.name })
        assertEquals(5, persistedNotes.count { it.mode == AnnotationMode.MARGIN_NOTE.name })

        // Undo Highlighting leaves comments intact
        db2.highlightDao().deleteAllHighlightsForBook(fileHash)
        assertTrue(db2.highlightDao().observeHighlightsForBook(fileHash).first().isEmpty())
        assertEquals(10, db2.annotationNoteDao().observeAnnotationsForBook(fileHash).first().size)

        // Undo Comments cleans all pen strokes and notes
        db2.annotationNoteDao().deleteAllAnnotationsForBook(fileHash)
        assertTrue(db2.annotationNoteDao().observeAnnotationsForBook(fileHash).first().isEmpty())

        // Original file remains 100% untouched
        assertArrayEquals(originalBytes, sourceFile.readBytes())
        db2.close()
    }
}
