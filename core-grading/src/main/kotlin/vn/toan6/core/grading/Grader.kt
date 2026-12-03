package vn.toan6.core.grading

import kotlinx.serialization.json.*
import vn.toan6.core.math.AnswerParser
import vn.toan6.core.math.NumberForm
import vn.toan6.core.math.Rational
import java.math.BigDecimal
import java.math.BigInteger

/** Kết quả chấm một câu. score trong [0, 1]. */
data class GradeResult(val score: Double, val code: String, val feedback: String) {
    val isCorrect get() = score >= 0.999
}

/**
 * Bộ chấm xác định (không dùng AI). Quy tắc lấy từ grading-rules của Content Package.
 * Bài làm có dạng JSON giống test case: {"value","unit"} | {"values":[..]} | {"values":{k:v}} | {"cells":{}} | {"parts":{}}.
 */
object Grader {
    private fun r(score: Double, code: String, msg: String) = GradeResult(Math.round(score * 10000) / 10000.0, code, msg)
    private fun JsonObject.str(k: String) = this[k]?.let { if (it is JsonNull) null else it.jsonPrimitive.content }
    private fun JsonObject.bool(k: String) = this[k]?.jsonPrimitive?.booleanOrNull ?: false
    private fun prim(e: JsonElement) = e.jsonPrimitive.content
    private fun num(s: String) = AnswerParser.parse(s).value
    private fun exactRational(s: String): Rational {
        val bd = BigDecimal(s)
        return if (bd.scale() <= 0) Rational.of(bd.toBigIntegerExact(), BigInteger.ONE)
               else Rational.of(bd.unscaledValue(), BigInteger.TEN.pow(bd.scale()))
    }

    private fun gradeValue(expected: String, answer: String?, requireSimplified: Boolean, requireForm: String? = null): GradeResult {
        val p = answer?.let { AnswerParser.tryParse(it) } ?: return r(0.0, "unreadable", "Chưa đọc được đáp án, em kiểm tra lại cách viết.")
        val target = num(expected)
        if (requireForm != null) {
            val form = if (requireForm == "mixed") NumberForm.MIXED else NumberForm.FRACTION
            val okInt = requireForm == "fraction" && p.form == NumberForm.NUMBER && target.isInteger
            if (p.form != form && !okInt) return r(0.0, "wrong_form", "Đề yêu cầu viết dưới dạng " + (if (requireForm == "mixed") "hỗn số" else "phân số") + ".")
        }
        if (p.value != target) {
            return if (p.value == -target) r(0.0, "sign", "Sai dấu.") else r(0.0, "wrong", "Chưa đúng.")
        }
        if (requireSimplified && p.form != NumberForm.NUMBER && !AnswerParser.isSimplified(p))
            return r(0.5, "not_simplified", "Đúng giá trị nhưng cần rút gọn về phân số tối giản.")
        return r(1.0, "correct", "Đúng.")
    }

    private fun withUnit(rule: JsonObject, res: GradeResult, unit: String?): GradeResult {
        val ru = rule.str("unit") ?: return res
        if (res.score == 0.0 || rule.bool("unitOptional")) return res
        if (unit.isNullOrEmpty()) return r(res.score * 0.75, "missing_unit", "Kết quả đúng nhưng thiếu đơn vị ($ru).")
        if (unit != ru) return r(0.0, "wrong_unit", "Sai đơn vị.")
        return res
    }

