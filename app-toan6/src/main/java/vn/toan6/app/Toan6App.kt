package vn.toan6.app

import android.app.Application
import vn.toan6.app.data.AppDatabase
import vn.toan6.app.data.ContentRepository

/** Khởi tạo đơn giản các thành phần dùng chung (bản xem thử chưa dùng Hilt). */
class Toan6App : Application() {
    val content by lazy { ContentRepository(this) }
    val db by lazy { AppDatabase.create(this) }
}
