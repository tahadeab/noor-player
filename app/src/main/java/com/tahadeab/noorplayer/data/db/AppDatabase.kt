package com.tahadeab.noorplayer.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MediaItemEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        AppSettingsEntity::class,
        VaultEntryEntity::class,
        StudyNoteEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        const val DATABASE_NAME = "mx_player_db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN vaultPinSalt TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN vaultPinHash TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN vaultAutoLockMinutes INTEGER NOT NULL DEFAULT 5")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN vaultBiometricEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN homeSections TEXT NOT NULL DEFAULT 'continue_watching,recently_added,continue_listening,quick_actions'")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS vault_entries (" +
                        "id TEXT NOT NULL, title TEXT NOT NULL, mimeType TEXT NOT NULL, " +
                        "fileName TEXT NOT NULL, sizeBytes INTEGER NOT NULL, durationMs INTEGER NOT NULL, " +
                        "isVideo INTEGER NOT NULL, originalUri TEXT, sha256 TEXT NOT NULL, " +
                        "createdAt INTEGER NOT NULL, originalDeleted INTEGER NOT NULL, PRIMARY KEY(id))"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS study_notes (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, mediaId TEXT NOT NULL, " +
                        "mediaTitle TEXT NOT NULL, positionMs INTEGER NOT NULL, note TEXT NOT NULL, " +
                        "createdAt INTEGER NOT NULL)"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE media_items ADD COLUMN artist TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE media_items ADD COLUMN album TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
