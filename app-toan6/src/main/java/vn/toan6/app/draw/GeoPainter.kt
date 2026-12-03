package vn.toan6.app.draw

import android.graphics.*
import android.text.TextPaint
import vn.toan6.core.content.GeoCanvas
import kotlin.math.*

// ---------------------------------------------------------------- Bảng vẽ hình học
// Toạ độ theo ô lưới (1 ô = 1 cm), trục y hướng xuống, giống bộ chấm.
data class GP(val x: Double, val y: Double)
data class GObj(val type: String, val name: String, val p: GP, val q: GP, val given: Boolean = false)

/**
 * Thước đo góc ảo. c: tâm (đỉnh góc). base: hướng vạch 0° (radian, theo toạ độ màn hình).
 * side = -1: nửa thước nằm phía ngược chiều kim đồng hồ so với vạch 0 (nhìn trên màn hình), +1: phía còn lại.
 */
data class Protractor(val c: GP, val base: Double, val side: Int = -1) {
    /** Số đo (độ, 0..180) của hướng phi trên thước, hoặc null nếu hướng nằm ngoài nửa thước. */
    fun reading(phi: Double): Double? {
        var a = side * (phi - base)
        while (a <= -PI) a += 2 * PI
        while (a > PI) a -= 2 * PI
        val deg = Math.toDegrees(a)
        return if (deg >= -0.5 && deg <= 180.5) deg.coerceIn(0.0, 180.0) else null
    }
    fun dirOf(deg: Double) = base + side * Math.toRadians(deg)
}

/** Lớp phủ tạm thời trên bảng vẽ (không thuộc bài làm). */
data class GeoOverlay(
    val snap: GP? = null, val snapLabel: String? = null,
    val protractor: Protractor? = null, val angleReading: Int? = null,
    val ruler: Pair<GP, GP>? = null,
)

object GeoMath {
    const val EPS = 0.15
    fun d(a: GP, b: GP) = hypot(a.x - b.x, a.y - b.y)
    fun cross(ax: Double, ay: Double, bx: Double, by: Double) = ax * by - ay * bx
    fun distLine(p: GP, a: GP, b: GP): Double = abs(cross(b.x - a.x, b.y - a.y, p.x - a.x, p.y - a.y)) / max(d(a, b), 1e-9)
    /** Tham số t (theo độ dài) của hình chiếu p lên đường pq. */
    private fun along(p: GP, o: GObj): Double { val L = max(d(o.p, o.q), 1e-9); return ((p.x - o.p.x) * (o.q.x - o.p.x) + (p.y - o.p.y) * (o.q.y - o.p.y)) / L }
    /** Điểm p thuộc đường / tia / đoạn o (như bộ chấm). */
    fun onObj(p: GP, o: GObj, eps: Double = EPS): Boolean {
        if (distLine(p, o.p, o.q) > eps) return false
        val t = along(p, o)
        return when (o.type) { "ray" -> t >= -eps; "segment" -> t >= -eps && t <= d(o.p, o.q) + eps; else -> true }
    }
    fun project(p: GP, o: GObj): GP {
        val L = max(d(o.p, o.q), 1e-9); val t = along(p, o) / L
        return GP(o.p.x + t * (o.q.x - o.p.x), o.p.y + t * (o.q.y - o.p.y))
    }
    /** Giao điểm của hai hình (đường, tia, đoạn), nếu có và nằm trên cả hai. */
    fun intersect(a: GObj, b: GObj): GP? {
        val rx = a.q.x - a.p.x; val ry = a.q.y - a.p.y; val sx = b.q.x - b.p.x; val sy = b.q.y - b.p.y
        val den = cross(rx, ry, sx, sy)
        if (abs(den) < 1e-9) return null
        val t = cross(b.p.x - a.p.x, b.p.y - a.p.y, sx, sy) / den
        val x = GP(a.p.x + t * rx, a.p.y + t * ry)
        return if (onObj(x, a, 0.02) && onObj(x, b, 0.02)) x else null
    }
    /** Giao điểm (kèm tên hai đường cắt nhau) của các hình nằm trong khung vẽ. */
    data class Inter(val p: GP, val a: String, val b: String) {
        val label get() = if (a.isNotEmpty() && b.isNotEmpty()) "giao điểm $a và $b" else "giao điểm"
    }
    fun intersections(objs: List<GObj>, cols: Int, rows: Int): List<Inter> {
        val out = mutableListOf<Inter>()
        for (i in objs.indices) for (j in i + 1 until objs.size) {
            val x = intersect(objs[i], objs[j]) ?: continue
            if (x.x < -0.01 || x.y < -0.01 || x.x > cols + 0.01 || x.y > rows + 0.01) continue
            if (out.none { d(it.p, x) < 0.02 }) out += Inter(x, objs[i].name, objs[j].name)
        }
        return out
    }
    fun angleOf(a: GP, b: GP) = atan2(b.y - a.y, b.x - a.x)
}

