package vn.toan6.core.grading

import kotlinx.serialization.json.*
import vn.toan6.core.math.AnswerParser
import vn.toan6.core.math.Rational
import kotlin.math.*

/**
 * Chấm các bài làm trực tiếp trên app (Chương VIII–IX): kéo cột, biểu đồ tranh, túi bóng ảo, bảng vẽ hình học.
 * Bản chuyển từ g_bar, g_picto, g_exp, g_geo trong tools/grader.py; cùng quy tắc, cùng sai số.
 */
object InteractiveGrader {
    val KINDS = setOf("bar_chart", "pictogram", "experiment", "geo_construct", "notebook")

    private fun r(score: Double, code: String, msg: String) = GradeResult(Math.round(score * 10000) / 10000.0, code, msg)
    private fun status(ok: Int, n: Int) = if (ok == n) "correct" else if (ok > 0) "partial" else "wrong"
    /** Số từ chuỗi hoặc số JSON; null nếu không đọc được. */
    private fun num(e: JsonElement?): Rational? {
        if (e == null || e is JsonNull || e !is JsonPrimitive) return null
        return AnswerParser.tryParse(e.content)?.value
    }

    fun grade(kind: String, rule: JsonObject, ans: JsonObject): GradeResult = when (kind) {
        "bar_chart" -> bar(rule, ans)
        "pictogram" -> picto(rule, ans)
        "experiment" -> experiment(rule, ans)
        "geo_construct" -> geo(rule, ans)
        "notebook" -> r(0.0, "notebook", "Làm vào vở, phụ huynh kiểm tra.")
        else -> error(kind)
    }

    private fun bar(rule: JsonObject, ans: JsonObject): GradeResult {
        val want = rule["series"]!!.jsonArray.map { it.jsonObject["values"]!!.jsonArray }
        val got = (ans["series"] as? JsonArray)
        val n = want.sumOf { it.size }; var ok = 0
        want.forEachIndexed { i, w -> w.forEachIndexed { j, v ->
            val g = ((got?.getOrNull(i) as? JsonArray)?.getOrNull(j))
            val a = num(g); if (a != null && a == num(v)) ok++
        } }
        return r(ok.toDouble() / n, status(ok, n), if (ok == n) "Biểu đồ đúng." else "Đúng $ok/$n cột.")
    }

    private fun picto(rule: JsonObject, ans: JsonObject): GradeResult {
        val iv = num(ans["iconValue"]); val cnt = ans["counts"] as? JsonArray ?: JsonArray(emptyList())
        val vals = rule["values"]!!.jsonArray; val n = vals.size
        if (iv == null || iv <= Rational.of(0)) return r(0.0, "unreadable", "Em chưa chọn mỗi biểu tượng ứng với bao nhiêu.")
        val opts = rule["iconValueOptions"] as? JsonArray
        if (opts != null && opts.isNotEmpty() && opts.none { num(it) == iv }) return r(0.0, "wrong", "Giá trị mỗi biểu tượng chưa phù hợp.")
        var ok = 0
        vals.forEachIndexed { j, v -> val c = num(cnt.getOrNull(j)); if (c != null && iv * c == num(v)) ok++ }
        return r(ok.toDouble() / n, status(ok, n), if (ok == n) "Biểu đồ tranh đúng." else "Đúng $ok/$n hàng.")
    }

