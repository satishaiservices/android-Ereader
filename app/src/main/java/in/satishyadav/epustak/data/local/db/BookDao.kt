package `in`.satishyadav.epustak.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY lastOpenedEpochMs DESC, dateAddedEpochMs DESC")
    fun observeAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE isFavorite = 1 ORDER BY lastOpenedEpochMs DESC, dateAddedEpochMs DESC")
    fun observeFavoriteBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE fileHash = :fileHash LIMIT 1")
    fun observeBookByHash(fileHash: String): Flow<BookEntity?>

    @Query("SELECT * FROM books WHERE fileHash = :fileHash LIMIT 1")
    suspend fun findByHash(fileHash: String): BookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBook(book: BookEntity)

    @Query(
        """
        UPDATE books
        SET uriString = :uriString,
            displayName = :displayName,
            lastOpenedEpochMs = :openedAtMs
        WHERE fileHash = :fileHash
        """
    )
    suspend fun refreshUriAndOpened(
        fileHash: String,
        uriString: String,
        displayName: String,
        openedAtMs: Long
    )

    @Query(
        """
        UPDATE books
        SET lastPositionIndex = :positionIndex,
            lastScrollOffset = :scrollOffset,
            totalPagesOrChapters = :totalUnits,
            lastOpenedEpochMs = :openedAtMs
        WHERE fileHash = :fileHash
        """
    )
    suspend fun updateAutoBookmark(
        fileHash: String,
        positionIndex: Int,
        scrollOffset: Float,
        totalUnits: Int,
        openedAtMs: Long
    )

    @Query("UPDATE books SET isFavorite = :isFavorite WHERE fileHash = :fileHash")
    suspend fun setFavorite(fileHash: String, isFavorite: Boolean)

    @Query("DELETE FROM books WHERE fileHash = :fileHash")
    suspend fun deleteBookByHash(fileHash: String)
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks WHERE fileHash = :fileHash ORDER BY unitIndex ASC, createdAtEpochMs DESC")
    fun observeBookmarksForBook(fileHash: String): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Query("DELETE FROM bookmarks WHERE id = :bookmarkId")
    suspend fun deleteBookmarkById(bookmarkId: Long)
}

@Dao
interface HighlightDao {
    @Query("SELECT * FROM highlights WHERE fileHash = :fileHash ORDER BY sectionIndex ASC, startOffset ASC")
    fun observeHighlightsForBook(fileHash: String): Flow<List<HighlightEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHighlight(highlight: HighlightEntity): Long

    @Query("DELETE FROM highlights WHERE id = :highlightId")
    suspend fun deleteHighlightById(highlightId: Long)

    @Query("DELETE FROM highlights WHERE fileHash = :fileHash")
    suspend fun deleteAllHighlightsForBook(fileHash: String)
}

@Dao
interface AnnotationNoteDao {
    @Query("SELECT * FROM annotation_notes WHERE fileHash = :fileHash ORDER BY sectionIndex ASC, createdAtEpochMs DESC")
    fun observeAnnotationsForBook(fileHash: String): Flow<List<AnnotationNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnnotation(annotation: AnnotationNoteEntity): Long

    @Query("DELETE FROM annotation_notes WHERE id = :annotationId")
    suspend fun deleteAnnotationById(annotationId: Long)

    @Query("DELETE FROM annotation_notes WHERE fileHash = :fileHash")
    suspend fun deleteAllAnnotationsForBook(fileHash: String)
}
