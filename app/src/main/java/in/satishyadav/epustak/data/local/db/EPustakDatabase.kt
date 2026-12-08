package `in`.satishyadav.epustak.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        BookEntity::class,
        HighlightEntity::class,
        AnnotationNoteEntity::class,
        BookmarkEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class EPustakDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun highlightDao(): HighlightDao
    abstract fun annotationNoteDao(): AnnotationNoteDao

    companion object {
        @Volatile
        private var INSTANCE: EPustakDatabase? = null

        private val walCallback = object : Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                super.onOpen(db)
                if (!db.inTransaction()) {
                    runCatching { db.query("PRAGMA journal_mode=WAL;").use { it.moveToFirst() } }
                    runCatching { db.execSQL("PRAGMA synchronous=NORMAL;") }
                }
                db.execSQL("PRAGMA foreign_keys=ON;")
            }
        }

        fun getInstance(context: Context): EPustakDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EPustakDatabase::class.java,
                    "epustak.db"
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .addCallback(walCallback)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
