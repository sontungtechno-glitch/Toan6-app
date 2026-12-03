package vn.toan6.app.data

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/** Bài làm đang dở của một câu (tự lưu sau mỗi lần sửa). */
@Entity(tableName = "draft")
data class DraftEntity(
    @PrimaryKey val itemId: String,
    val exerciseId: String,
    val stateJson: String,
    val updatedAt: Long,
)

/** Thông tin phiên làm một bài tập: thời điểm bắt đầu, đã nộp chưa. */
@Entity(tableName = "session")
data class SessionEntity(
    @PrimaryKey val exerciseId: String,
    val startedAt: Long,
    val activeMillis: Long = 0,
    val editCount: Int = 0,
)

/**
 * Một lần nộp bài. resultsJson lưu bài làm + kết quả chấm tự động từng câu.
 * score là tổng điểm cuối cùng (đã tính điểm phụ huynh chấm lại, nếu có).
 * reviewJson là phần phụ huynh chấm (ParentReview), null khi phụ huynh chưa chấm.
 */
@Entity(tableName = "submission")
data class SubmissionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseId: String,
    val submittedAt: Long,
    val durationMillis: Long,
    val score: Double,
    val maxScore: Double,
    val resultsJson: String,
    val reviewJson: String? = null,
    val reviewedAt: Long? = null,
)

/** Hồ sơ học sinh (một máy một học sinh). Mã PIN phụ huynh chỉ lưu dạng băm có muối. */
@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 1,
    val name: String,
    val className: String,
    val pinHash: String,
    val pinSalt: String,
    val createdAt: Long,
)

@Dao
interface AttemptDao {
    @Query("SELECT * FROM draft WHERE exerciseId = :exerciseId") suspend fun drafts(exerciseId: String): List<DraftEntity>
    @Upsert suspend fun saveDraft(d: DraftEntity)
    @Query("DELETE FROM draft WHERE exerciseId = :exerciseId") suspend fun clearDrafts(exerciseId: String)
    @Query("SELECT * FROM session WHERE exerciseId = :exerciseId") suspend fun session(exerciseId: String): SessionEntity?
    @Upsert suspend fun saveSession(s: SessionEntity)
    @Query("DELETE FROM session WHERE exerciseId = :exerciseId") suspend fun clearSession(exerciseId: String)
    @Insert suspend fun insertSubmission(s: SubmissionEntity): Long
    @Query("DELETE FROM submission WHERE id = :id") suspend fun deleteSubmission(id: Long)
    @Query("SELECT * FROM submission WHERE id = :id") suspend fun submission(id: Long): SubmissionEntity?
    @Query("SELECT * FROM submission WHERE id = :id") fun submissionFlow(id: Long): Flow<SubmissionEntity?>
    @Query("SELECT * FROM submission ORDER BY submittedAt DESC") fun allSubmissions(): Flow<List<SubmissionEntity>>
    @Query("SELECT * FROM submission ORDER BY submittedAt DESC") suspend fun submissionsNow(): List<SubmissionEntity>
    @Query("UPDATE submission SET reviewJson = :reviewJson, reviewedAt = :at, score = :score WHERE id = :id")
    suspend fun saveReview(id: Long, reviewJson: String, at: Long, score: Double)
    @Query("SELECT DISTINCT exerciseId FROM draft") fun inProgress(): Flow<List<String>>
    @Query("SELECT exerciseId FROM draft ORDER BY updatedAt DESC LIMIT 1") fun lastDraftExercise(): Flow<String?>

    @Query("SELECT * FROM profile WHERE id = 1") suspend fun profile(): ProfileEntity?
    @Query("SELECT * FROM profile WHERE id = 1") fun profileFlow(): Flow<ProfileEntity?>
    @Upsert suspend fun saveProfile(p: ProfileEntity)
}

@Database(entities = [DraftEntity::class, SessionEntity::class, SubmissionEntity::class, ProfileEntity::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AttemptDao
    companion object {
        /** Bản 0.1 -> 0.2: thêm hồ sơ học sinh và phần phụ huynh chấm. Giữ nguyên toàn bộ bài đã nộp. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `profile` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, `className` TEXT NOT NULL, " +
                    "`pinHash` TEXT NOT NULL, `pinSalt` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("ALTER TABLE `submission` ADD COLUMN `reviewJson` TEXT")
                db.execSQL("ALTER TABLE `submission` ADD COLUMN `reviewedAt` INTEGER")
            }
        }
        fun create(ctx: Context, name: String = "toan6.db") =
            Room.databaseBuilder(ctx, AppDatabase::class.java, name).addMigrations(MIGRATION_1_2).build()
    }
}
