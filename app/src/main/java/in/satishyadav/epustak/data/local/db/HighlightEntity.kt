package `in`.satishyadav.epustak.data.local.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import `in`.satishyadav.epustak.domain.model.Highlight

@Entity(
    tableName = "highlights",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["fileHash"],
            childColumns = ["fileHash"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["fileHash"]), Index(value = ["fileHash", "sectionIndex"])]
)
data class HighlightEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val fileHash: String,
    val sectionIndex: Int,
    val startOffset: Int,
    val endOffset: Int,
    val selectedText: String,
    val colorId: Int,
    val createdAtEpochMs: Long
) {
    fun toDomain(): Highlight = Highlight(
        id = id,
        fileHash = fileHash,
        sectionIndex = sectionIndex,
        startOffset = startOffset,
        endOffset = endOffset,
        selectedText = selectedText,
        colorId = colorId.coerceIn(1, 5),
        createdAtEpochMs = createdAtEpochMs
    )
}
