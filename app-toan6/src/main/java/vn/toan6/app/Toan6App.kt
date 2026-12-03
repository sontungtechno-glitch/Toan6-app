package vn.toan6.app

import android.app.Application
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
}
