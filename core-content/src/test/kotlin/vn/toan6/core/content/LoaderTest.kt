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
    @Test fun loadsChapter8and9() {
        for ((ch, n) in listOf("C08" to 69, "C09" to 102)) {
            val p = ContentLoader.parse(File("../app-toan6/src/main/assets/content/$ch.json").readText())
            assertEquals(n, p.lessons.sumOf { l -> l.exercises.sumOf { it.items.size } })
            p.lessons.flatMap { it.exercises }.flatMap { it.items }.filter { it.input.type == "bar_chart" }.forEach { assert(it.input.axis != null && it.input.categories != null) }
            p.lessons.flatMap { it.exercises }.flatMap { it.items }.filter { it.input.type == "geo" }.forEach { assert(it.input.canvas != null) }
        }
    }
    @Test fun loadsChapter7() {
        val p = ContentLoader.parse(File("../app-toan6/src/main/assets/content/C07.json").readText())
        assertEquals(87, p.lessons.sumOf { l -> l.exercises.sumOf { it.items.size } })
        p.lessons.flatMap { it.exercises }.flatMap { it.items }.forEach { assert(it.solution.cacBuoc.isNotEmpty()) }
    }
}
