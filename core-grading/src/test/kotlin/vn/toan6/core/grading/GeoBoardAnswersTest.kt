package vn.toan6.core.grading

import kotlinx.serialization.json.*
import kotlin.math.*
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Bài làm dựng giống hệt cách bảng vẽ trên app tạo ra (toạ độ làm tròn 3 chữ số, điểm bắt vào nút lưới,
 * giao điểm hoặc trung điểm, tia vẽ theo thước đo góc) cho 8 bài vẽ hình Chương VIII: phải đạt điểm tối đa.
 */
class GeoBoardAnswersTest {
    private val root = Json.parseToJsonElement(javaClass.getResource("/grading-rules-C08.json")!!.readText()).jsonObject
    private val rules = root["rules"]!!.jsonObject
    private fun r3(v: Double) = (v * 1000).roundToInt() / 1000.0
    private fun pt(x: Double, y: Double) = buildJsonArray { add(r3(x)); add(r3(y)) }
    private fun obj(type: String, name: String, p: Pair<Double, Double>, q: Pair<Double, Double>) = buildJsonObject {
        put("type", type); put("name", name); put("p", pt(p.first, p.second)); put("q", pt(q.first, q.second))
    }
    private fun inter(a: Pair<Double, Double>, b: Pair<Double, Double>, c: Pair<Double, Double>, d: Pair<Double, Double>): Pair<Double, Double> {
        val rx = b.first - a.first; val ry = b.second - a.second; val sx = d.first - c.first; val sy = d.second - c.second
        val den = rx * sy - ry * sx; val t = ((c.first - a.first) * sy - (c.second - a.second) * sx) / den
        return (a.first + t * rx) to (a.second + t * ry)
    }
    private fun answer(points: Map<String, Pair<Double, Double>>, objects: List<JsonObject>) = buildJsonObject {
        putJsonObject("points") { points.forEach { (k, v) -> put(k, pt(v.first, v.second)) } }
        putJsonArray("objects") { objects.forEach { add(it) } }
    }
    private fun check(id: String, a: JsonObject) {
        val r = Grader.grade(rules[id]!!.jsonObject, a)
        assertEquals(1.0, r.score, 1e-9, "$id: ${r.feedback}")
    }
    private fun given(id: String): Map<String, Pair<Double, Double>> {
        val g = rules[id]!!.jsonObject["given"]!!.jsonObject["points"]!!.jsonObject
        return g.mapValues { (_, v) -> v.jsonArray[0].jsonPrimitive.double to v.jsonArray[1].jsonPrimitive.double }
    }
    private infix fun Int.at(y: Int) = this.toDouble() to y.toDouble()

    @Test fun bai8_5() = check("T6.V2.C08.L32.E05", answer(mapOf("A" to (5 at 4), "B" to (6 at 2)), listOf(obj("line", "d", 2 at 4, 10 at 4))))
    @Test fun bai8_6() = check("T6.V2.C08.L32.E06", answer(mapOf("M" to (6 at 4), "N" to (6 at 7)),
        listOf(obj("line", "a", 1 at 4, 12 at 4), obj("line", "b", 6 at 1, 6 at 8))))
    @Test fun bai8_7() {
        val a = obj("line", "a", 7 at 4, 12 at 4); val b = obj("line", "b", 7 at 4, 7 at 8); val c = obj("line", "c", 3 at 0, 11 at 8)
        val C = inter(10 at 4, 7 at 7, 3 at 0, 11 at 8)   // điểm bắt vào giao điểm của đường AB với c
        check("T6.V2.C08.L32.E07", answer(mapOf("S" to (7 at 4), "A" to (10 at 4), "B" to (7 at 7), "C" to C), listOf(a, b, c, obj("line", "d", 10 at 4, 7 at 7))))
    }
    @Test fun bai8_8() {
        val P = given("T6.V2.C08.L32.E08")
        val ls = listOf("AE", "BD", "BF", "EC", "AF", "DC").mapIndexed { i, n -> obj("line", "d$i", P[n.substring(0, 1)]!!, P[n.substring(1)]!!) }
        check("T6.V2.C08.L32.E08", answer(P, ls))
    }
    @Test fun bai8_9() {
        val P = given("T6.V2.C08.L32.E09").toMutableMap()
        fun x(s: String) = inter(P[s.substring(0, 1)]!!, P[s.substring(1, 2)]!!, P[s.substring(2, 3)]!!, P[s.substring(3)]!!)
        P["I"] = x("AEBD"); P["J"] = x("BFEC"); P["K"] = x("AFDC")
        val ls = listOf("AE", "BD", "BF", "EC", "AF", "DC").map { n -> obj("line", n, P[n.substring(0, 1)]!!, P[n.substring(1)]!!) }
        check("T6.V2.C08.L32.E09", answer(P, ls))
    }
    @Test fun bai8_39a() = check("T6.V2.C08.L35.E39.a", answer(mapOf("B" to (3 at 6), "C" to (7 at 6), "A" to (5 at 2), "D" to (2 at 8), "I" to (5 at 6)),
        listOf(obj("segment", "BC", 3 at 6, 7 at 6), obj("ray", "Ax", 5 at 2, 3 at 6))))
    @Test fun bai8_48() {
        // Mx nằm ngang; My vẽ bằng thước đo góc: 45° tính từ vạch 0 theo Mx, lật lên phía trên
        val m = 5 at 5; val phi = -Math.toRadians(45.0)
        val my = (5 + 2 * cos(phi)) to (5 + 2 * sin(phi)); val myp = (5 - 2 * cos(phi)) to (5 - 2 * sin(phi))
        check("T6.V2.C08.L37.E48", answer(mapOf("M" to m), listOf(obj("ray", "Mx", m, 10 at 5), obj("ray", "My", m, my),
            obj("ray", "Mx'", m, 3 at 5), obj("ray", "My'", m, myp))))
    }
    @Test fun bai8_55() {
        // ngôi sao 6 cánh trên lưới: hai tam giác lồng nhau, 12 điểm, 6 hàng 4 cây
        val pts = listOf(7 at 1, 1 at 7, 13 at 7, 7 at 9, 1 at 3, 13 at 3, 3 at 5, 5 at 3, 5 at 7, 9 at 3, 9 at 7, 11 at 5)
        check("T6.V2.C08.OT8.E55", answer(pts.mapIndexed { i, p -> ('A' + i).toString() to p }.toMap(), emptyList()))
    }
}
