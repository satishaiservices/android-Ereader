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
            parentColumns = ["fileHash"],
            childColumns = ["fileHash"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["fileHash"])]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val fileHash: String,
    val unitIndex: Int,
    val scrollOffset: Float,
    val label: String,
    val excerpt: String,
    val createdAtEpochMs: Long
) {
    fun toDomain(): Bookmark = Bookmark(
        id = id,
        fileHash = fileHash,
        unitIndex = unitIndex,
        scrollOffset = scrollOffset,
        label = label,
        excerpt = excerpt,
        createdAtEpochMs = createdAtEpochMs
    )
}