    private fun experiment(rule: JsonObject, ans: JsonObject): GradeResult {
        val d = (ans["draws"] as? JsonArray)?.map { it.jsonPrimitive.content } ?: emptyList()
        val cols = rule["bag"]!!.jsonObject.keys.toList()
        val need = rule["draws"]!!.jsonPrimitive.int
        if (d.size != need) return r(0.0, "incomplete", "Em cần lấy đủ $need lần.")
        val c = cols.associateWith { k -> d.count { it == k } }
        var parts = 0; var tot = 0
        fun strSet(k: String): Set<String> = when (val e = ans[k]) {
            is JsonArray -> e.map { it.jsonPrimitive.content }.toSet()
            is JsonPrimitive -> if (e is JsonNull) emptySet() else setOf(e.content)
            else -> emptySet()
        }
        for (task in rule["tasks"]!!.jsonArray.map { it.jsonPrimitive.content }) {
            tot++
            val ok = when (task) {
                "table" -> { val t = ans["table"] as? JsonObject; cols.all { k -> num(t?.get(k)) == Rational.of(c[k]!!.toLong()) } }
                "chart" -> { val ch = (ans["chart"] as? JsonArray) ?: JsonArray(emptyList()); ch.map { num(it) } == cols.map { Rational.of(c[it]!!.toLong()) } }
                "mostLeast" -> {
                    val mx = c.values.max(); val mn = c.values.min()
                    strSet("most") == cols.filter { c[it] == mx }.toSet() && strSet("least") == cols.filter { c[it] == mn }.toSet()
                }
                "prob" -> { val p = ans["prob"] as? JsonObject; cols.all { k -> num(p?.get(k)) == Rational.of(c[k]!!.toLong(), d.size.toLong()) } }
                else -> false
            }
            if (ok) parts++
        }
        return r(parts.toDouble() / tot, status(parts, tot), if (parts == tot) "Đúng tất cả." else "Đúng $parts/$tot phần.")
    }

    // ---------------- Hình học ----------------
    private const val EPS = 0.15
    private data class P(val x: Double, val y: Double)
    private data class Obj(val type: String, val name: String?, val p: P, val q: P)
    private fun sub(a: P, b: P) = P(a.x - b.x, a.y - b.y)
    private fun cr(a: P, b: P) = a.x * b.y - a.y * b.x
    private fun d(a: P, b: P) = hypot(a.x - b.x, a.y - b.y)
    private fun distLine(p: P, a: P, b: P) = abs(cr(sub(b, a), sub(p, a))) / max(d(a, b), 1e-9)
    private fun onObj(p: P, o: Obj): Boolean {
        val a = o.p; val b = o.q
        if (distLine(p, a, b) > EPS) return false
        val L = d(a, b); val t = ((p.x - a.x) * (b.x - a.x) + (p.y - a.y) * (b.y - a.y)) / max(L * L, 1e-9)
        return when (o.type) { "ray" -> t * L >= -EPS; "segment" -> t * L >= -EPS && t * L <= L + EPS; else -> true }
    }
    private fun pt(e: JsonElement): P { val a = e.jsonArray; return P(a[0].jsonPrimitive.double, a[1].jsonPrimitive.double) }
    private fun inter(a: P, b: P, c: P, e: P): P? {
        val rr = sub(b, a); val s = sub(e, c); val den = cr(rr, s)
        if (abs(den) < 1e-9) return null
        val t = cr(sub(c, a), s) / den; return P(a.x + t * rr.x, a.y + t * rr.y)
    }
    private fun rows(pts: List<P>, k: Int): Int {
        val lines = mutableSetOf<Set<Int>>()
        for (i in pts.indices) for (j in i + 1 until pts.size) {
            val on = pts.indices.filter { m -> distLine(pts[m], pts[i], pts[j]) < EPS }.toSet()
            if (on.size >= k) lines += on
        }
        return lines.size
    }

