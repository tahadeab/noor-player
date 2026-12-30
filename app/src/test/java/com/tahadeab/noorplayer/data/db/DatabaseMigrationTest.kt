package com.tahadeab.noorplayer.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DatabaseMigrationTest {

    @Test
    fun migration1To2PreservesDataAndAddsVaultSchema() {
        val context: Context = RuntimeEnvironment.getApplication()
        val dbName = "migration-test.db"
        context.deleteDatabase(dbName)

        // Create a version 1 database with the exact schema shipped in v1.4.0.
        val v1Config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `media_items` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, " +
                            "`uri` TEXT NOT NULL, `folderName` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, " +
                            "`fileSize` INTEGER NOT NULL, `resolution` TEXT NOT NULL, `isVideo` INTEGER NOT NULL, " +
                            "`lastPositionMs` INTEGER NOT NULL, `isFavorite` INTEGER NOT NULL, " +
                            "`isHiddenInVault` INTEGER NOT NULL, `dateAdded` INTEGER NOT NULL, `mimeType` TEXT NOT NULL, " +
                            "`thumbnailUri` TEXT, `defaultDecoder` TEXT NOT NULL, PRIMARY KEY(`id`))"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `playlists` (`playlistId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`name` TEXT NOT NULL, `createdDate` INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `playlist_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`playlistId` INTEGER NOT NULL, `mediaId` TEXT NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `app_settings` (`id` INTEGER NOT NULL, `vaultPin` TEXT NOT NULL, " +
                            "`defaultDecoder` TEXT NOT NULL, `themeMode` TEXT NOT NULL, `volumeBoostEnabled` INTEGER NOT NULL, " +
                            "`maxAudioVolumePercent` INTEGER NOT NULL, `backgroundPlayMode` INTEGER NOT NULL, " +
                            "`autoResumePlayback` INTEGER NOT NULL, `equalizerPreset` TEXT NOT NULL, " +
                            "`subtitleFontSizeSp` INTEGER NOT NULL, `subtitleTextColorHex` TEXT NOT NULL, " +
                            "`subtitleBgColorHex` TEXT NOT NULL, PRIMARY KEY(`id`))"
                    )
                    db.execSQL(
                        "INSERT INTO media_items VALUES ('video_1','My Video','content://media/1','Movies',60000,1000,'1920x1080',1,12000,1,0,123456,'video/mp4',NULL,'HW_PLUS')"
                    )
                    db.execSQL(
                        "INSERT INTO app_settings VALUES (1,'1234','HW','DARK',1,200,0,1,'Flat',18,'#FFFFFF','#80000000')"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        FrameworkSQLiteOpenHelperFactory().create(v1Config).use { helper ->
            helper.writableDatabase
        }

        // Open the same database file at version 2 with the real production migration.
        val v2Config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                override fun onCreate(db: SupportSQLiteDatabase) = error("must migrate, not recreate")
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    assertEquals(1, oldVersion)
                    assertEquals(2, newVersion)
                    AppDatabase.MIGRATION_1_2.migrate(db)
                }
            })
            .build()
        FrameworkSQLiteOpenHelperFactory().create(v2Config).use { helper ->
            val db = helper.writableDatabase
            db.query("SELECT title, lastPositionMs, isFavorite FROM media_items").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("My Video", cursor.getString(0))
                assertEquals(12000L, cursor.getLong(1))
                assertEquals(1, cursor.getInt(2))
            }
            db.query("SELECT vaultPin, vaultPinSalt, vaultPinHash, vaultAutoLockMinutes, vaultBiometricEnabled, homeSections FROM app_settings").use { cursor ->
                assertTrue(cursor.moveToFirst())
                // Legacy PIN value is preserved for VaultRepository to hash then clear. No new default PIN is added.
                assertEquals("1234", cursor.getString(0))
                assertEquals("", cursor.getString(1))
                assertEquals("", cursor.getString(2))
                assertEquals(5, cursor.getInt(3))
                assertEquals(0, cursor.getInt(4))
                assertTrue(cursor.getString(5).contains("continue_watching"))
            }
            db.query("PRAGMA table_info(vault_entries)").use { cursor ->
                val columns = mutableSetOf<String>()
                while (cursor.moveToNext()) columns += cursor.getString(1)
                assertTrue(columns.containsAll(listOf("id", "title", "mimeType", "fileName", "sizeBytes", "sha256", "originalDeleted")))
            }
            db.query("SELECT count(*) FROM vault_entries").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
        }
        context.deleteDatabase(dbName)
    }
}
