package vn.toan6.app

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import vn.toan6.app.report.ReportPdf
import vn.toan6.app.ui.ExerciseViewModel
import vn.toan6.app.ui.screens.latestPerExercise
import java.io.File

/**
 * Kiểm tra bố cục báo cáo PDF cho phụ huynh.
 * 1) Báo cáo tổng hợp từ các bài đã nộp trong các kiểm thử trước (có biểu đồ, hình vẽ, viết tay): ảnh từng trang ở screens/.
 * 2) Báo cáo có đủ mọi bài của cả 4 chương (nộp bài trống): ảnh thu nhỏ từng trang ở screens/all/pdf/.
 * Đồng thời kiểm tra bằng máy: không khối chữ nào tràn ra lề, đè chân trang hay đè lên khối khác (ReportPdf.layoutProblems).
 */
@RunWith(AndroidJUnit4::class)
class PdfTour {
    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val app get() = ctx.applicationContext as Toan6App

    private fun render(f: File, dir: File, prefix: String, scale: Int, jpg: Boolean, maxPages: Int = 1000) {
        dir.mkdirs()
        PdfRenderer(ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)).use { r ->
            for (i in 0 until minOf(maxPages, r.pageCount)) r.openPage(i).use { pg ->
                val bmp = Bitmap.createBitmap(pg.width * scale, pg.height * scale, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                pg.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                File(dir, "%s_trang_%03d.%s".format(prefix, i + 1, if (jpg) "jpg" else "png")).outputStream().use {
                    bmp.compress(if (jpg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG, if (jpg) 80 else 100, it)
                }
            }
        }
    }

    @Test fun reportLayout() {
        val screens = File(ctx.filesDir, "screens").apply { mkdirs() }
        val log = File(screens, "pdf_kiem_tra.txt")
        val problems = mutableListOf<String>()

        // 1) Bài đã nộp thật trong các kiểm thử trước
        val real = runBlocking { app.db.dao().submissionsNow() }
        if (real.isNotEmpty()) {
            val f = ReportPdf.build(app, latestPerExercise(real))
            problems += ReportPdf.layoutProblems.map { "Báo cáo bài đã nộp: $it" }
            render(f, screens, "60_pdf_bai_da_nop", 2, jpg = false, maxPages = 12)
        }

        // 2) Đủ mọi bài (bài trống) để soát bố cục đề, hình, lời giải của cả sách
        val all = app.content.chapters.flatMap { it.lessons }.flatMap { it.exercises }
        val ids = all.map { ex -> runBlocking { ExerciseViewModel(app, ex.id).submit() } }
        val subs = runBlocking { app.db.dao().submissionsNow() }.filter { it.id in ids.toSet() }
        val f = ReportPdf.build(app, subs)
        problems += ReportPdf.layoutProblems.map { "Báo cáo đủ bài: $it" }
        render(f, File(ctx.filesDir, "screens/all/pdf"), "du_bai", 1, jpg = true)
        log.writeText("Số trang báo cáo đủ bài: ${ReportPdf.pageCount(f)}\nLỗi bố cục: ${problems.size}\n" + problems.joinToString("\n"))
        // xoá các bài nộp trống vừa tạo để không ảnh hưởng kiểm thử khác
        runBlocking { ids.forEach { app.db.dao().deleteSubmission(it) } }
        assert(problems.isEmpty()) { problems.take(30).joinToString("\n") }
    }
}
