package vn.toan6.app

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Đi qua các màn hình chính, nhập đáp án bằng bàn phím toán, nộp bài, và chụp màn hình để duyệt. */
@RunWith(AndroidJUnit4::class)
class ScreenshotTour {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val dir by lazy {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        File(ctx.filesDir, "screens").apply { mkdirs() }
    }
    private fun shot(name: String, dialog: Boolean = false) {
        rule.waitForIdle(); Thread.sleep(800); rule.waitForIdle()
        val roots = rule.onAllNodes(isRoot())
        val bmp = (if (dialog) roots.onLast() else roots.onFirst()).captureToImage().asAndroidBitmap()
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun type(slotTag: String, keys: List<String>) {
        rule.onNodeWithTag(slotTag).performScrollTo().performClick()
        keys.forEach { rule.onNodeWithTag("key:$it").performClick() }
    }

    private fun back() { rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; rule.waitForIdle() }
    private fun waitTag(tag: String, ms: Long = 15_000) = rule.waitUntil(ms) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private val tagPrefix = { p: String -> SemanticsMatcher("tag $p*") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(p) == true } }

    /** Vẽ PDF ra ảnh PNG để duyệt bố cục (tối đa n trang). */
    private fun renderPdf(prefix: String, maxPages: Int = 4) {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val f = File(ctx.cacheDir, "reports").listFiles()!!.maxBy { it.lastModified() }
        PdfRenderer(ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)).use { r ->
            for (i in 0 until minOf(maxPages, r.pageCount)) r.openPage(i).use { pg ->
                val bmp = Bitmap.createBitmap(pg.width * 2, pg.height * 2, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                pg.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                File(dir, "${prefix}_trang_${i + 1}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            File(dir, "${prefix}_so_trang.txt").writeText("${f.name}: ${r.pageCount} trang\n")
        }
        f.copyTo(File(dir, "$prefix.pdf"), overwrite = true)
    }

    @Test fun tour() {
        // Lần đầu mở app: màn hình Chào mừng
        waitTag("start")
        shot("00_chao_mung")
        rule.onNodeWithTag("start").performClick()
        // Lần đầu mở app: tạo hồ sơ học sinh và mã PIN phụ huynh
        waitTag("profile")
        shot("00_tao_ho_so")
        rule.onNodeWithTag("f:name").performScrollTo().performTextInput("Nguyễn Minh An")
        rule.onNodeWithTag("f:class").performScrollTo().performTextClearance()
        rule.onNodeWithTag("f:class").performTextInput("6A")
        rule.onNodeWithTag("f:pin").performScrollTo().performTextInput("1234")
        rule.onNodeWithTag("f:pin2").performScrollTo().performTextInput("1234")
        shot("00b_ho_so_da_nhap")
        rule.onNodeWithTag("saveProfile").performScrollTo().performClick()
        waitTag("home")
        shot("01_trang_chu")
        // Chương VII
        rule.onNodeWithTag("home").performScrollToNode(hasTestTag("lesson:T6.V2.C07.L29"))
        shot("01b_trang_chu_chuong_7")
        rule.onNodeWithTag("lesson:T6.V2.C07.L29").performClick()
        shot("01c_bai_hoc_29")
        rule.onAllNodes(tagPrefix("ex:")).onFirst().performClick()
        waitTag("exercise"); Thread.sleep(1200)
        shot("01d_lam_bai_chuong_7")
        back(); back()
        rule.onNodeWithTag("home").performScrollToIndex(0)
        rule.onNodeWithTag("home").performScrollToNode(hasTestTag("lesson:T6.V2.C06.L23")); rule.onNodeWithTag("lesson:T6.V2.C06.L23").performClick()
        shot("02_bai_hoc_23")
        rule.onNodeWithTag("lesson").performScrollToNode(hasTestTag("ex:6.1")); rule.onNodeWithTag("ex:6.1").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("exercise").fetchSemanticsNodes().isNotEmpty() }
        Thread.sleep(1500)
        shot("03_lam_bai_6_1_hinh")
        type("slot:T6.V2.C06.L23.E01.a:v", listOf("5", "frac", "1", "5"))
        shot("04_ban_phim_phan_so")
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()

        rule.onNodeWithTag("home").performScrollToNode(hasTestTag("lesson:T6.V2.C06.L25")); rule.onNodeWithTag("lesson:T6.V2.C06.L25").performClick()
        rule.onNodeWithTag("lesson").performScrollToNode(hasTestTag("ex:6.22")); rule.onNodeWithTag("ex:6.22").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("slot:T6.V2.C06.L25.E22.a:v").fetchSemanticsNodes().isNotEmpty() }
        type("slot:T6.V2.C06.L25.E22.a:v", listOf("3", "7", "frac", "3", "2", "done"))
        type("slot:T6.V2.C06.L25.E22.b:v", listOf("neg", "1", "1", "8", "frac", "1", "1", "2", "done"))
        shot("05_lam_bai_6_22_da_nhap")
        rule.onNodeWithTag("submit").performClick()
        shot("06_xac_nhan_nop", dialog = true)
        rule.onNodeWithTag("confirm").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("result").fetchSemanticsNodes().isNotEmpty() }
        shot("07_ket_qua")
        rule.onNodeWithTag("solution").performScrollTo().performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("solutionScreen").fetchSemanticsNodes().isNotEmpty() }
        shot("08_loi_giai")
        rule.onNodeWithTag("solutionScreen").performTouchInput { swipeUp(); swipeUp() }
        shot("09_loi_giai_cac_buoc")
        // quay về danh sách bài 25
        repeat(2) { rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; rule.waitForIdle() }
        shot("10_danh_sach_sau_khi_nop")
        rule.onNodeWithTag("lesson").performScrollToNode(hasTestTag("ex:6.29")); rule.onNodeWithTag("ex:6.29").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("exercise").fetchSemanticsNodes().isNotEmpty() }
        Thread.sleep(1200)
        rule.onNodeWithTag("slot:T6.V2.C06.L25.E29:0,2").performScrollTo()
        shot("11_so_do_6_29")
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; rule.waitForIdle()
        rule.onNodeWithTag("lesson").performScrollToNode(hasTestTag("ex:6.21")); rule.onNodeWithTag("ex:6.21").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("exercise").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("slot:T6.V2.C06.L25.E21:a+b,0").performScrollTo()
        shot("12_bang_6_21")

        // Bài 6.4: nhập đáp số, viết tay phần giải thích, nộp bài
        back(); back()
        rule.onNodeWithTag("home").performScrollToNode(hasTestTag("lesson:T6.V2.C06.L23")); rule.onNodeWithTag("lesson:T6.V2.C06.L23").performClick()
        rule.onNodeWithTag("lesson").performScrollToNode(hasTestTag("ex:6.4")); rule.onNodeWithTag("ex:6.4").performClick()
        waitTag("slot:T6.V2.C06.L23.E04.a:v")
        type("slot:T6.V2.C06.L23.E04.a:v", listOf("7", "frac", "3", "done"))
        rule.onNodeWithTag("ink:T6.V2.C06.L23.E04.a").performScrollTo().performTouchInput {
            // "21 : 3 = 7" viết tay giản lược: vài nét
            val w = width.toFloat(); val h = height.toFloat()
            fun stroke(vararg p: Pair<Float, Float>) { down(Offset(p[0].first * w, p[0].second * h)); p.drop(1).forEach { moveTo(Offset(it.first * w, it.second * h)) }; up() }
            stroke(0.08f to 0.25f, 0.14f to 0.15f, 0.2f to 0.25f, 0.08f to 0.45f, 0.21f to 0.45f)          // 2
            stroke(0.27f to 0.2f, 0.31f to 0.15f, 0.31f to 0.45f)                                     // 1
            stroke(0.06f to 0.52f, 0.34f to 0.52f)                                                    // gạch phân số
            stroke(0.13f to 0.6f, 0.24f to 0.6f, 0.18f to 0.7f, 0.25f to 0.78f, 0.18f to 0.88f, 0.11f to 0.84f) // 9 (giản lược)
            stroke(0.42f to 0.48f, 0.52f to 0.48f); stroke(0.42f to 0.56f, 0.52f to 0.56f)             // =
            stroke(0.6f to 0.3f, 0.72f to 0.3f, 0.64f to 0.45f)                                       // 7
            stroke(0.58f to 0.52f, 0.76f to 0.52f)
            stroke(0.61f to 0.62f, 0.72f to 0.62f, 0.65f to 0.72f, 0.73f to 0.8f, 0.6f to 0.86f)       // 3
        }
        shot("13_viet_tay_6_4")
        rule.onNodeWithTag("submit").performClick()
        rule.onNodeWithTag("confirm").performClick()
        waitTag("result")
        rule.onNodeWithTag("result").performTouchInput { swipeUp() }
        shot("14_ket_qua_6_4_cho_phu_huynh")
        back(); back()

        // Góc phụ huynh: nhập PIN, chấm câu có trình bày, xuất PDF
        rule.onNodeWithTag("home").performScrollToNode(hasTestTag("parentCorner"))
        shot("15_trang_chu_goc_phu_huynh")
        rule.onNodeWithTag("parentCorner").performClick()
        waitTag("pinGate")
        listOf("1", "2", "3").forEach { rule.onNodeWithTag("pin:$it").performClick() }
        shot("16_nhap_pin")
        rule.onNodeWithTag("pin:4").performClick()
        waitTag("parentHome")
        shot("17_goc_phu_huynh")
        rule.onAllNodes(tagPrefix("sub:")).onFirst().performScrollTo().performClick()
        waitTag("review")
        shot("18_cham_bai")
        rule.onNodeWithTag("score:T6.V2.C06.L23.E04.a:0.5").performScrollTo().performClick()
        rule.onNodeWithTag("comment:T6.V2.C06.L23.E04.a").performScrollTo().performTextInput("Đáp số đúng, cần ghi rõ chia cả tử và mẫu cho 3.")
        rule.onNodeWithTag("score:T6.V2.C06.L23.E04.b:0.0").performScrollTo().performClick()
        rule.onNodeWithTag("overall").performScrollTo().performTextInput("Con làm nhanh, nhớ trình bày đủ các bước.")
        rule.onNodeWithTag("saveReview").performScrollTo().performClick()
        waitTag("savedMsg")
        shot("19_da_cham")
        rule.onNodeWithTag("exportOne").performScrollTo().performClick()
        waitTag("pdfReady", 30_000)
        shot("20_pdf_san_sang", dialog = true)
        renderPdf("21_pdf_bai_6_4")
        rule.onNodeWithTag("pdfClose").performClick()
        back()
        waitTag("parentHome")
        rule.onNodeWithTag("parentHome").performTouchInput { swipeUp() }
        shot("22_lich_su_bai_nop")
        rule.onNodeWithTag("exportAll").performScrollTo().performClick()
        waitTag("pdfReady", 30_000)
        renderPdf("23_pdf_tong_hop", maxPages = 6)
        rule.onNodeWithTag("pdfClose").performClick()
        back()
        waitTag("home")

        // Chương IX: kéo cột (9.20b)
        openExercise("T6.V2.C09.L40", "9.20")
        val bar = "bar:T6.V2.C09.L40.E20.b"
        shot("29_bai_9_20")
        waitTag(bar)
        rule.onNodeWithTag(bar).performScrollTo().performTouchInput {
            val d = density; val w = width.toFloat(); val h = height.toFloat()
            val left = 34 * d; val right = w - 10 * d; val top = (26 + 14) * d; val bottom = h - 44 * d
            val gw = (right - left) / 5
            listOf(5, 12, 6, 8, 9).forEachIndexed { k, v ->
                val x = left + gw * k + gw * 0.5f; val y = bottom - (bottom - top) * v / 14f
                down(Offset(x, bottom - 4)); moveTo(Offset(x, (bottom + y) / 2)); moveTo(Offset(x, y)); up()
            }
        }
        shot("30_keo_cot_9_20")
        submitAndShot("31_ket_qua_keo_cot")
        home()

        // Biểu đồ tranh (9.18a)
        openExercise("T6.V2.C09.L39", "9.18")
        val pid = "T6.V2.C09.L39.E18.a"
        waitTag("picto:iv:8:$pid")
        rule.onNodeWithTag("picto:iv:8:$pid").performScrollTo().performClick()
        listOf(3, 4, 1, 2, 5).forEachIndexed { i, n -> repeat(n) { rule.onNodeWithTag("picto:+:$i:$pid").performScrollTo().performClick() } }
        shot("32_bieu_do_tranh_9_18")
        home()

        // Túi bóng ảo (9.53)
        openExercise("T6.V2.C09.OT9", "9.53")
        val eid = "T6.V2.C09.OT9.E53.b"
        repeat(20) { rule.onNodeWithTag("draw:$eid").performScrollTo().performClick() }
        rule.onNodeWithTag("draw:$eid").performScrollTo()
        shot("33_tui_bong_9_53")
        home()

        // Làm vào vở (9.2): chỉ có đề và lời giải mẫu
        openExercise("T6.V2.C09.L38", "9.2")
        shot("34_lam_vao_vo_9_2")
        rule.onNodeWithTag("submit").performClick()
        waitTag("solutionScreen")
        shot("35_loi_giai_mau_9_2")
        home()

        // Bảng vẽ hình (8.8): vẽ đường thẳng AE
        openExercise("T6.V2.C08.L32", "8.8")
        val gid = "geo:T6.V2.C08.L32.E08"
        rule.onNodeWithTag(gid).performScrollTo().performTouchInput {
            val c = width / 14f
            fun p(x: Float, y: Float) = Offset(x * c, y * c)
            down(p(3.455f, 1.83f)); moveTo(p(4.5f, 3f)); moveTo(p(6.33f, 4.5775f)); up()
            down(p(6.905f, 1.53f)); moveTo(p(4f, 3f)); moveTo(p(2.65f, 4.1375f)); up()
        }
        shot("36_bang_ve_8_8")
        home()

        // Thanh mục dưới đáy: Tiến độ, Cài đặt (cỡ chữ), Phụ huynh
        rule.onNodeWithTag("tab:tiendo").performClick(); waitTag("progress")
        shot("50_tien_do")
        rule.onNodeWithTag("progress").performScrollToNode(hasTestTag("chapter:0")); rule.onNodeWithTag("chapter:0").performClick()
        rule.onNodeWithTag("progress").performScrollToNode(hasTestTag("chapter:0"))
        shot("51_tien_do_chuong_6")
        rule.onNodeWithTag("tab:caidat").performClick(); waitTag("settings")
        shot("52_cai_dat")
        rule.onNodeWithTag("font:Rất lớn").performClick()
        shot("53_cai_dat_chu_rat_lon")
        rule.onNodeWithTag("tab:hoc").performClick(); waitTag("home")
        shot("54_trang_chu_chu_rat_lon")
        rule.onNodeWithTag("tab:caidat").performClick(); waitTag("settings")
        rule.onNodeWithTag("font:Vừa").performClick()
        rule.onNodeWithTag("tab:phuhuynh").performClick()
        rule.waitUntil(15_000) { rule.onAllNodesWithTag("parentHome").fetchSemanticsNodes().isNotEmpty() || rule.onAllNodesWithTag("pinGate").fetchSemanticsNodes().isNotEmpty() }
        shot("55_tab_phu_huynh")
        back(); waitTag("home")
    }

    private fun home() {
        repeat(5) { if (rule.onAllNodesWithTag("home").fetchSemanticsNodes().isEmpty()) back() }
        waitTag("home")
    }

    private fun openExercise(lesson: String, no: String) {
        waitTag("home")
        rule.onNodeWithTag("home").performScrollToNode(hasTestTag("lesson:$lesson")); rule.onNodeWithTag("lesson:$lesson").performClick()
        waitTag("lesson")
        rule.onNodeWithTag("lesson").performScrollToNode(hasTestTag("ex:$no")); rule.onNodeWithTag("ex:$no").performClick()
        waitTag("exercise"); Thread.sleep(1000)
    }

    private fun submitAndShot(name: String) {
        rule.onNodeWithTag("submit").performClick()
        rule.onNodeWithTag("confirm").performClick()
        waitTag("result")
        rule.onAllNodes(tagPrefix("result")).onFirst().performTouchInput { swipeUp() }
        shot(name)
    }
}
