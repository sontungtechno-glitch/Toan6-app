package vn.toan6.app.data

import android.content.Context
import vn.toan6.core.content.ContentLoader
import vn.toan6.core.content.ContentPackage
import vn.toan6.core.content.Exercise
import vn.toan6.core.content.Lesson

/** Đọc Content Package đóng gói trong assets (không cần mạng, không gọi AI). */
class ContentRepository(private val ctx: Context) {
    val chapters: List<ContentPackage> by lazy {
        ctx.assets.list("content")!!.sorted().map { f -> ContentLoader.parse(ctx.assets.open("content/$f").bufferedReader().readText()) }
    }
    fun lesson(id: String): Lesson? = chapters.flatMap { it.lessons }.firstOrNull { it.id == id }
    fun exercise(id: String): Exercise? = chapters.flatMap { it.lessons }.flatMap { it.exercises }.firstOrNull { it.id == id }
    fun lessonOf(exerciseId: String): Lesson? = chapters.flatMap { it.lessons }.firstOrNull { l -> l.exercises.any { it.id == exerciseId } }
}
