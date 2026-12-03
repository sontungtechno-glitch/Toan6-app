package vn.toan6.app

import android.graphics.Bitmap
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

    @Test fun tour() {
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("home").fetchSemanticsNodes().isNotEmpty() || rule.onAllNodesWithTag("start").fetchSemanticsNodes().isNotEmpty() }
        if (rule.onAllNodesWithTag("start").fetchSemanticsNodes().isNotEmpty()) { shot("00_chao_mung"); rule.onNodeWithTag("start").performClick() }
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("home").fetchSemanticsNodes().isNotEmpty() }
        shot("01_trang_chu")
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
    }
}