object GeoPainter {
    const val EPS = GeoMath.EPS
    fun d(a: GP, b: GP) = GeoMath.d(a, b)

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

    private fun text(size: Float, color: Int, tf: Typeface?) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size; this.color = color; typeface = tf ?: Typeface.DEFAULT_BOLD; isFakeBoldText = tf != null
    }
    /** Chữ có viền trắng để đọc rõ trên lưới và trên nét vẽ. */
    private fun halo(c: Canvas, s: String, x: Float, y: Float, p: TextPaint, u: Float) {
        val stroke = TextPaint(p).apply { style = Paint.Style.STROKE; strokeWidth = u * 3f; color = Color.WHITE; strokeJoin = Paint.Join.ROUND }
        c.drawText(s, x, y, stroke); c.drawText(s, x, y, p)
    }
    private fun fmt1(v: Double) = String.format(java.util.Locale.US, "%.1f", v).replace('.', ',').removeSuffix(",0")

    fun draw(c: Canvas, cv: GeoCanvas, w: Float, u: Float, points: Map<String, GP>, givenPoints: Set<String>, objects: List<GObj>,
             preview: GObj? = null, showLengths: Boolean = false, showAngles: Boolean = false, tf: Typeface? = null, highlight: String? = null,
             overlay: GeoOverlay? = null) {
        val cell = w / cv.cols; val h = cell * cv.rows
        c.drawRect(0f, 0f, w, h, Paint().apply { color = Color.WHITE })
        val grid = Paint().apply { color = Palette.GRID; strokeWidth = max(1f, u * 0.7f) }
        for (i in 0..cv.cols) c.drawLine(i * cell, 0f, i * cell, h, grid)
        for (j in 0..cv.rows) c.drawLine(0f, j * cell, w, j * cell, grid)
        // chấm nhỏ ở giao điểm lưới để dễ ngắm
        val node = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFC4E3DE.toInt() }
        for (i in 0..cv.cols) for (j in 0..cv.rows) c.drawCircle(i * cell, j * cell, u * 1.1f, node)

        fun X(p: GP) = (p.x * cell).toFloat()
        fun Y(p: GP) = (p.y * cell).toFloat()

        overlay?.protractor?.let { drawProtractor(c, it, cell, u, tf, overlay?.angleReading) }
        overlay?.ruler?.let { (a, b) -> drawRuler(c, a, b, cell, u, tf) }

        (objects + listOfNotNull(preview)).forEach { o ->
            val (a, b) = visible(o, cv.cols, cv.rows)
            val col = when { o === preview -> Palette.CORAL; o.given -> Palette.TEAL_DEEP; o.name.isNotEmpty() && o.name == highlight -> Palette.CORAL; else -> Palette.PEN }
            val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col; strokeWidth = u * 1.8f; strokeCap = Paint.Cap.ROUND }
            if (o === preview) pen.pathEffect = DashPathEffect(floatArrayOf(u * 6f, u * 4f), 0f)
            c.drawLine(X(a), Y(a), X(b), Y(b), pen)
            if (o.type == "ray") { // mũi nhọn nhỏ ở đầu tia để phân biệt với đường thẳng
                val ang = atan2(Y(b) - Y(a), X(b) - X(a)); val s = u * 7f
                val path = Path().apply {
                    moveTo(X(b), Y(b))
                    lineTo((X(b) - s * cos(ang - 0.45)).toFloat(), (Y(b) - s * sin(ang - 0.45)).toFloat())
                    lineTo((X(b) - s * cos(ang + 0.45)).toFloat(), (Y(b) - s * sin(ang + 0.45)).toFloat()); close()
                }
                c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col })
            }
            if (o !== preview && o.name.isNotEmpty() && o.type != "segment") {
                // tên đặt gần đầu nhìn thấy của đường/tia (phía q), lệch sang bên để không đè lên nét
                val dx = X(b) - X(a); val dy = Y(b) - Y(a); val L = max(hypot(dx, dy), 1f)
                val ex = X(b) - dx / L * u * 16f - dy / L * u * 9f; val ey = Y(b) - dy / L * u * 16f + dx / L * u * 9f
                val tp = text(u * 12f, col, tf)
                val tw = tp.measureText(o.name)
                halo(c, o.name, (ex - tw / 2).coerceIn(u * 2f, w - tw - u * 2f), (ey + u * 4f).coerceIn(u * 13f, h - u * 3f), tp, u)
            }
            if (showLengths && o.type == "segment" && o !== preview) lengthTag(c, o.p, o.q, cell, u, tf, Palette.CORAL)
        }
        if (preview != null && preview.type == "segment" && showLengths) lengthTag(c, preview.p, preview.q, cell, u, tf, Palette.CORAL)

        if (showAngles) {
            val rays = objects.filter { it.type == "ray" } + listOfNotNull(preview?.takeIf { it.type == "ray" })
            for (i in rays.indices) for (j in i + 1 until rays.size) {
                val r1 = rays[i]; val r2 = rays[j]
                if (d(r1.p, r2.p) > EPS) continue
                val a1 = GeoMath.angleOf(r1.p, r1.q); val a2 = GeoMath.angleOf(r2.p, r2.q)
                var diff = Math.toDegrees(a2 - a1); while (diff < 0) diff += 360.0
                val start = if (diff <= 180) a1 else a2; val sweep = if (diff <= 180) diff else 360 - diff
                if (sweep < 1 || sweep > 179) continue
                val rad = cell * (0.7f + 0.25f * ((i + j) % 3))
                val o = r1.p
                val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.CORAL; style = Paint.Style.STROKE; strokeWidth = u * 1.2f }
                c.drawArc(RectF(X(o) - rad, Y(o) - rad, X(o) + rad, Y(o) + rad), Math.toDegrees(start).toFloat(), sweep.toFloat(), false, arc)
                val mid = start + Math.toRadians(sweep / 2)
                val txt = "${sweep.roundToInt()}°"
                val tp = text(u * 10f, Palette.CORAL, tf)
                halo(c, txt, X(o) + (cos(mid) * rad * 1.5f).toFloat() - tp.measureText(txt) / 2, Y(o) + (sin(mid) * rad * 1.5f).toFloat() + u * 4f, tp, u)
            }
        }

        overlay?.snap?.let { s ->
            val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.CORAL; style = Paint.Style.STROKE; strokeWidth = u * 1.6f }
            c.drawCircle(X(s), Y(s), u * 9f, ring)
            c.drawCircle(X(s), Y(s), u * 2.4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.CORAL })
            overlay?.snapLabel?.let { lb ->
                val tp = text(u * 10f, Palette.CORAL, tf); val tw = tp.measureText(lb)
                halo(c, lb, (X(s) - tw / 2).coerceIn(u * 2f, w - tw - u * 2f), (Y(s) - u * 13f).coerceAtLeast(u * 11f), tp, u)
            }
        }

        val dotRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        points.forEach { (n, p) ->
            val isGiven = n in givenPoints
            c.drawCircle(X(p), Y(p), u * 5f, dotRing)
            c.drawCircle(X(p), Y(p), u * 3.6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (isGiven) Palette.TEAL_DEEP else Palette.CORAL })
            val tp = text(u * 12.5f, if (n == highlight) Palette.CORAL else Palette.INK, tf)
            val tx = (X(p) + u * 5f).coerceAtMost(w - tp.measureText(n) - u * 2f); val ty = (Y(p) - u * 5f).coerceAtLeast(u * 13f)
            halo(c, n, tx, ty, tp, u)
        }
    }

    private fun lengthTag(c: Canvas, a: GP, b: GP, cell: Float, u: Float, tf: Typeface?, color: Int) {
        val s = fmt1(d(a, b)) + " cm"
        val mx = ((a.x + b.x) / 2 * cell).toFloat(); val my = ((a.y + b.y) / 2 * cell).toFloat()
        val dx = ((b.x - a.x) * cell).toFloat(); val dy = ((b.y - a.y) * cell).toFloat(); val L = max(hypot(dx, dy), 1f)
        val tp = text(u * 10f, color, tf); val tw = tp.measureText(s)
        // lệch theo pháp tuyến của đoạn
        val ox = -dy / L * u * 10f; val oy = dx / L * u * 10f
        halo(c, s, mx + ox - tw / 2, my + oy + u * 4f, tp, u)
    }

    private fun drawRuler(c: Canvas, a: GP, b: GP, cell: Float, u: Float, tf: Typeface?) {
        val L = d(a, b); if (L < 0.05) return
        val ax = (a.x * cell).toFloat(); val ay = (a.y * cell).toFloat()
        val ang = Math.toDegrees(atan2(b.y - a.y, b.x - a.x)).toFloat()
        val len = (L * cell).toFloat(); val wid = u * 26f
        c.save(); c.translate(ax, ay); c.rotate(ang)
        val body = RectF(-u * 6f, 0f, len + u * 6f, wid)
        c.drawRoundRect(body, u * 4f, u * 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66FFC233 })
        c.drawRoundRect(body, u * 4f, u * 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD49A12.toInt(); style = Paint.Style.STROKE; strokeWidth = u })
        val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF7A5A00.toInt(); strokeWidth = u * 0.9f }
        val mm = (L * 10).toInt()
        for (k in 0..mm) {
            val x = (k / 10.0 * cell).toFloat(); val t = if (k % 10 == 0) wid * 0.45f else if (k % 5 == 0) wid * 0.3f else wid * 0.17f
            if (k % 10 == 0 || cell >= u * 22f) c.drawLine(x, 0f, x, t, tick)
        }
        val tp = text(u * 8f, 0xFF7A5A00.toInt(), tf)
        for (k in 0..L.toInt()) { val s = k.toString(); c.drawText(s, (k * cell) - tp.measureText(s) / 2, wid * 0.85f, tp) }
        c.restore()
        val lb = fmt1(L) + " cm"; val tp2 = text(u * 12f, 0xFF9A6B00.toInt(), tf)
        val mx = ((a.x + b.x) / 2 * cell).toFloat(); val my = ((a.y + b.y) / 2 * cell).toFloat()
        halo(c, lb, mx - tp2.measureText(lb) / 2, my - u * 8f, tp2, u)
    }

    private fun drawProtractor(c: Canvas, pr: Protractor, cell: Float, u: Float, tf: Typeface?, reading: Int?) {
        val cx = (pr.c.x * cell).toFloat(); val cy = (pr.c.y * cell).toFloat()
        val R = cell * 3.4f
        val oval = RectF(cx - R, cy - R, cx + R, cy + R)
        val startDeg = Math.toDegrees(pr.base).toFloat(); val sweep = 180f * pr.side
        c.drawArc(oval, startDeg, sweep, true, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x5532B5B0 })
        c.drawArc(oval, startDeg, sweep, true, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.TEAL_DEEP; style = Paint.Style.STROKE; strokeWidth = u * 1.1f })
        val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.TEAL_DEEP; strokeWidth = u * 0.9f }
        val tp = text(u * 7.5f, Palette.TEAL_DEEP, tf)
        for (k in 0..180 step 5) {
            val phi = pr.dirOf(k.toDouble()); val cs = cos(phi).toFloat(); val sn = sin(phi).toFloat()
            val t = if (k % 10 == 0) R * 0.13f else R * 0.07f
            c.drawLine(cx + cs * R, cy + sn * R, cx + cs * (R - t), cy + sn * (R - t), tick)
            if (k % 30 == 0 || k == 45 || k == 135) {
                val s = k.toString(); val rr = R * 0.76f
                c.drawText(s, cx + cs * rr - tp.measureText(s) / 2, cy + sn * rr + u * 3f, tp)
            }
        }
        c.drawCircle(cx, cy, u * 2.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.TEAL_DEEP })
        if (reading != null) {
            val phi = pr.dirOf(reading.toDouble())
            c.drawLine(cx, cy, cx + cos(phi).toFloat() * R, cy + sin(phi).toFloat() * R,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.CORAL; strokeWidth = u * 1.4f })
            val s = "$reading°"; val big = text(u * 15f, Palette.CORAL, tf)
            val mid = pr.dirOf(reading / 2.0); val rr = R * 0.42f
            halo(c, s, cx + cos(mid).toFloat() * rr - big.measureText(s) / 2, cy + sin(mid).toFloat() * rr + u * 5f, big, u)
        }
    }
}
