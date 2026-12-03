package vn.toan6.app

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Bảng vẽ hình học (Chương VIII): vẽ thật bằng thao tác chạm, đặt tên, dùng thước đo góc, nộp bài và chụp màn hình. */
@RunWith(AndroidJUnit4::class)
class GeoTour {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val dir by lazy {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        File(ctx.filesDir, "screens").apply { mkdirs() }
    }
    private fun shot(name: String) {
        rule.waitForIdle(); Thread.sleep(600); rule.waitForIdle()
        val bmp = rule.onAllNodes(isRoot()).onFirst().captureToImage().asAndroidBitmap()
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun has(tag: String) = rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun waitTag(tag: String, ms: Long = 15_000) = rule.waitUntil(ms) { has(tag) }
    private fun back() { rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; rule.waitForIdle() }
    private val tagPrefix = { p: String -> SemanticsMatcher("tag $p*") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(p) == true } }

    /** Vào được trang chủ dù app mới cài (chào mừng, tạo hồ sơ) hay đã có hồ sơ. */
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
    private fun openExercise(lesson: String, no: String) {
        waitTag("home")
        rule.onNodeWithTag("home").performScrollToNode(hasTestTag("lesson:$lesson")); rule.onNodeWithTag("lesson:$lesson").performClick()
        waitTag("lesson")
        rule.onNodeWithTag("lesson").performScrollToNode(hasTestTag("ex:$no")); rule.onNodeWithTag("ex:$no").performClick()
        waitTag("exercise"); Thread.sleep(800)
    }
    private fun submitAndShot(name: String) {
        rule.onNodeWithTag("submit").performClick()
        rule.onNodeWithTag("confirm").performClick()
        waitTag("result")
        shot(name)
        rule.onAllNodes(tagPrefix("result")).onFirst().performTouchInput { swipeUp() }
        shot(name + "_duoi")
    }

    private fun tool(g: String, t: String) = rule.onNodeWithTag("$g:tool:$t").performScrollTo().performClick()
    /** Thao tác trên bảng vẽ theo toạ độ ô lưới. */
    private fun board(g: String, cols: Int = 14, block: TouchInjectionScope.(p: (Double, Double) -> Offset) -> Unit) {
        rule.onNodeWithTag(g).performScrollTo().performTouchInput {
            val c = width / cols.toFloat()
            block { x, y -> Offset((x * c).toFloat(), (y * c).toFloat()) }
        }
        rule.waitForIdle()
    }
    private fun drag(g: String, x0: Double, y0: Double, x1: Double, y1: Double) = board(g) { p ->
        down(p(x0, y0)); moveTo(p((x0 + x1) / 2, (y0 + y1) / 2)); moveTo(p(x1, y1)); up()
    }
    private fun tap(g: String, x: Double, y: Double) = board(g) { p -> down(p(x, y)); up() }
    private fun name(g: String, n: String) { waitTag("$g:sug:$n"); rule.onNodeWithTag("$g:sug:$n").performClick(); rule.waitForIdle() }

    @Test fun geoTour() {
        ensureHome()

        // 8.9: chấm giao điểm của các đường cho sẵn (bắt vào giao điểm, hiện tên hai đường)
        openExercise("T6.V2.C08.L32", "8.9")
        val g9 = "geo:T6.V2.C08.L32.E09"
        shot("40_bang_ve_8_9")
        tool(g9, "point")
        board(g9) { p -> down(p(4.7, 2.9)) }
        shot("41_bat_giao_diem_8_9")
        board(g9) { p -> up() }
        tap(g9, 4.612, 2.935); name(g9, "I")
        tap(g9, 8.05, 2.8); tap(g9, 8.093, 2.783); name(g9, "J")
        tap(g9, 5.7, 2.9); tap(g9, 5.688, 2.888); name(g9, "K")
        shot("42_bang_ve_8_9_xong")
        submitAndShot("43_ket_qua_8_9")
        home()

        // 8.48: góc xMy = 45° bằng thước đo góc ảo, rồi hai tia đối
        openExercise("T6.V2.C08.L37", "8.48")
        val g48 = "geo:T6.V2.C08.L37.E48"
        tool(g48, "ray")
        drag(g48, 5.0, 5.0, 11.0, 5.0)                 // tia Ax (gốc tự đặt tên A)
        tool(g48, "label"); tap(g48, 5.0, 5.0); name(g48, "M")   // đổi tên A -> M, tia thành Mx
        tool(g48, "protractor"); tap(g48, 5.0, 5.0)
        tool(g48, "ray")
        board(g48) { p -> down(p(5.0, 5.0)); moveTo(p(6.0, 4.2)); moveTo(p(7.5, 2.5)) }
        shot("44_thuoc_do_goc_8_48")
        board(g48) { p -> up() }
        drag(g48, 5.0, 5.0, 1.0, 5.1)                  // gần ngược hướng Mx: bắt thành tia đối Mx'
        drag(g48, 5.0, 5.0, 3.0, 7.0)                  // tia đối My'
        shot("45_bang_ve_8_48_xong")
        submitAndShot("46_ket_qua_8_48")
        home()

        // 8.39a: đoạn thẳng BC dài 4 cm, đo bằng thước thẳng, trung điểm I
        openExercise("T6.V2.C08.L35", "8.39")
        val g39 = "geo:T6.V2.C08.L35.E39.a"
        tool(g39, "segment"); drag(g39, 3.0, 6.0, 7.0, 6.0)
        tool(g39, "label"); tap(g39, 7.0, 6.0); name(g39, "C"); tap(g39, 3.0, 6.0); name(g39, "B")
        tool(g39, "point"); tap(g39, 5.0, 2.0)
        tool(g39, "ray"); drag(g39, 5.0, 2.0, 3.0, 6.0)
        tool(g39, "point"); tap(g39, 2.0, 8.0); tap(g39, 5.05, 6.05)   // D trên tia AB; trung điểm của BC
        tap(g39, 5.0, 6.0); name(g39, "I")
        tool(g39, "ruler"); drag(g39, 3.0, 6.0, 7.0, 6.0)
        shot("47_thuoc_thang_8_39")
        submitAndShot("47b_ket_qua_8_39")
        home()

        // 8.55: ngôi sao 6 cánh, 12 cây thành 6 hàng 4 cây
        openExercise("T6.V2.C08.OT8", "8.55")
        val g55 = "geo:T6.V2.C08.OT8.E55"
        tool(g55, "line")
        // đỉnh dưới (7, 9) nằm đúng mép khung: chạm hơi vào trong (8,8), điểm vẫn bắt về nút lưới
        fun e(v: Int) = if (v == 9) 8.8 else v.toDouble()
        listOf(listOf(7, 1, 1, 7), listOf(1, 7, 13, 7), listOf(13, 7, 7, 1), listOf(7, 9, 1, 3), listOf(1, 3, 13, 3), listOf(13, 3, 7, 9))
            .forEach { (a, b, c, d) -> drag(g55, e(a), e(b), e(c), e(d)) }
        tool(g55, "point")
        listOf(7 to 1, 1 to 7, 13 to 7, 7 to 9, 1 to 3, 13 to 3, 3 to 5, 5 to 3, 5 to 7, 9 to 3, 9 to 7, 11 to 5)
            .forEach { (x, y) -> tap(g55, e(x), e(y)) }
        shot("48_ngoi_sao_8_55")
        submitAndShot("49_ket_qua_8_55")
        home()
    }
}
