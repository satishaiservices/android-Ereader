package `in`.satishyadav.epustak.data.local.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import `in`.satishyadav.epustak.domain.model.Book

@Entity(
    tableName = "books",
    indices = [
        Index(value = ["uriString"]),
        Index(value = ["lastOpenedEpochMs"]),
        Index(value = ["isFavorite"])
    ]
)
data class BookEntity(
    @PrimaryKey
    val fileHash: String,
    val uriString: String,
    val displayName: String,
    val fileExtension: String,
    val fileSizeBytes: Long,
    val title: String,
    val author: String,
    val totalPagesOrChapters: Int,
    val lastPositionIndex: Int,
    val lastScrollOffset: Float,
    val isFavorite: Boolean,
    val lastOpenedEpochMs: Long,
    val dateAddedEpochMs: Long
) {
    fun toDomain(): Book = Book(
        fileHash = fileHash,
        uriString = uriString,
        displayName = displayName,
        fileExtension = fileExtension,
        fileSizeBytes = fileSizeBytes,
        title = title,
        author = author,
        totalPagesOrChapters = totalPagesOrChapters,
        lastPositionIndex = lastPositionIndex,
        lastScrollOffset = lastScrollOffset,
        isFavorite = isFavorite,
        lastOpenedEpochMs = lastOpenedEpochMs,
        dateAddedEpochMs = dateAddedEpochMs
    )

    companion object {
        fun fromDomain(book: Book): BookEntity = BookEntity(
            fileHash = book.fileHash,
            uriString = book.uriString,
            displayName = book.displayName,
            fileExtension = book.fileExtension,
            fileSizeBytes = book.fileSizeBytes,
            title = book.title,
            author = book.author,
            totalPagesOrChapters = book.totalPagesOrChapters,
            lastPositionIndex = book.lastPositionIndex,
            lastScrollOffset = book.lastScrollOffset.coerceIn(0f, 1f),
            isFavorite = book.isFavorite,
            lastOpenedEpochMs = book.lastOpenedEpochMs,
            dateAddedEpochMs = book.dateAddedEpochMs
        )
    }
}
