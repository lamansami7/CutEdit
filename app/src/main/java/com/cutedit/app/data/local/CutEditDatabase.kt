package com.cutedit.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ProjectEntity::class,
        AssetEntity::class,
        ClipEntity::class,
        AudioClipEntity::class,
        TextOverlayEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class CutEditDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao

    companion object {
        /**
         * Adds the canvas, filter-strength, clip-fade and text-outline fields. Every new column has
         * a default that reproduces the v1 look, so saved projects keep their exact appearance.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE clips ADD COLUMN filterIntensity REAL NOT NULL DEFAULT 1.0",
                )
                db.execSQL("ALTER TABLE clips ADD COLUMN fillFrame INTEGER")
                db.execSQL(
                    "ALTER TABLE clips ADD COLUMN audioFadeInMs INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE clips ADD COLUMN audioFadeOutMs INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE text_overlays ADD COLUMN outlineEnabled INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE text_overlays ADD COLUMN outlineColorArgb INTEGER NOT NULL " +
                        "DEFAULT -15724524",
                )
            }
        }

        fun build(context: Context): CutEditDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                CutEditDatabase::class.java,
                "cutedit.db",
            )
                .addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
    }
}
