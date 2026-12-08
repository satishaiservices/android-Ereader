package `in`.satishyadav.epustak

import `in`.satishyadav.epustak.data.local.db.BookEntity
import `in`.satishyadav.epustak.domain.model.Book
import `in`.satishyadav.epustak.domain.model.BookFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookEntityMappingTest {

    @Test
    fun `BookEntity maps fileHash PK and auto-bookmark fields faithfully`() {
        val domain = Book(
            fileHash = "a".repeat(64),
            uriString = "content://com.android.externalstorage.documents/document/primary%3ABooks%2Ftest.epub",
            displayName = "test.epub",
            fileExtension = "epub",
            fileSizeBytes = 102400L,
            title = "Test Book",
            author = "Author Name",
            totalPagesOrChapters = 10,
            lastPositionIndex = 3,
            lastScrollOffset = 0.65f,
            isFavorite = true,
            lastOpenedEpochMs = 1700000000000L,
            dateAddedEpochMs = 1699990000000L
        )

        val entity = BookEntity.fromDomain(domain)
        val roundTripped = entity.toDomain()

        assertEquals(domain.fileHash, roundTripped.fileHash)
        assertEquals(BookFormat.EPUB, roundTripped.format)
        assertEquals(3, roundTripped.lastPositionIndex)
        assertEquals(0.65f, roundTripped.lastScrollOffset, 0.0001f)
        assertTrue(roundTripped.isFavorite)
    }
}