    fun grade(rule: JsonObject, answer: JsonObject): GradeResult {
        val kind = rule.str("kind")!!
        val reqS = rule.bool("requireSimplified")
        return when (kind) {
            "fraction", "mixed" -> withUnit(rule, gradeValue(rule.str("value")!!, answer.str("value"), reqS, rule.str("requireForm")), answer.str("unit"))
            "number" -> {
                val raw = answer.str("value")?.replace(" ", "")
                var unit = answer.str("unit")
                var v = raw?.let { AnswerParser.tryParse(it)?.value } ?: return r(0.0, "unreadable", "Chưa đọc được đáp án.")
                val acc = rule["acceptUnits"]?.jsonObject
                if (unit != null && unit != rule.str("unit") && acc != null && acc.containsKey(unit)) {
                    v = v * exactRational(prim(acc[unit]!!)); unit = rule.str("unit")
                }
                val approx = rule["approx"]?.jsonObject?.get("accept")?.jsonArray?.map { num(prim(it)) } ?: emptyList()
                val ok = v == num(rule.str("value")!!) || approx.any { it == v }
                withUnit(rule, if (ok) r(1.0, "correct", "Đúng.") else r(0.0, "wrong", "Chưa đúng."), unit)
            }
            "fraction_list" -> gradeList(rule, answer, reqS)
            "ordering" -> {
                val got = answer["values"]!!.jsonArray.map { AnswerParser.tryParse(prim(it))?.value ?: return r(0.0, "unreadable", "Chưa đọc được đáp án.") }
                val exp = rule["values"]!!.jsonArray.map { num(prim(it)) }
                if (got == exp) r(1.0, "correct", "Đúng thứ tự.") else r(0.0, "wrong", "Sai thứ tự.")
            }
            "named_numbers" -> {
                val exp = rule["values"]!!.jsonObject; val vals = answer["values"]?.jsonObject ?: JsonObject(emptyMap())
                var sc = 0
                for ((k, e) in exp) {
                    val a = vals[k]?.let { prim(it) } ?: continue
                    val v = AnswerParser.tryParse(a)?.value ?: continue
                    if (v == num(prim(e))) sc++
                }
                val n = exp.size
                withUnit(rule, r(sc.toDouble() / n, if (sc == n) "correct" else if (sc > 0) "partial" else "wrong",
                    if (sc == n) "Đúng." else "Đúng $sc/$n ý."), answer.str("unit"))
            }
            "number_set" -> {
                val got = answer["values"]!!.jsonArray.mapNotNull { prim(it).trim().toIntOrNull() }.toSet()
                val want = rule["values"]!!.jsonArray.map { prim(it).toInt() }.toSet()
                if (got == want) r(1.0, "correct", "Đúng và đủ.") else {
                    val hit = (got intersect want).size; val extra = (got - want).size
                    r(maxOf(0, hit - extra).toDouble() / want.size, "partial", "Đúng $hit/${want.size}" + if (extra > 0) " và có số không thỏa mãn." else ".")
                }
            }
            "compare" -> if (answer.str("value") == rule.str("value")) r(1.0, "correct", "Đúng.") else r(0.0, "wrong", "Chưa đúng.")
            "choice" -> if (answer.str("value") == prim(rule["values"]!!.jsonArray[0])) r(1.0, "correct", "Đúng.") else r(0.0, "wrong", "Chưa đúng.")
            "choice_set" -> {
                val got = answer["values"]!!.jsonArray.map { prim(it) }.toSet(); val want = rule["values"]!!.jsonArray.map { prim(it) }.toSet()
                if (got == want) r(1.0, "correct", "Đúng.") else {
                    val s = ((got intersect want).size - (got - want).size).toDouble() / want.size
                    r(maxOf(0.0, s), if (s > 0) "partial" else "wrong", "Chưa đủ hoặc có lựa chọn sai.")
                }
            }
            "table", "equation_list" -> gradeCells(rule, answer, kind)
            "multi_part" -> {
                val parts = rule["parts"]!!.jsonObject; val ap = answer["parts"]?.jsonObject ?: JsonObject(emptyMap())
                var tot = 0.0
                for ((k, pr) in parts) {
                    val pa = ap[k]?.jsonObject ?: continue
                    val prO = pr.jsonObject
                    tot += if (prO.str("kind") == "choice")
                        (if (pa["values"]!!.jsonArray.map { prim(it) }.toSet() == prO["values"]!!.jsonArray.map { prim(it) }.toSet()) 1.0 else 0.0)
                    else grade(prO, pa).score
                }
                val n = parts.size
                r(tot / n, if (tot == n.toDouble()) "correct" else if (tot > 0) "partial" else "wrong", if (tot == n.toDouble()) "Đúng." else "Đúng một phần.")
            }
            in InteractiveGrader.KINDS -> InteractiveGrader.grade(kind, rule, answer)
            else -> error("Loại đáp án chưa hỗ trợ: $kind")
        }
    }

