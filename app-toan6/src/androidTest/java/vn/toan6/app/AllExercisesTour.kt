package vn.toan6.app

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import vn.toan6.app.ui.ExerciseViewModel
import vn.toan6.app.ui.screens.ExerciseScreen
import vn.toan6.app.ui.screens.ModelSolutionScreen
import vn.toan6.app.ui.theme.Toan6Theme
import java.io.File

/**
 * Mở lần lượt mọi bài tập của cả 4 chương: màn làm bài và màn lời giải.
 * Bài nào làm app lỗi thì kiểm thử dừng và ghi tên bài vào all/log.txt.
 * Ảnh chụp thu nhỏ (cuộn hết trang) lưu ở files/screens/all/ để duyệt nhanh.
 */
@RunWith(AndroidJUnit4::class)
class AllExercisesTour {
    @get:Rule val rule = createComposeRule()

    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir by lazy { File(ctx.filesDir, "screens/all").apply { mkdirs() } }
    private val log by lazy { File(dir, "log.txt") }

    private fun capturePages(tag: String, name: String, slow: Boolean) {
        rule.waitForIdle(); Thread.sleep(if (slow) 900 else 250); rule.waitForIdle()
        for (page in 1..5) {
            val bmp = rule.onAllNodes(isRoot()).onFirst().captureToImage().asAndroidBitmap()
            val small = Bitmap.createScaledBitmap(bmp, bmp.width / 3, bmp.height / 3, true)
            File(dir, "${name}_$page.jpg").outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 72, it) }
            val node = rule.onNodeWithTag(tag).fetchSemanticsNode()
            val range = node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) ?: return
            if (range.value() >= range.maxValue() - 1f) return
            val h = node.size.height * 0.8f
            rule.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, h) }
            rule.waitForIdle(); Thread.sleep(150)
        }
    }

    @Test fun everyExercise() {
        val app = ctx.applicationContext as Toan6App
        val all = app.content.chapters.flatMap { it.lessons }.flatMap { it.exercises }
        var screen by mutableStateOf<Pair<String, String>?>(null)   // (kiểu màn, id bài)
        rule.setContent {
            Toan6Theme {
                val s = screen
                if (s != null) {
                    val (kind, id) = s
                    if (kind == "ex") {
                        val vm = androidx.compose.runtime.remember(id) { ExerciseViewModel(app, id) }
                        ExerciseScreen(vm, onBack = {}, onSubmitted = {})
                    }
                    else ModelSolutionScreen(app, id, onBack = {})
                }
            }
        }
        log.writeText("Tổng số bài: ${all.size}\n")
        all.forEachIndexed { i, ex ->
            val n = "%03d_%s".format(i + 1, ex.no.replace('.', '_'))
            val slow = ex.diagram != null || ex.items.any { it.input.type in setOf("geo", "bar_chart", "pictogram", "experiment") }
            log.appendText("$n ${ex.id} làm bài… ")
            screen = "ex" to ex.id
            rule.waitUntil(15_000) { rule.onAllNodesWithTag("exercise").fetchSemanticsNodes().isNotEmpty() }
            capturePages("exercise", "${n}_a_lam", slow)
            log.appendText("lời giải… ")
            screen = "sol" to ex.id
            rule.waitUntil(15_000) { rule.onAllNodesWithTag("solutionScreen").fetchSemanticsNodes().isNotEmpty() }
            capturePages("solutionScreen", "${n}_b_giai", slow)
            log.appendText("ok\n")
        }
        log.appendText("XONG: mở được ${all.size} bài\n")
    }
}
