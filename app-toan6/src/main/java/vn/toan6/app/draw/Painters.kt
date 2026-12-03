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

// ---------------------------------------------------------------- Bảng vẽ hình học
data class GP(val x: Double, val y: Double)
data class GObj(val type: String, val name: String, val p: GP, val q: GP, val given: Boolean = false)

object GeoPainter {
    const val EPS = 0.15
    fun d(a: GP, b: GP) = hypot(a.x - b.x, a.y - b.y)
    /** Đoạn hiển thị của đường/tia trong khung [0, cols] × [0, rows] (đơn vị ô). */
    fun visible(o: GObj, cols: Int, rows: Int): Pair<GP, GP> {
        if (o.type == "segment") return o.p to o.q
        val dx = o.q.x - o.p.x; val dy = o.q.y - o.p.y
        var t0 = if (o.type == "ray") 0.0 else -1e9; var t1 = 1e9
        fun clip(p: Double, q: Double) { // p*t <= q
            if (abs(p) < 1e-12) return
            val r = q / p
            if (p < 0) t0 = max(t0, r) else t1 = min(t1, r)
        }
        clip(-dx, o.p.x); clip(dx, cols - o.p.x); clip(-dy, o.p.y); clip(dy, rows - o.p.y)
        if (t0 > t1) return o.p to o.q
        return GP(o.p.x + t0 * dx, o.p.y + t0 * dy) to GP(o.p.x + t1 * dx, o.p.y + t1 * dy)
    }

    fun draw(c: Canvas, cv: GeoCanvas, w: Float, u: Float, points: Map<String, GP>, givenPoints: Set<String>, objects: List<GObj>,
             preview: GObj? = null, showLengths: Boolean = false, showAngles: Boolean = false, tf: Typeface? = null, highlight: String? = null) {
        val cell = w / cv.cols; val h = cell * cv.rows
        c.drawRect(0f, 0f, w, h, Paint().apply { color = Color.WHITE })
        val grid = Paint().apply { color = Palette.GRID; strokeWidth = max(1f, u * 0.7f) }
        for (i in 0..cv.cols) c.drawLine(i * cell, 0f, i * cell, h, grid)
        for (j in 0..cv.rows) c.drawLine(0f, j * cell, w, j * cell, grid)
        fun X(p: GP) = (p.x * cell).toFloat()
        fun Y(p: GP) = (p.y * cell).toFloat()
        val nameP = tp(u * 12f, Palette.INK, tf, true)
        (objects + listOfNotNull(preview)).forEach { o ->
            val (a, b) = visible(o, cv.cols, cv.rows)
            val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = when { o === preview -> Palette.CORAL; o.given -> Palette.TEAL_DEEP; o.name == highlight -> Palette.CORAL; else -> Palette.PEN }
                strokeWidth = u * 1.8f; strokeCap = Paint.Cap.ROUND
            }
            c.drawLine(X(a), Y(a), X(b), Y(b), pen)
            if (o !== preview && o.name.isNotEmpty() && o.type != "segment") {
                // tên đặt gần đầu nhìn thấy của đường/tia, phía q
                val ex = X(b) + (X(a) - X(b)).sign * u * 14f; val ey = Y(b) + (Y(a) - Y(b)).sign * u * 14f
                c.drawText(o.name, ex.coerceIn(u * 2f, w - u * 22f), (ey - u * 4f).coerceIn(u * 12f, h - u * 2f), tp(u * 11.5f, pen.color, tf, true))
            }
            if (showLengths && o.type == "segment") {
                val len = d(o.p, o.q)
                val s = String.format("%.1f cm", len).replace('.', ',')
                val mx = (X(o.p) + X(o.q)) / 2; val my = (Y(o.p) + Y(o.q)) / 2
                val tpp = tp(u * 10f, Palette.CORAL, tf, true)
                c.drawText(s, mx + u * 4f, my - u * 5f, tpp)
            }
        }
        if (showAngles) {
            val rays = objects.filter { it.type == "ray" } + listOfNotNull(preview?.takeIf { it.type == "ray" })
            for (i in rays.indices) for (j in i + 1 until rays.size) {
                val r1 = rays[i]; val r2 = rays[j]
                if (d(r1.p, r2.p) > EPS) continue
                val a1 = atan2(r1.q.y - r1.p.y, r1.q.x - r1.p.x); val a2 = atan2(r2.q.y - r2.p.y, r2.q.x - r2.p.x)
                var diff = Math.toDegrees(a2 - a1); while (diff < 0) diff += 360.0
                val start = if (diff <= 180) a1 else a2; val sweep = if (diff <= 180) diff else 360 - diff
                if (sweep < 1 || sweep > 179) continue
                val rad = cell * 0.9f
                val o = GP(r1.p.x, r1.p.y)
                val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.CORAL; style = Paint.Style.STROKE; strokeWidth = u * 1.2f }
                c.drawArc(RectF(X(o) - rad, Y(o) - rad, X(o) + rad, Y(o) + rad), Math.toDegrees(start).toFloat(), sweep.toFloat(), false, arc)
                val mid = start + Math.toRadians(sweep / 2)
                val txt = "${sweep.roundToInt()}°"
                c.drawText(txt, X(o) + (cos(mid) * rad * 1.6f).toFloat() - u * 8f, Y(o) + (sin(mid) * rad * 1.6f).toFloat() + u * 4f, tp(u * 10f, Palette.CORAL, tf, true))
            }
        }
        points.forEach { (n, p) ->
            val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (n in givenPoints) Palette.TEAL_DEEP else Palette.CORAL }
            c.drawCircle(X(p), Y(p), u * 3.6f, dot)
            val tx = (X(p) + u * 5f).coerceAtMost(w - u * 12f); val ty = (Y(p) - u * 5f).coerceAtLeast(u * 12f)
            c.drawText(n, tx, ty, nameP.apply { color = if (n == highlight) Palette.CORAL else Palette.INK })
        }
    }
}