    private fun gradeList(rule: JsonObject, answer: JsonObject, reqS: Boolean): GradeResult {
        val vals = answer["values"]?.jsonArray?.map { prim(it) } ?: emptyList()
        val exp = rule["values"]!!.jsonArray.map { prim(it) }
        if (rule.bool("sameDenominator")) {
            val digits = Regex("-?\\d+")
            val ps = vals.map { AnswerParser.tryParse(it)?.value ?: return r(0.0, "unreadable", "Chưa đọc được đáp án.") }
            val dens = vals.map { v -> digits.findAll(v.replace(" ", "")).map { it.value }.toList().getOrNull(1)?.toBigInteger()?.abs() ?: return r(0.0, "unreadable", "Chưa đọc được đáp án.") }
            if (vals.size != exp.size || ps.zip(exp).any { (p, e) -> p != num(e) }) return r(0.0, "wrong", "Chưa đúng giá trị.")
            if (dens.toSet().size != 1) return r(0.25, "not_common_den", "Các phân số đúng giá trị nhưng chưa cùng mẫu.")
            val lcd = exp[0].split("/")[1].toBigInteger().abs()
            if (dens[0] != lcd) return r(0.75, "not_lcd", "Đúng, nhưng nên dùng mẫu chung nhỏ nhất ($lcd).")
            return r(1.0, "correct", "Đúng.")
        }
        if (rule.bool("exactForm")) {
            val got = vals.map { it.replace(" ", "") }.filter { it.isNotEmpty() }.toMutableSet()
            val want = exp.toSet()
            if (rule.bool("allowIncludeGiven")) got.remove("18/39")
            if (got == want) return r(1.0, "correct", "Đúng và đủ.")
            val hit = (got intersect want).size; val extra = (got - want).size
            return r(maxOf(0, hit - extra).toDouble() / want.size, "partial", "Đúng $hit/${want.size} phân số" + if (extra > 0) " và có phân số sai." else ".")
        }
        val n = exp.size; var sc = 0.0; var correct = 0
        exp.forEachIndexed { i, e ->
            if (i < vals.size) { val g = gradeValue(e, vals[i], reqS); sc += g.score; if (g.code == "correct") correct++ }
        }
        return withUnit(rule, r(sc / n, if (sc == n.toDouble()) "correct" else "partial", if (sc == n.toDouble()) "Đúng." else "Đúng $correct/$n ý."), answer.str("unit"))
    }

    private fun gradeCells(rule: JsonObject, answer: JsonObject, kind: String): GradeResult {
        val cells: Map<String, String> = if (kind == "table") rule["cells"]!!.jsonObject.mapValues { prim(it.value) }
            else rule["lines"]!!.jsonObject.mapValues { (_, v) -> v.jsonArray.joinToString("|") { prim(it) } }
        val ac = answer["cells"]?.jsonObject ?: JsonObject(emptyMap())
        var sc = 0.0
        for ((k, e) in cells) {
            val a = ac[k]?.let { prim(it) } ?: continue
            if (kind == "equation_list") {
                val xs = a.split("|"); val ys = e.split("|")
                val ok = xs.size == ys.size && xs.zip(ys).all { (x, y) -> AnswerParser.tryParse(x)?.value == num(y) }
                if (ok) sc += 1.0
                continue
            }
            val g = gradeValue(e, a, false)
            val p = AnswerParser.tryParse(a)
            if (g.score == 1.0 && rule.bool("simplifyPenalty") && p != null && p.form == NumberForm.FRACTION && !AnswerParser.isSimplified(p) && !num(e).isInteger) sc += 0.5
            else sc += g.score
        }
        val n = cells.size
        val scTxt = if (sc == Math.floor(sc)) sc.toInt().toString() else sc.toString()
        return r(sc / n, if (sc == n.toDouble()) "correct" else if (sc > 0) "partial" else "wrong", if (sc == n.toDouble()) "Đúng tất cả." else "Đúng $scTxt/$n ô.")
    }
}
