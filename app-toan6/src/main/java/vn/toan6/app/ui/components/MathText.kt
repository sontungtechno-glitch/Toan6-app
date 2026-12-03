package vn.toan6.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em

/** Cây biểu thức cho tập con LaTeX dùng trong Content Package. */
sealed interface MNode
data class MText(val s: String) : MNode
data class MFrac(val num: List<MNode>, val den: List<MNode>) : MNode
data class MSup(val base: List<MNode>, val exp: List<MNode>) : MNode
/** Ký hiệu góc kiểu sách giáo khoa: dấu mũ trên tên góc (\\widehat{xOy}). */
data class MHat(val body: List<MNode>) : MNode

object MathParser {
    private val symbols = mapOf(
        "cdot" to "·", "times" to "×", "ne" to "≠", "neq" to "≠", "le" to "≤", "leq" to "≤", "ge" to "≥", "geq" to "≥",
        "approx" to "≈", "in" to "∈", "ldots" to "…", "dots" to "…", "quad" to "  ", "qquad" to "    ", "," to " ", " " to " ",
        ";" to " ", "{" to "{", "}" to "}", "%" to "%", "pm" to "±", "to" to "→", "Rightarrow" to "⇒", "mid" to "|",
        "circ" to "°", "notin" to "∉", "parallel" to "∥", "perp" to "⊥", "angle" to "∠", "cap" to "∩", "cup" to "∪",
        "subset" to "⊂", "div" to ":", "lt" to "<", "gt" to ">", "colon" to ":",
    )
    fun parse(src: String): List<MNode> {
        val s = src.replace("$", "")
        val p = P(s); return p.seq(stopAtBrace = false)
    }
    private class P(val s: String) {
        var i = 0
        fun seq(stopAtBrace: Boolean): List<MNode> {
            val out = mutableListOf<MNode>(); val buf = StringBuilder()
            fun flush() { if (buf.isNotEmpty()) { out += MText(buf.toString()); buf.clear() } }
            while (i < s.length) {
                val c = s[i]
                when {
                    c == '}' && stopAtBrace -> { i++; flush(); return out }
                    c == '{' -> { i++; flush(); out += seq(true) }
                    c == '\\' -> {
                        i++
                        val start = i
                        if (i < s.length && !s[i].isLetter()) { i++ } else while (i < s.length && s[i].isLetter()) i++
                        val cmd = s.substring(start, i)
                        when (cmd) {
                            "frac", "dfrac", "tfrac" -> { flush(); val n = arg(); val d = arg(); out += MFrac(n, d) }
                            "text", "mathrm", "textbf" -> { flush(); out += arg() }
                            "widehat", "hat" -> { flush(); out += MHat(arg()) }
                            "left", "right" -> {
                                while (i < s.length && s[i] == ' ') i++
                                if (i < s.length) {
                                    if (s[i] == '\\') {
                                        i++; val st = i
                                        if (i < s.length && !s[i].isLetter()) i++ else while (i < s.length && s[i].isLetter()) i++
                                        val name = s.substring(st, i); buf.append(symbols[name] ?: name)
                                    } else { if (s[i] != '.') buf.append(s[i]); i++ }
                                }
                            }
                            else -> buf.append(symbols[cmd] ?: cmd)
                        }
                    }
                    // 30^\circ, 30^{\circ}: dấu độ viết liền, không đặt thành số mũ
                    c == '^' && (s.startsWith("\\circ", i + 1) || s.startsWith("{\\circ}", i + 1)) -> {
                        i += if (s[i + 1] == '{') 8 else 6; buf.append('°')
                    }
                    c == '^' -> {
                        i++; flush()
                        val base = if (out.isNotEmpty() && out.last() is MText) {
                            val t = (out.removeAt(out.size - 1) as MText).s
                            val k = t.indexOfLast { it == ' ' } + 1
                            if (k > 0) out += MText(t.substring(0, k)); listOf(MText(t.substring(k)))
                        } else if (out.isNotEmpty()) listOf(out.removeAt(out.size - 1)) else emptyList()
                        out += MSup(base, arg())
                    }
                    c == '-' && ((i + 1 < s.length && (s[i + 1].isDigit() || s[i + 1] == '\\')) || (i > 0 && s[i - 1] == ' ' && i + 1 < s.length && s[i + 1] == ' ')) -> { buf.append('−'); i++ }
                    else -> { buf.append(c); i++ }
                }
            }
            flush(); return out
        }
        fun arg(): List<MNode> {
            while (i < s.length && s[i] == ' ') i++
            if (i >= s.length) return emptyList()
            if (s[i] == '\\') {
                // đối số là một lệnh (ví dụ ^\prime, \frac\pi 2): đọc trọn tên lệnh
                i++; val st = i
                if (i < s.length && !s[i].isLetter()) i++ else while (i < s.length && s[i].isLetter()) i++
                val cmd = s.substring(st, i)
                return listOf(MText(symbols[cmd] ?: cmd))
            }
            return if (s[i] == '{') { i++; seq(true) } else { val c = s[i]; i++; listOf(MText(c.toString())) }
        }
    }
}

