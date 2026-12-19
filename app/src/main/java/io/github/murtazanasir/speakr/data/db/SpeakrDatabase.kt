package io.github.murtazanasir.speakr.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        RecordingEntity::class,
        RecordingDetailEntity::class,
        FolderEntity::class,
        TagEntity::class,
        SpeakerEntity::class,
        PendingOpEntity::class,
        LocalUploadEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
abstract class SpeakrDatabase : RoomDatabase() {
    abstract fun recordingDao(): RecordingDao
    abstract fun recordingDetailDao(): RecordingDetailDao
    abstract fun folderDao(): FolderDao
    abstract fun tagDao(): TagDao
    abstract fun speakerDao(): SpeakerDao
    abstract fun pendingOpDao(): PendingOpDao
    abstract fun localUploadDao(): LocalUploadDao

    companion object {
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_uploads ADD COLUMN language TEXT")
                db.execSQL("ALTER TABLE local_uploads ADD COLUMN transcriptionModel TEXT")
                db.execSQL("ALTER TABLE local_uploads ADD COLUMN minSpeakers INTEGER")
                db.execSQL("ALTER TABLE local_uploads ADD COLUMN maxSpeakers INTEGER")
                db.execSQL("ALTER TABLE local_uploads ADD COLUMN hotwords TEXT")
                db.execSQL("ALTER TABLE local_uploads ADD COLUMN initialPrompt TEXT")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recordings_createdAt ON recordings(createdAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recordings_folderId ON recordings(folderId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recordings_status ON recordings(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recordings_isArchived ON recordings(isArchived)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_uploads_status_createdAtMs ON local_uploads(status, createdAtMs)")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recordings ADD COLUMN mimeType TEXT")
                db.execSQL("ALTER TABLE recordings ADD COLUMN originalFilename TEXT")
            }
        }

        fun build(context: Context): SpeakrDatabase =
            Room.databaseBuilder(context, SpeakrDatabase::class.java, "speakr.db")
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
