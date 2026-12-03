package vn.toan6.app.data

import android.content.Context
import androidx.room.*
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

/** Một lần nộp bài. resultsJson lưu bài làm + kết quả chấm từng câu. */
@Entity(tableName = "submission")
data class SubmissionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseId: String,
    val submittedAt: Long,
    val durationMillis: Long,
    val score: Double,
    val maxScore: Double,
    val resultsJson: String,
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
    @Query("SELECT * FROM submission WHERE id = :id") suspend fun submission(id: Long): SubmissionEntity?
    @Query("SELECT * FROM submission ORDER BY submittedAt DESC") fun allSubmissions(): Flow<List<SubmissionEntity>>
    @Query("SELECT DISTINCT exerciseId FROM draft") fun inProgress(): Flow<List<String>>
}

@Database(entities = [DraftEntity::class, SessionEntity::class, SubmissionEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AttemptDao
    companion object {
        fun create(ctx: Context) = Room.databaseBuilder(ctx, AppDatabase::class.java, "toan6.db").build()
    }
}
