package vn.toan6.app

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import vn.toan6.app.data.AppDatabase
import vn.toan6.app.data.Pin
import vn.toan6.app.data.ProfileEntity

/** Nâng cấp từ bản 0.1 (CSDL phiên bản 1) lên 0.2 không được làm mất bài đã nộp. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @Test fun v1ToV2KeepsSubmissions() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-test.db"
        ctx.deleteDatabase(name)
        SQLiteDatabase.openOrCreateDatabase(ctx.getDatabasePath(name).apply { parentFile?.mkdirs() }, null).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `draft` (`itemId` TEXT NOT NULL, `exerciseId` TEXT NOT NULL, `stateJson` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`itemId`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `session` (`exerciseId` TEXT NOT NULL, `startedAt` INTEGER NOT NULL, `activeMillis` INTEGER NOT NULL, `editCount` INTEGER NOT NULL, PRIMARY KEY(`exerciseId`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `submission` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `exerciseId` TEXT NOT NULL, `submittedAt` INTEGER NOT NULL, `durationMillis` INTEGER NOT NULL, `score` REAL NOT NULL, `maxScore` REAL NOT NULL, `resultsJson` TEXT NOT NULL)")
            db.execSQL("INSERT INTO submission (exerciseId, submittedAt, durationMillis, score, maxScore, resultsJson) VALUES ('T6.V2.C06.L25.E22', 1000, 60000, 1.5, 2.0, '{\"exerciseId\":\"T6.V2.C06.L25.E22\",\"items\":[]}')")
            db.execSQL("INSERT INTO draft VALUES ('T6.V2.C06.L23.E01.a', 'T6.V2.C06.L23.E01', '{\"slots\":{\"v\":\"5/15\"}}', 2000)")
            db.version = 1
        }
        val room = AppDatabase.create(ctx, name)
        runBlocking {
            val dao = room.dao()
            val subs = dao.submissionsNow()
            assertEquals(1, subs.size)
            assertEquals(1.5, subs[0].score, 1e-9)
            assertNull(subs[0].reviewJson)
            assertEquals(1, dao.drafts("T6.V2.C06.L23.E01").size)
            assertNull(dao.profile())
            val salt = Pin.newSalt()
            dao.saveProfile(ProfileEntity(1, "Thử", "6A", Pin.hash("2468", salt), salt, 0))
            val p = dao.profile(); assertNotNull(p)
            assertEquals(true, Pin.check(p!!, "2468")); assertEquals(false, Pin.check(p, "1357"))
            dao.saveReview(subs[0].id, "{}", 5, 2.0)
            assertEquals(2.0, dao.submission(subs[0].id)!!.score, 1e-9)
        }
        room.close(); ctx.deleteDatabase(name)
    }
}