/** Chuyển phân số viết dạng "a/b" (do học sinh hoặc dữ liệu) sang LaTeX để hiển thị đẹp. */
fun slashToLatex(s: String): String = Regex("""(-?\d+)\s*/\s*(-?\d+)""").replace(s) { m -> "\\frac{${m.groupValues[1]}}{${m.groupValues[2]}}" }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MathText(src: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.bodyLarge, bold: Boolean = false) {
    val paragraphs = remember(src) { src.split('\n').map { MathParser.parse(it) } }
    val st = if (bold) style.copy(fontWeight = FontWeight.SemiBold) else style
    Column(modifier) {
        paragraphs.forEach { nodes ->
            FlowRow(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                flowItems(nodes).forEach { n ->
                    Box(Modifier.align(Alignment.CenterVertically)) { MathInline(listOf(n), st) }
                }
            }
        }
    }
}

/** Tách văn bản thành từng từ để xuống dòng tự nhiên, giữ nguyên phân số. */
private fun flowItems(nodes: List<MNode>): List<MNode> {
    val out = mutableListOf<MNode>()
    for (n in nodes) {
        if (n is MText) {
            val parts = Regex("""\S+\s*|\s+""").findAll(n.s).map { it.value }.toList()
            parts.forEach { out += MText(it) }
        } else out += n
    }
    return out
}

@Composable
fun MathInline(nodes: List<MNode>, style: TextStyle) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        nodes.forEach { n ->
            when (n) {
                is MText -> Text(n.s.replace(" ", " "), style = style, softWrap = false)
                is MFrac -> {
                    val small = style.copy(fontSize = scale(style.fontSize, 0.9f), lineHeight = scale(style.fontSize, 1.05f))
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 2.dp).width(IntrinsicSize.Max)) {
                        MathInline(n.num, small)
                        Box(Modifier.padding(vertical = 1.dp).fillMaxWidth().widthIn(min = 12.dp).height(1.5.dp).background(LocalContentColor.current.copy(alpha = 0.9f)))
                        MathInline(n.den, small)
                    }
                }
                is MHat -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(IntrinsicSize.Max)) {
                    val color = LocalContentColor.current
                    Canvas(Modifier.fillMaxWidth().padding(horizontal = 3.dp).height(5.dp)) {
                        val w = size.width; val h = size.height
                        drawPath(Path().apply { moveTo(0f, h); lineTo(w / 2, 0f); lineTo(w, h) }, color, style = Stroke(width = 1.4.dp.toPx()))
                    }
                    MathInline(n.body, style)
                }
                is MSup -> Row {
                    MathInline(n.base, style)
                    Box(Modifier.align(Alignment.Top)) { MathInline(n.exp, style.copy(fontSize = scale(style.fontSize, 0.65f), lineHeight = scale(style.fontSize, 0.8f))) }
                }
            }
        }
    }
}

private fun scale(t: TextUnit, f: Float): TextUnit = if (t == TextUnit.Unspecified) (f).em else t * f
