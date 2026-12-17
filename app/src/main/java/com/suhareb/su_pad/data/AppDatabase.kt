package com.suhareb.su_pad.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.suhareb.su_pad.data.dao.IdMappingDao
import com.suhareb.su_pad.data.dao.NoteDao
import com.suhareb.su_pad.data.dao.NoteTagDao
import com.suhareb.su_pad.data.dao.NotebookDao
import com.suhareb.su_pad.data.dao.ReminderDao
import com.suhareb.su_pad.data.dao.TagDao
import com.suhareb.su_pad.data.model.IdMapping
import com.suhareb.su_pad.data.model.NoteEntity
import com.suhareb.su_pad.data.model.NoteTagJoin
import com.suhareb.su_pad.data.model.Notebook
import com.suhareb.su_pad.data.model.Reminder
import com.suhareb.su_pad.data.model.Tag

@Database(
    entities = [
        NoteEntity::class,
        NoteTagJoin::class,
        Notebook::class,
        Tag::class,
        Reminder::class,
        IdMapping::class,
    ],
    version = 6,
    exportSchema = true
)
@TypeConverters(DatabaseConverters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract val noteDao: NoteDao
    abstract val notebookDao: NotebookDao
    abstract val noteTagDao: NoteTagDao
    abstract val tagDao: TagDao
    abstract val reminderDao: ReminderDao
    abstract val idMappingDao: IdMappingDao

    companion object {
        const val DB_NAME = "notes_database"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.apply {
                    execSQL("ALTER TABLE notes ADD COLUMN isCompactPreview INTEGER NOT NULL DEFAULT (0)")
                }
            }
        }
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.apply {
                    execSQL("ALTER TABLE notes ADD COLUMN screenAlwaysOn INTEGER NOT NULL DEFAULT (0)")
                }
            }
        }
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.apply {
                    execSQL("ALTER TABLE cloud_ids ADD COLUMN storageUri TEXT")
                }
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.apply {
                    execSQL("ALTER TABLE notes ADD COLUMN isLocked INTEGER NOT NULL DEFAULT (0)")
                    execSQL("ALTER TABLE notes ADD COLUMN coverImage TEXT")
                    execSQL("ALTER TABLE notes ADD COLUMN fontStyle INTEGER NOT NULL DEFAULT (0)")
                    execSQL("ALTER TABLE notes ADD COLUMN fontSize INTEGER NOT NULL DEFAULT (0)")
                    execSQL("ALTER TABLE reminders ADD COLUMN recurrence INTEGER NOT NULL DEFAULT (0)")
                }
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.apply {
                    execSQL("CREATE INDEX IF NOT EXISTS cloud_ids_id_index ON cloud_ids (localNoteId)")
                    execSQL("CREATE INDEX IF NOT EXISTS cloud_ids_id_provider_index ON cloud_ids (localNoteId, provider)")
                }
            }
        }
    }
}
