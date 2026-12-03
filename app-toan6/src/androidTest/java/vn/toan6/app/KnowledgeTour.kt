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

/** Kiến thức cần nhớ: mở từ danh sách bài và từ màn làm bài, nhảy theo mục lục, xem đáp án tự kiểm tra; mở đủ 26 bài. */
@RunWith(AndroidJUnit4::class)
class KnowledgeTour {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val dir by lazy {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        File(ctx.filesDir, "screens").apply { mkdirs() }
    }
    private fun shot(name: String) {
        rule.waitForIdle(); Thread.sleep(700); rule.waitForIdle()
        val bmp = rule.onAllNodes(isRoot()).onFirst().captureToImage().asAndroidBitmap()
        val f = File(dir, "$name.png"); f.parentFile?.mkdirs()
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun has(tag: String) = rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun waitTag(tag: String, ms: Long = 15_000) = rule.waitUntil(ms) { has(tag) }
    private fun back() { rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; rule.waitForIdle() }

    private fun ensureHome() {
        rule.waitUntil(15_000) { has("home") || has("start") || has("profile") }
        if (has("start")) { rule.onNodeWithTag("start").performClick(); waitTag("profile") }
        if (has("profile")) {
            rule.onNodeWithTag("f:name").performScrollTo().performTextInput("Nguyễn Minh An")
            rule.onNodeWithTag("f:pin").performScrollTo().performTextInput("1234")
            rule.onNodeWithTag("f:pin2").performScrollTo().performTextInput("1234")
            rule.onNodeWithTag("saveProfile").performScrollTo().performClick()
        }
        waitTag("home")
    }
    private fun home() { repeat(6) { if (!has("home")) back() }; waitTag("home") }
    private fun openLesson(id: String) {
        home()
        rule.onNodeWithTag("home").performScrollToNode(hasTestTag("lesson:$id")); rule.onNodeWithTag("lesson:$id").performClick()
        waitTag("lesson")
    }
    private fun openKnowledge(id: String) {
        openLesson(id)
        rule.onNodeWithTag("knowledgeCard").performClick()
        waitTag("knowledge")
    }
    /** Chụp từng phần bằng cách chạm mục lục ở đầu trang. */
    private fun tourParts(prefix: String) {
        shot("${prefix}_0_dau_trang")
        listOf("SoDo", "KhaiNiem", "QuyTac", "ViDu", "LoiSai", "MeoNho", "TuKiemTra").forEachIndexed { i, p ->
            if (!has("toc:$p")) return@forEachIndexed
            rule.onNodeWithTag("toc:$p").performScrollTo().performClick(); Thread.sleep(500)
            if (p == "TuKiemTra" && has("check:0")) rule.onNodeWithTag("check:0").performScrollTo().performClick()
            shot("${prefix}_${i + 1}_$p")
        }
    }

    @Test fun tour() {
        ensureHome()
        // Thẻ "Kiến thức cần nhớ" ở đầu danh sách bài tập
        openLesson("T6.V2.C06.L23")
        shot("50_bai_23_the_kien_thuc")
        rule.onNodeWithTag("knowledgeCard").performClick(); waitTag("knowledge")
        tourParts("51_kt_bai_23")
        // Bài hình học (ký hiệu góc, độ) và bài xác suất
        openKnowledge("T6.V2.C08.L37"); tourParts("52_kt_bai_37")
        openKnowledge("T6.V2.C09.L43"); tourParts("53_kt_bai_43")
        // Bài ôn tập có sơ đồ chương
        openKnowledge("T6.V2.C06.OT6"); tourParts("54_kt_on_tap_6")
        // Mở từ màn làm bài (nút bóng đèn)
        openLesson("T6.V2.C07.L31")
        rule.onNodeWithTag("lesson").performScrollToNode(hasTestTag("ex:7.24")); rule.onNodeWithTag("ex:7.24").performClick()
        waitTag("exercise"); Thread.sleep(800)
        shot("55_lam_bai_nut_kien_thuc")
        rule.onNodeWithTag("openKnowledge").performClick(); waitTag("knowledge")
        shot("56_kt_mo_tu_bai_lam")
        back(); waitTag("exercise")
    }

    /** Mở đủ mọi bài: trang hiện được, cuộn tới cuối, chụp đầu trang vào screens/kien_thuc/. */
    @Test fun everyLesson() {
        ensureHome()
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Toan6App
        val ids = app.content.chapters.flatMap { it.lessons }.map { it.id }
        check(ids.all { app.content.knowledgeOf(it) != null }) { "Thiếu kiến thức: " + ids.filter { app.content.knowledgeOf(it) == null } }
        ids.forEach { id ->
            openKnowledge(id)
            shot("kien_thuc/$id")
            rule.onNodeWithTag("knowledgeDone").performScrollTo().assertIsDisplayed()
            rule.onNodeWithTag("knowledgeDone").performClick()
            waitTag("lesson")
        }
    }
}
