package `in`.satishyadav.epustak.data.local.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import `in`.satishyadav.epustak.domain.model.Book
import `in`.satishyadav.epustak.domain.model.BookFormat

@Entity(
    tableName = "books",
    indices = [Index(value = ["uriString"], unique = true)]
)
data class BookEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val author: String,
    val uriString: String,
    val formatName: String,
    val fileSizeBytes: Long,
    val totalUnits: Int,
    val currentUnitIndex: Int,
    val scrollOffset: Int,
    val progressPercent: Float,
    val addedAtEpochMs: Long,
    val lastOpenedAtEpochMs: Long
) {
    fun toDomain(): Book = Book(
        id = id,
        title = title,
        author = author,
        uriString = uriString,
        format = runCatching { BookFormat.valueOf(formatName) }.getOrDefault(BookFormat.UNKNOWN),
        fileSizeBytes = fileSizeBytes,
        totalUnits = totalUnits,
        currentUnitIndex = currentUnitIndex,
        scrollOffset = scrollOffset,
        progressPercent = progressPercent,
        addedAtEpochMs = addedAtEpochMs,
        lastOpenedAtEpochMs = lastOpenedAtEpochMs
    )

    companion object {
        fun fromDomain(book: Book): BookEntity = BookEntity(
            id = book.id,
            title = book.title,
            author = book.author,
            uriString = book.uriString,
            formatName = book.format.name,
            fileSizeBytes = book.fileSizeBytes,
            totalUnits = book.totalUnits,
            currentUnitIndex = book.currentUnitIndex,
            scrollOffset = book.scrollOffset,
            progressPercent = book.progressPercent,
            addedAtEpochMs = book.addedAtEpochMs,
            lastOpenedAtEpochMs = book.lastOpenedAtEpochMs
        )
    }
}
