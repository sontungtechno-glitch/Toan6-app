package vn.toan6.core.math

import java.math.BigInteger

/** Số hữu tỉ chính xác (tử/mẫu BigInteger, mẫu luôn dương, đã rút gọn). */
class Rational private constructor(val num: BigInteger, val den: BigInteger) : Comparable<Rational> {
    companion object {
        val ZERO = Rational(BigInteger.ZERO, BigInteger.ONE)
        val ONE = Rational(BigInteger.ONE, BigInteger.ONE)
        fun of(n: BigInteger, d: BigInteger): Rational {
            require(d.signum() != 0) { "Mẫu số bằng 0" }
            var a = n; var b = d
            if (b.signum() < 0) { a = a.negate(); b = b.negate() }
            val g = a.gcd(b)
            return if (g.signum() == 0) ZERO else Rational(a / g, b / g)
        }
        fun of(n: Long, d: Long = 1): Rational = of(BigInteger.valueOf(n), BigInteger.valueOf(d))
        /** "7/3", "-2/5", "14", "2,5", "2.51" */
        fun parse(s: String): Rational = AnswerParser.parse(s).value
    }
    operator fun plus(o: Rational) = of(num * o.den + o.num * den, den * o.den)
    operator fun minus(o: Rational) = of(num * o.den - o.num * den, den * o.den)
    operator fun times(o: Rational) = of(num * o.num, den * o.den)
    operator fun div(o: Rational) = of(num * o.den, den * o.num)
    operator fun unaryMinus() = Rational(num.negate(), den)
    val isInteger get() = den == BigInteger.ONE
    override fun compareTo(other: Rational) = (num * other.den).compareTo(other.num * den)
    override fun equals(other: Any?) = other is Rational && num == other.num && den == other.den
    override fun hashCode() = 31 * num.hashCode() + den.hashCode()
    override fun toString() = if (isInteger) "$num" else "$num/$den"
}
