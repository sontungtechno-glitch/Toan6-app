package vn.toan6.core.content

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class LoaderTest {
    @Test fun loadsChapter6() {
        val f = listOf("../app-toan6/src/main/assets/content/C06.json").map(::File).first { it.exists() }
        val p = ContentLoader.parse(f.readText())
        assertEquals(60, p.lessons.sumOf { it.exercises.size })
        assertEquals(87, p.lessons.sumOf { l -> l.exercises.sumOf { it.items.size } })
        p.lessons.flatMap { it.exercises }.flatMap { it.items }.forEach { assert(it.solution.cacBuoc.isNotEmpty()) }
    }
    @Test fun loadsChapter7() {
        val p = ContentLoader.parse(File("../app-toan6/src/main/assets/content/C07.json").readText())
        assertEquals(87, p.lessons.sumOf { l -> l.exercises.sumOf { it.items.size } })
        p.lessons.flatMap { it.exercises }.flatMap { it.items }.forEach { assert(it.solution.cacBuoc.isNotEmpty()) }
    }
}
