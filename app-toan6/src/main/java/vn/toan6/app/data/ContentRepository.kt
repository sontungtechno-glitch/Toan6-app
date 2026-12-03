package vn.toan6.app.data

import android.content.Context
import vn.toan6.core.content.ContentLoader
import vn.toan6.core.content.ContentPackage
import vn.toan6.core.content.Exercise
import vn.toan6.core.content.KnowledgeLoader
import vn.toan6.core.content.Lesson
import vn.toan6.core.content.LessonKnowledge

/** Đọc Content Package đóng gói trong assets (không cần mạng, không gọi AI). */
class ContentRepository(private val ctx: Context) {
    val chapters: List<ContentPackage> by lazy {
        ctx.assets.list("content")!!.sorted().map { f -> supportedOnly(ContentLoader.parse(ctx.assets.open("content/$f").bufferedReader().readText())) }
    }

    companion object {
        /** Kiểu nhập app đã hỗ trợ. Câu có kiểu khác (gói chương mới hơn app) được ẩn, bài không còn câu nào cũng ẩn. */
        val SUPPORTED = setOf("value", "values", "named", "compare", "choice", "table", "pyramid", "equations", "multi",
            "bar_chart", "pictogram", "experiment", "geo", "notebook")
        private fun ok(i: vn.toan6.core.content.InputSpec): Boolean = i.type in SUPPORTED && (i.parts ?: emptyList()).all { ok(it.input) }
        fun supportedOnly(p: ContentPackage): ContentPackage = p.copy(lessons = p.lessons.map { l ->
            l.copy(exercises = l.exercises.map { e -> e.copy(items = e.items.filter { ok(it.input) }) }.filter { it.items.isNotEmpty() })
        }.filter { it.exercises.isNotEmpty() })
    }
    /** Kiến thức cần nhớ của từng bài (assets/kien_thuc), theo mã bài. */
    val knowledge: Map<String, LessonKnowledge> by lazy {
        (ctx.assets.list("kien_thuc") ?: emptyArray()).sorted().flatMap { f ->
            KnowledgeLoader.parse(ctx.assets.open("kien_thuc/$f").bufferedReader().readText()).lessons
        }.associateBy { it.id }
    }
    fun knowledgeOf(lessonId: String): LessonKnowledge? = knowledge[lessonId]

    fun lesson(id: String): Lesson? = chapters.flatMap { it.lessons }.firstOrNull { it.id == id }
    fun exercise(id: String): Exercise? = chapters.flatMap { it.lessons }.flatMap { it.exercises }.firstOrNull { it.id == id }
    fun lessonOf(exerciseId: String): Lesson? = chapters.flatMap { it.lessons }.firstOrNull { l -> l.exercises.any { it.id == exerciseId } }
}
