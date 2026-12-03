package vn.toan6.app.draw

import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import vn.toan6.core.content.GeoCanvas
import vn.toan6.core.content.InputSpec
import kotlin.math.*

/**
 * Vẽ bằng android.graphics.Canvas để dùng chung cho màn hình (Compose, qua nativeCanvas) và báo cáo PDF.
 * u: kích thước một đơn vị (1 dp trên màn hình, khoảng 0,75 điểm trong PDF).
 */
object Palette {
    const val TEAL = 0xFF2FB5B0.toInt(); const val TEAL_DEEP = 0xFF13706B.toInt(); const val TEAL_SOFT = 0xFFD4F1EC.toInt()
    const val CORAL = 0xFFFF6B6B.toInt(); const val INK = 0xFF103F43.toInt(); const val INK_SOFT = 0xFF5E7C7E.toInt()
    const val LINE = 0xFFDDEEEA.toInt(); const val GRID = 0xFFE3F1EE.toInt(); const val PEN = 0xFF173E8C.toInt()
    fun ball(name: String): Int = when (name.lowercase()) {
        "xanh" -> 0xFF3B82F6.toInt(); "vàng" -> 0xFFFFC233.toInt(); "đỏ" -> 0xFFE5484D.toInt(); "trắng" -> 0xFFE8EEF0.toInt()
        "đen" -> 0xFF333333.toInt(); "tím" -> 0xFF8B5CF6.toInt(); "hồng" -> 0xFFF472B6.toInt(); "cam" -> 0xFFFF8A3D.toInt()
        else -> 0xFF9AA5A8.toInt()
    }
}

private fun tp(size: Float, color: Int, tf: Typeface?, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    textSize = size; this.color = color; typeface = tf ?: Typeface.DEFAULT; if (bold && tf == null) typeface = Typeface.DEFAULT_BOLD
}

private fun centered(c: Canvas, s: String, cx: Float, top: Float, width: Float, p: TextPaint, maxLines: Int = 2) {
    val lay = StaticLayout.Builder.obtain(s, 0, s.length, p, max(1, width.toInt())).setAlignment(Layout.Alignment.ALIGN_CENTER)
        .setMaxLines(maxLines).setEllipsize(android.text.TextUtils.TruncateAt.END).setIncludePad(false).build()
    c.save(); c.translate(cx - width / 2, top); lay.draw(c); c.restore()
}

/** 5.0 -> "5", 2.5 -> "2,5" */
fun numText(v: Double): String = if (abs(v - v.roundToLong()) < 1e-9) v.roundToLong().toString() else String.format(java.util.Locale.US, "%.2f", v).trimEnd('0').trimEnd('.').replace('.', ',')

