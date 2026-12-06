package com.cutedit.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProjectEntity::class,
        AssetEntity::class,
        ClipEntity::class,
        AudioClipEntity::class,
        TextOverlayEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class CutEditDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao

    companion object {
        fun build(context: Context): CutEditDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                CutEditDatabase::class.java,
                "cutedit.db",
            )
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
    }
}
