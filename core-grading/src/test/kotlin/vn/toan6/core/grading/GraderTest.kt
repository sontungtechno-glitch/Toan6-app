package vn.toan6.core.grading

import kotlinx.serialization.json.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GraderTest {
    @Test
    fun allContentTestCasesPass() {
        val txt = javaClass.getResource("/grading-rules-C06.json")!!.readText()
        val root = Json.parseToJsonElement(txt).jsonObject
        val rules = root["rules"]!!.jsonObject; val tests = root["testCases"]!!.jsonObject
        var total = 0; val fails = mutableListOf<String>()
        for ((id, arr) in tests) {
            for (t in arr.jsonArray) {
                total++
                val o = t.jsonObject
                val exp = o["expect"]!!.jsonPrimitive.double
                val got = Grader.grade(rules[id]!!.jsonObject, o["answer"]!!.jsonObject).score
                if (Math.abs(got - exp) > 1e-3) fails += "$id ${o["why"]} expect=$exp got=$got answer=${o["answer"]}"
            }
        }
        println("Đã chạy $total test case, lỗi ${fails.size}")
        assertTrue(fails.isEmpty(), fails.joinToString("\n"))
        assertEquals(355, total)
    }
}