// ---------------------------------------------------------------- Biểu đồ cột
object BarPainter {
    class Geo(val left: Float, val top: Float, val right: Float, val bottom: Float, val nCat: Int, val nSer: Int, val max: Double) {
        val pw get() = right - left; val ph get() = bottom - top
        val gw get() = pw / nCat
        val bw get() = gw * 0.62f / nSer
        fun barLeft(cat: Int, ser: Int) = left + gw * cat + gw * 0.19f + bw * ser
        fun yOf(v: Double) = bottom - ph * (v / max).toFloat()
        fun valueAt(y: Float): Double = ((bottom - y) / ph).toDouble() * max
    }
    fun geo(spec: InputSpec, w: Float, h: Float, u: Float): Geo {
        val nSer = spec.series?.size ?: 1
        val top = u * (if (spec.title != null) 26f else 10f) + (if (nSer > 1) u * 18f else 0f) + u * 14f
        return Geo(u * 34f, top, w - u * 10f, h - u * 44f, spec.categories!!.size, nSer, spec.axis!!.max)
    }
    /** Ô (dãy, cột) gần vị trí chạm nhất. */
    fun hit(g: Geo, x: Float): Pair<Int, Int> {
        val cat = ((x - g.left) / g.gw).toInt().coerceIn(0, g.nCat - 1)
        val within = x - (g.left + g.gw * cat + g.gw * 0.19f)
        val ser = (within / g.bw).toInt().coerceIn(0, g.nSer - 1)
        return ser to cat
    }
    fun draw(c: Canvas, spec: InputSpec, w: Float, h: Float, u: Float, values: List<List<Double?>>, tf: Typeface? = null, selected: Pair<Int, Int>? = null) {
        val g = geo(spec, w, h, u); val ax = spec.axis!!
        val bg = Paint().apply { color = Color.WHITE }; c.drawRect(0f, 0f, w, h, bg)
        var y0 = u * 4f
        spec.title?.let { centered(c, it, w / 2, y0, w - u * 16f, tp(u * 12.5f, Palette.INK, tf, true), 1); y0 += u * 20f }
        val names = spec.series ?: listOf("")
        if (names.size > 1) {
            var lx = u * 40f
            names.forEachIndexed { i, n ->
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (i == 0) Palette.TEAL else Palette.CORAL }
                c.drawRoundRect(RectF(lx, y0 + u * 2f, lx + u * 12f, y0 + u * 12f), u * 2f, u * 2f, p)
                val t = tp(u * 10.5f, Palette.INK, tf); c.drawText(n, lx + u * 16f, y0 + u * 11f, t); lx += u * 26f + t.measureText(n)
            }
        }
        spec.yLabel?.let { c.drawText(it, u * 4f, g.top - u * 6f, tp(u * 10f, Palette.INK_SOFT, tf)) }
        val grid = Paint().apply { color = Palette.GRID; strokeWidth = max(1f, u * 0.8f) }
        val lab = tp(u * 9.5f, Palette.INK_SOFT, tf).apply { textAlign = Paint.Align.RIGHT }
        var k = 0; val st = if (ax.step > 0) ax.step else 1.0
        while (k * st <= ax.max + 1e-9) { val v = k * st; val y = g.yOf(v); c.drawLine(g.left, y, g.right, y, grid); c.drawText(numText(v), g.left - u * 4f, y + u * 3.5f, lab); k++ }
        val axisP = Paint().apply { color = Palette.INK; strokeWidth = max(1f, u * 1.2f) }
        c.drawLine(g.left, g.top - u * 4f, g.left, g.bottom, axisP); c.drawLine(g.left, g.bottom, g.right, g.bottom, axisP)
        val catP = tp(u * 9.5f, Palette.INK, tf)
        spec.categories!!.forEachIndexed { i, cat -> centered(c, cat, g.left + g.gw * (i + 0.5f), g.bottom + u * 4f, g.gw - u * 2f, catP) }
        spec.xLabel?.let { c.drawText(it, g.right - tp(u * 10f, Palette.INK_SOFT, tf).measureText(it), h - u * 3f, tp(u * 10f, Palette.INK_SOFT, tf)) }
        val vp = tp(u * 10f, Palette.INK, tf, true).apply { textAlign = Paint.Align.CENTER }
        for (s in 0 until g.nSer) for (k in 0 until g.nCat) {
            val value = values.getOrNull(s)?.getOrNull(k)
            val x = g.barLeft(k, s)
            val sel = selected == (s to k)
            if (value == null) {
                val ph = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (sel) Palette.CORAL else Palette.LINE; style = Paint.Style.STROKE; strokeWidth = u * 1.2f
                    pathEffect = DashPathEffect(floatArrayOf(u * 3f, u * 3f), 0f) }
                c.drawRect(x, g.bottom - u * 14f, x + g.bw - u * 1.5f, g.bottom, ph)
                continue
            }
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (s == 0) Palette.TEAL else Palette.CORAL }
            val y = g.yOf(value)
            c.drawRoundRect(RectF(x, y, x + g.bw - u * 1.5f, g.bottom), u * 2.5f, u * 2.5f, p)
            if (sel) c.drawRect(x - u, y - u, x + g.bw - u * 0.5f, g.bottom, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.INK; style = Paint.Style.STROKE; strokeWidth = u * 1.5f })
            c.drawText(numText(value), x + (g.bw - u * 1.5f) / 2, y - u * 3f, vp)
        }
    }
}

// ---------------------------------------------------------------- Biểu đồ tranh
object PictoPainter {
    /** Biểu tượng học sinh đơn giản (đầu tròn + thân). */
    fun icon(c: Canvas, x: Float, y: Float, s: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        c.drawCircle(x + s / 2, y + s * 0.27f, s * 0.22f, p)
        c.drawRoundRect(RectF(x + s * 0.18f, y + s * 0.52f, x + s * 0.82f, y + s), s * 0.25f, s * 0.25f, p)
    }
    fun row(c: Canvas, n: Int, x: Float, y: Float, w: Float, s: Float, color: Int = Palette.TEAL) {
        if (n <= 0) return
        val step = min(s * 1.12f, w / n)
        val size = min(s, step * 0.95f)
        for (i in 0 until n) icon(c, x + i * step, y + (s - size) / 2, size, color)
    }
    fun draw(c: Canvas, categories: List<String>, counts: List<Int>, iconValue: Int?, w: Float, u: Float, tf: Typeface? = null): Float {
        val rowH = u * 22f; val labW = u * 70f
        val t = tp(u * 10f, Palette.INK, tf)
        categories.forEachIndexed { i, cat ->
            val y = i * rowH
            c.drawLine(0f, y + rowH, w, y + rowH, Paint().apply { color = Palette.LINE; strokeWidth = u * 0.6f })
            c.drawText(cat, 0f, y + rowH * 0.68f, t)
            row(c, counts.getOrElse(i) { 0 }, labW, y + u * 3f, w - labW, u * 16f)
        }
        val y = categories.size * rowH + u * 14f
        icon(c, 0f, y - u * 11f, u * 13f, Palette.TEAL)
        c.drawText("= ${iconValue ?: "?"} học sinh", u * 18f, y, t)
        return y + u * 6f
    }
    fun height(n: Int, u: Float) = n * u * 22f + u * 20f
}

