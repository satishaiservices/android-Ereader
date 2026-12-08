package `in`.satishyadav.epustak.data.local.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import `in`.satishyadav.epustak.domain.model.AnnotationMode
import `in`.satishyadav.epustak.domain.model.AnnotationNote

@Entity(
    tableName = "annotation_notes",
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
data class AnnotationNoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val fileHash: String,
    val sectionIndex: Int,
    val mode: String,
    val colorId: Int,
    val strokePathJson: String,
    val anchorRectJson: String,
    val noteText: String,
    val createdAtEpochMs: Long
) {
    fun toDomain(): AnnotationNote = AnnotationNote(
        id = id,
        fileHash = fileHash,
        sectionIndex = sectionIndex,
        mode = AnnotationMode.fromRaw(mode),
        colorId = colorId.coerceIn(1, 5),
        strokePathJson = strokePathJson,
        anchorRectJson = anchorRectJson,
        noteText = noteText,
        createdAtEpochMs = createdAtEpochMs
    )
}
