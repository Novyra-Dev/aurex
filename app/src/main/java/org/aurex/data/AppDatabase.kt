package org.aurex.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Item::class, Entry::class, ItemType::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AurexDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        // 0.1.0 -> 0.2.0: adds pinned cards. Keeps everything you already saved.
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE items ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0")
            }
        }

        // 0.5.0 -> 0.6.0: adds the due date of a task. Keeps everything you already saved.
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE entries ADD COLUMN dueDay INTEGER NOT NULL DEFAULT 0")
            }
        }

        // First launch only: a few starter types. You can delete or add your own in Settings.
        private val starterTypes = listOf("Project", "Game", "Book", "Course", "Idea")

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "aurex.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        starterTypes.forEachIndexed { index, name ->
                            db.execSQL("INSERT INTO types (name, sortOrder) VALUES ('$name', $index)")
                        }
                    }
                }).build().also { instance = it }
            }
    }
}
