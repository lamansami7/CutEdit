package com.cutedit.app.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Proves that opening a version 1 database after this update keeps every project, clip and text
 * layer, and that the new columns default to the look those rows were saved with.
 */
@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        CutEditDatabase::class.java,
    )

    @Test
    fun migrationFrom1To2KeepsRowsAndOldLookDefaults() {
        helper.createDatabase(DB, 1).apply {
            execSQL(
                "INSERT INTO projects (id, name, createdAt, updatedAt, aspect, thumbnailPath, " +
                    "exportResolution, exportFps, exportQuality, durationMs, clipCount) VALUES " +
                    "('p1', 'Old project', 1, 2, 'PORTRAIT_9_16', NULL, 'FULL_HD_1080', 30, " +
                    "'HIGH', 7000, 2)",
            )
            execSQL(
                "INSERT INTO assets (id, projectId, uri, displayName, mimeType, durationMs, width, " +
                    "height, kind, localPath, sizeBytes, originUri) VALUES ('a1', 'p1', " +
                    "'content://a1', 'a1.mp4', 'video/mp4', 10000, 1920, 1080, 'VIDEO', NULL, 0, NULL)",
            )
            execSQL(
                "INSERT INTO clips (id, projectId, assetId, kind, orderIndex, trimStartMs, " +
                    "trimEndMs, speed, volume, isMuted, filter, brightness, contrast, saturation, " +
                    "rotationDegrees, cropLeft, cropTop, cropRight, cropBottom, transitionType, " +
                    "transitionDurationMs) VALUES ('c1', 'p1', 'a1', 'VIDEO', 0, 0, 4000, 1, 1, 0, " +
                    "'WARM', 0, 0, 0, 0, 0, 0, 0, 0, 'NONE', 400)",
            )
            execSQL(
                "INSERT INTO clips (id, projectId, assetId, kind, orderIndex, trimStartMs, " +
                    "trimEndMs, speed, volume, isMuted, filter, brightness, contrast, saturation, " +
                    "rotationDegrees, cropLeft, cropTop, cropRight, cropBottom, transitionType, " +
                    "transitionDurationMs) VALUES ('c2', 'p1', 'a1', 'IMAGE', 1, 0, 3000, 1, 1, 0, " +
                    "'ORIGINAL', 0, 0, 0, 0, 0, 0, 0, 0, 'NONE', 400)",
            )
            execSQL(
                "INSERT INTO text_overlays (id, projectId, text, startMs, endMs, font, " +
                    "fontSizeFraction, colorArgb, backgroundColorArgb, backgroundEnabled, align, " +
                    "xFraction, yFraction) VALUES ('t1', 'p1', 'Hello', 0, 1000, 'SANS', 0.07, " +
                    "-1, 0, 0, 'CENTER', 0.5, 0.78)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(DB, 2, true, CutEditDatabase.MIGRATION_1_2)

        db.query(
            "SELECT filterIntensity, fillFrame, audioFadeInMs, audioFadeOutMs FROM clips " +
                "ORDER BY orderIndex",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1.0f, cursor.getFloat(0), 0.0001f)
            // Null means "keep the version 1 framing": photos cropped, video fitted.
            assertTrue(cursor.isNull(1))
            assertEquals(0L, cursor.getLong(2))
            assertEquals(0L, cursor.getLong(3))
        }
        db.query("SELECT outlineEnabled, outlineColorArgb FROM text_overlays").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
            assertEquals(0xFF101014.toInt(), cursor.getInt(1))
        }
        db.query("SELECT COUNT(*) FROM clips").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(2, cursor.getInt(0))
        }
        db.close()
    }

    private companion object {
        const val DB = "cutedit-migration-test.db"
    }
}
