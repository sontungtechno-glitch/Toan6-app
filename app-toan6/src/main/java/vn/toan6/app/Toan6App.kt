package vn.toan6.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import vn.toan6.app.data.AppDatabase
import vn.toan6.app.data.ContentRepository

/** Khởi tạo đơn giản các thành phần dùng chung (bản xem thử chưa dùng Hilt). */
class Toan6App : Application() {
    val content by lazy { ContentRepository(this) }
    val db by lazy { AppDatabase.create(this) }

    /** Góc phụ huynh mở khoá đến thời điểm này (nhập đúng PIN thì mở 10 phút). */
    var parentUnlockedUntil = 0L
    fun parentUnlocked() = System.currentTimeMillis() < parentUnlockedUntil
    fun unlockParent() { parentUnlockedUntil = System.currentTimeMillis() + 10 * 60_000 }
    fun lockParent() { parentUnlockedUntil = 0L }

    private val prefs by lazy { getSharedPreferences("toan6", MODE_PRIVATE) }
    /** Hệ số cỡ chữ người dùng chọn ở Cài đặt (nhân thêm với cỡ chữ của máy). */
    var fontScale by mutableFloatStateOf(1f); private set
    fun updateFontScale(k: Float) { fontScale = k; prefs.edit().putFloat("fontScale", k).apply() }
    val versionName: String by lazy { runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "" }

    override fun onCreate() {
        super.onCreate()
        fontScale = prefs.getFloat("fontScale", 1f)
    }

    companion object {
        val FONT_SCALES = listOf("Vừa" to 1f, "Lớn" to 1.15f, "Rất lớn" to 1.3f)
    }
}
