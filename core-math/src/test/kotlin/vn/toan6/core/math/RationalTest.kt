package vn.toan6.core.math

import kotlin.test.*

class RationalTest {
    @Test fun arithmetic() {
        assertEquals(Rational.of(37, 32), Rational.parse("3/4") + Rational.parse("1/2") + Rational.parse("-3/32"))
        assertEquals(Rational.of(-59, 56), Rational.parse("-5/7") - Rational.parse("3/8") + Rational.parse("1/28"))
        assertEquals(Rational.of(54, 49), Rational.parse("-12/7") / Rational.parse("-14/9"))
        assertEquals(Rational.of(8, 9), Rational.parse("-8/-9"))
    }
    @Test fun parsing() {
        assertEquals(Rational.of(115, 8), AnswerParser.parse("14 3/8").value)
        assertEquals(Rational.of(-37, 4).let { it }, AnswerParser.parse("-9 1/4").value)
        assertEquals(Rational.of(13800000), AnswerParser.parse("13 800 000").value)
        assertEquals(Rational.of(5, 2), AnswerParser.parse("2,5").value)
        assertEquals(Rational.of(-2, 5), AnswerParser.parse("2/(-5)").value)
        assertNull(AnswerParser.tryParse("3/0"))
        assertNull(AnswerParser.tryParse("abc"))
    }
    @Test fun simplified() {
        assertTrue(AnswerParser.isSimplified(AnswerParser.parse("7/3")))
        assertFalse(AnswerParser.isSimplified(AnswerParser.parse("14/6")))
        assertFalse(AnswerParser.isSimplified(AnswerParser.parse("5/5")))
    }
}
