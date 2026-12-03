package vn.toan6.core.math

import java.math.BigDecimal
import java.math.BigInteger

enum class NumberForm { FRACTION, MIXED, NUMBER }

data class ParsedNumber(val value: Rational, val form: NumberForm, val rawNum: BigInteger? = null, val rawDen: BigInteger? = null)

/** Đọc đáp án học sinh nhập: phân số "a/b", hỗn số "w n/d", số nguyên/thập phân (dấu phẩy hoặc chấm, có thể có dấu cách hàng nghìn). */
object AnswerParser {
    private val mixed = Regex("""(-?\d+)\s+(\d+)/(\d+)""")
    private val frac = Regex("""\(?(-?\d+)\)?/\(?(-?\d+)\)?""")
    private val number = Regex("""-?\d+([.,]\d+)?""")

    fun parse(input: String): ParsedNumber {
        val s = input.trim().replace('−', '-').replace(' ', ' ')
        mixed.matchEntire(s)?.let { m ->
            val (w, n, d) = m.destructured
            val whole = Rational.of(BigInteger(w), BigInteger.ONE)
            val part = Rational.of(BigInteger(n), BigInteger(d))
            val v = if (w.startsWith("-")) whole - part else whole + part
            return ParsedNumber(v, NumberForm.MIXED, BigInteger(n), BigInteger(d))
        }
        val s2 = s.replace(" ", "")
        frac.matchEntire(s2)?.let { m ->
            val (n, d) = m.destructured
            val dd = BigInteger(d)
            if (dd.signum() == 0) throw IllegalArgumentException("Mẫu số bằng 0")
            return ParsedNumber(Rational.of(BigInteger(n), dd), NumberForm.FRACTION, BigInteger(n), dd)
        }
        if (number.matches(s2)) {
            val bd = BigDecimal(s2.replace(',', '.'))
            val v = if (bd.scale() <= 0) Rational.of(bd.toBigIntegerExact(), BigInteger.ONE)
                    else Rational.of(bd.unscaledValue(), BigInteger.TEN.pow(bd.scale()))
            return ParsedNumber(v, NumberForm.NUMBER)
        }
        throw IllegalArgumentException("Không đọc được: $input")
    }

    fun tryParse(input: String): ParsedNumber? = try { parse(input) } catch (e: Exception) { null }

    /** Phân số tối giản: ƯCLN(|tử|,|mẫu|) = 1 và mẫu khác ±1. Hỗn số: phần phân số tối giản và nhỏ hơn 1. */
    fun isSimplified(p: ParsedNumber): Boolean = when (p.form) {
        NumberForm.FRACTION -> p.rawNum!!.abs().gcd(p.rawDen!!.abs()) == BigInteger.ONE && p.rawDen.abs() != BigInteger.ONE
        NumberForm.MIXED -> p.rawNum!!.gcd(p.rawDen!!) == BigInteger.ONE && p.rawNum < p.rawDen
        NumberForm.NUMBER -> true
    }
}