    private fun check(c: JsonObject, pts: Map<String, P>, objs: List<Obj>): Boolean {
        fun s(k: String) = c[k]!!.jsonPrimitive.content
        fun list(k: String) = c[k]!!.jsonArray.map { it.jsonPrimitive.content }
        fun named(n: String) = objs.filter { it.name == n }
        fun P_(n: String) = pts[n] ?: throw NoSuchElementException(n)
        return try {
            when (val t = s("type")) {
                "on" -> named(s("line")).any { onObj(P_(s("point")), it) }
                "not_on" -> named(s("line")).isNotEmpty() && named(s("line")).none { onObj(P_(s("point")), it) }
                "distinct_lines" -> {
                    val L = list("lines").map { named(it).first() }
                    L.indices.all { i -> (i + 1 until L.size).all { j -> val x = L[i]; val y = L[j]; !(distLine(x.p, y.p, y.q) < EPS && distLine(x.q, y.p, y.q) < EPS) } }
                }
                "collinear" -> { val ps = list("points").map { P_(it) }; d(ps[0], ps[1]) > EPS && ps.drop(2).all { distLine(it, ps[0], ps[1]) < EPS } }
                "not_collinear" -> { val ps = list("points").map { P_(it) }; distLine(ps[2], ps[0], ps[1]) >= EPS }
                "line_through" -> { val ps = list("points").map { P_(it) }; objs.any { it.type == "line" && onObj(ps[0], it) && onObj(ps[1], it) } }
                "intersection" -> {
                    val of = c["of"]!!.jsonArray.map { pr -> pr.jsonArray.map { P_(it.jsonPrimitive.content) } }
                    val X = inter(of[0][0], of[0][1], of[1][0], of[1][1]); X != null && d(X, P_(s("point"))) < EPS
                }
                "length" -> { val ps = list("points").map { P_(it) }; abs(d(ps[0], ps[1]) - c["value"]!!.jsonPrimitive.double) <= (c["tol"]?.jsonPrimitive?.double ?: 0.1) }
                "midpoint" -> { val (a, b) = list("of").map { P_(it) }; d(P_(s("point")), P((a.x + b.x) / 2, (a.y + b.y) / 2)) < EPS }
                "on_ray_beyond" -> {
                    val (a, b) = list("ray").map { P_(it) }; val x = P_(s("point"))
                    distLine(x, a, b) < EPS && ((x.x - a.x) * (b.x - a.x) + (x.y - a.y) * (b.y - a.y)) > 0 && d(x, a) > EPS && d(x, b) > EPS
                }
                "angle" -> {
                    val rs = list("rays"); val r1 = named(rs[0]).first(); val r2 = named(rs[1]).first()
                    if (d(r1.p, r2.p) > EPS || r1.type != "ray" || r2.type != "ray") false else {
                        val u = sub(r1.q, r1.p); val v = sub(r2.q, r2.p)
                        val ang = Math.toDegrees(acos(max(-1.0, min(1.0, (u.x * v.x + u.y * v.y) / (hypot(u.x, u.y) * hypot(v.x, v.y))))))
                        abs(ang - c["deg"]!!.jsonPrimitive.double) <= (c["tol"]?.jsonPrimitive?.double ?: 2.0)
                    }
                }
                "opposite_ray" -> {
                    val rr = named(s("ray")).first(); val o = named(s("of")).first()
                    val u = sub(rr.q, rr.p); val v = sub(o.q, o.p)
                    rr.type == "ray" && d(rr.p, o.p) < EPS && abs(cr(u, v)) / (hypot(u.x, u.y) * hypot(v.x, v.y)) < 0.02 && u.x * v.x + u.y * v.y < 0
                }
                "point_count" -> pts.size == c["value"]!!.jsonPrimitive.int
                "rows_of_k" -> rows(pts.values.toList(), c["k"]!!.jsonPrimitive.int) >= c["rows"]!!.jsonPrimitive.int
                else -> error("Điều kiện hình học chưa hỗ trợ: $t")
            }
        } catch (e: NoSuchElementException) { false } catch (e: IndexOutOfBoundsException) { false } catch (e: IllegalArgumentException) { false } catch (e: ArithmeticException) { false }
    }

    private fun geo(rule: JsonObject, ans: JsonObject): GradeResult {
        val pts = (ans["points"] as? JsonObject)?.mapValues { pt(it.value) } ?: emptyMap()
        val objs = (ans["objects"] as? JsonArray)?.map { e ->
            val o = e.jsonObject
            Obj(o["type"]!!.jsonPrimitive.content, o["name"]?.let { if (it is JsonNull) null else it.jsonPrimitive.content }, pt(o["p"]!!), pt(o["q"]!!))
        } ?: emptyList()
        val checks = rule["checks"]!!.jsonArray.map { it.jsonObject }
        val res = checks.map { check(it, pts, objs) }
        val ok = res.count { it }; val n = res.size
        val miss = checks.zip(res).filter { !it.second }.mapNotNull { it.first["say"]?.jsonPrimitive?.content }
        return r(ok.toDouble() / n, status(ok, n), if (ok == n) "Hình vẽ đúng." else "Chưa đúng: " + miss.take(3).joinToString("; "))
    }
}
