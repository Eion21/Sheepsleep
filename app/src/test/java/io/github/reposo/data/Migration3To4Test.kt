package io.github.reposo.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class Migration3To4Test {

    @Test
    fun `migra base de datos v3 a v4 conservando datos previos y habilitando nuevas tablas`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "migration_3_4_test.db")
        if (dbFile.exists()) dbFile.delete()

        // Crea una BD SQLite v3 idéntica al esquema anterior.
        val raw = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        raw.execSQL(
            "CREATE TABLE IF NOT EXISTS `sleep_sessions` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`startMs` INTEGER NOT NULL, " +
                "`endMs` INTEGER, " +
                "`mixTitle` TEXT)",
        )
        raw.execSQL(
            "CREATE TABLE IF NOT EXISTS `snore_clips` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`startMs` INTEGER NOT NULL, " +
                "`durationMs` INTEGER NOT NULL, " +
                "`file` TEXT NOT NULL, " +
                "`peakDb` INTEGER NOT NULL)",
        )
        raw.execSQL(
            "CREATE TABLE IF NOT EXISTS `movement_buckets` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`startMs` INTEGER NOT NULL, " +
                "`score` INTEGER NOT NULL)",
        )
        raw.execSQL("INSERT INTO `sleep_sessions` (`id`, `startMs`, `endMs`, `mixTitle`) VALUES (1, 1000, 29000000, 'Lluvia')")
        raw.execSQL("INSERT INTO `snore_clips` (`startMs`, `durationMs`, `file`, `peakDb`) VALUES (5000, 3000, 'clip.wav', -12)")
        raw.execSQL("INSERT INTO `movement_buckets` (`startMs`, `score`) VALUES (1000, 0)")
        raw.version = 3
        raw.close()

        val db = Room.databaseBuilder(context, ReposoDatabase::class.java, dbFile.absolutePath)
            .addMigrations(ReposoDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()

        try {
            val sessions = db.sleepSessions().observeAll().first()
            assertEquals(1, sessions.size)
            assertEquals("Lluvia", sessions.first().mixTitle)
            assertEquals(1, db.snoreClips().observeAll().first().size)
            assertEquals(1, db.movementBuckets().observeRecent(0L).first().size)

            db.sleepSessions().updateNotes(1L, "Dormí muy bien", "Descansado,Lectura")
            val updated = db.sleepSessions().byId(1L)
            assertEquals("Dormí muy bien", updated?.note)
            assertEquals("Descansado,Lectura", updated?.tags)

            val insertedStamp = db.bedtimeStamps().insertIgnore(
                BedtimeStamp(
                    dateIso = "2026-12-30",
                    targetMinuteOfDay = 22 * 60 + 30,
                    actualMinuteOfDay = 22 * 60 + 40,
                    offsetMinutes = 10,
                    onTime = true,
                    earnedAtMs = 1_000L,
                ),
            )
            assertTrue(insertedStamp != -1L)
            assertEquals(1, db.bedtimeStamps().observeAll().first().size)

            db.borregaDiscoveries().insertAll(
                listOf(
                    BorregaDiscovery(
                        sessionId = 1L,
                        poseId = "sos_01",
                        discoveredAtMs = 2_000L,
                        drowsyPower = 50_000L,
                    ),
                ),
            )
            assertEquals(1, db.borregaDiscoveries().forSession(1L).size)
        } finally {
            db.close()
            dbFile.delete()
        }
    }
}
