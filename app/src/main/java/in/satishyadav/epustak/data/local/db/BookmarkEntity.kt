package `in`.satishyadav.epustak.data.local.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import `in`.satishyadav.epustak.domain.model.Bookmark

@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["bookId"])]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val bookId: Long,
    val unitIndex: Int,
    val label: String,
    val excerpt: String,
    val createdAtEpochMs: Long
) {
    fun toDomain(): Bookmark = Bookmark(
        id = id,
        bookId = bookId,
        unitIndex = unitIndex,
        label = label,
        excerpt = excerpt,
        createdAtEpochMs = createdAtEpochMs
    )
}
