package vn.toan6.core.content

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class KnowledgeTest {
    private val chapters = listOf("C06", "C07", "C08", "C09")
    private fun knowledge() = chapters.flatMap { KnowledgeLoader.parse(File("../app-toan6/src/main/assets/kien_thuc/$it.json").readText()).lessons }
    private fun lessonIds() = chapters.flatMap { ContentLoader.parse(File("../app-toan6/src/main/assets/content/$it.json").readText()).lessons.map { l -> l.id } }

    /** Mọi bài học trong app đều có Kiến thức cần nhớ, không thừa bài nào. */
    @Test fun coversEveryLesson() {
        val k = knowledge().map { it.id }
        assertEquals(k.size, k.toSet().size, "Trùng bài")
        assertEquals(lessonIds().toSet(), k.toSet())
    }

    /** Mỗi bài đủ các phần chính. */
    @Test fun everyLessonHasCoreSections() = knowledge().forEach { l ->
        assertTrue(l.tomTat.isNotBlank() && l.mucTieu.isNotEmpty(), l.id)
        assertTrue(l.khaiNiem.isNotEmpty() || l.soDo.isNotEmpty(), "${l.id}: thiếu khái niệm/sơ đồ")
        assertTrue(l.viDuMau.isNotEmpty() && l.loiSai.isNotEmpty() && l.meoNho.isNotEmpty() && l.tuKiemTra.isNotEmpty(), l.id)
        l.viDuMau.forEach { assertTrue(it.cacBuoc.isNotEmpty(), l.id) }
    }

    /** Công thức viết đúng: không lẫn ký tự điều khiển (lỗi \f, \n, \t do quên nhân đôi \\), $ và ngoặc { } cân đối, chỉ dùng lệnh app vẽ được. */
    @Test fun mathIsWellFormed() {
        val supported = setOf("frac", "dfrac", "text", "widehat", "cdot", "times", "ne", "le", "ge", "approx", "in", "notin", "ldots",
            "quad", "circ", "to", "angle", ",", "%", "{", "}")
        knowledge().forEach { l ->
            strings(l).forEach { s ->
                assertTrue(s.none { it < ' ' && it != '\n' }, "${l.id}: ký tự điều khiển trong \"$s\"")
                assertEquals(0, s.count { it == '$' } % 2, "${l.id}: thiếu \$ trong \"$s\"")
                assertEquals(s.count { it == '{' }, s.count { it == '}' }, "${l.id}: ngoặc lệch trong \"$s\"")
                Regex("""\\([A-Za-z]+|.)""").findAll(s).forEach { m ->
                    assertTrue(m.groupValues[1] in supported, "${l.id}: lệnh \\${m.groupValues[1]} chưa hỗ trợ trong \"$s\"")
                }
            }
        }
    }

    private fun strings(l: LessonKnowledge): List<String> = buildList {
        add(l.tomTat); addAll(l.mucTieu); addAll(l.meoNho)
        l.soDo.forEach { add(it.ten); addAll(it.y) }
        l.khaiNiem.forEach { add(it.ten); add(it.noiDung); it.viDu?.let(::add) }
        l.quyTac.forEach { add(it.ten); add(it.noiDung); it.congThuc?.let(::add) }
        l.viDuMau.forEach { add(it.de); addAll(it.cacBuoc); add(it.ketQua) }
        l.loiSai.forEach { add(it.sai); add(it.dung); add(it.viSao) }
        l.tuKiemTra.forEach { add(it.hoi); add(it.dap) }
    }
}
