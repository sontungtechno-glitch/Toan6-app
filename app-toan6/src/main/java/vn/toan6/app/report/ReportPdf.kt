package vn.toan6.app.report

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.text.*
import android.text.style.ForegroundColorSpan
import android.text.style.MetricAffectingSpan
import androidx.core.content.res.ResourcesCompat
import com.caverock.androidsvg.SVG
import vn.toan6.app.R
import vn.toan6.app.Toan6App
import vn.toan6.app.data.ProfileEntity
import vn.toan6.app.data.SubmissionEntity
import vn.toan6.app.ui.*
import vn.toan6.app.ui.components.*
import vn.toan6.core.content.Exercise
import java.io.File
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Chuyển tập con LaTeX của nội dung sang chữ thường (phân số viết a/b) để in trong PDF. */
object PlainMath {
    private val supMap = mapOf('0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴', '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹', '−' to '⁻', '-' to '⁻')
    fun of(src: String): String = src.split('\n').joinToString("\n") { nodes(MathParser.parse(it)) }
    private fun nodes(l: List<MNode>): String {
        val out = StringBuilder()
        l.forEach {
            when (it) {
                is MText -> out.append(it.s)
                is MFrac -> {
                    val f = wrap(nodes(it.num)) + "/" + wrap(nodes(it.den))
                    // phân số âm đứng sau dấu phép tính thì đặt trong ngoặc: 1/2 + (−3/32)
                    val neg = f.startsWith("-") || f.startsWith("−")
                    if (neg && out.toString().trimEnd().lastOrNull()?.let { c -> c in "+-−×·:=" } == true) out.append("(").append(f).append(")") else out.append(f)
                }
                is MHat -> out.append("∠").append(nodes(it.body))
                is MSup -> out.append(nodes(it.base)).append(nodes(it.exp).trim().let { e -> if (e.isNotEmpty() && e.all { c -> c in supMap }) e.map { c -> supMap[c] }.joinToString("") else "^($e)" })
            }
        }
        return out.toString()
    }
    private fun wrap(s: String): String { val t = s.trim(); return if (Regex("""^[−-]?[\p{L}\d,.]+$""").matches(t)) t else "($t)" }
}

/**
 * Báo cáo A4 (595 × 842 điểm) cho phụ huynh. Mỗi câu là một hàng hai cột:
 * cột trái: đề, hình, bài làm thực tế (đáp số, nét viết tay, phần trình bày), đúng/sai;
 * cột phải: đáp án, phương pháp, các bước, giải thích, nhận xét.
 * Phân trang theo từng khối, dòng chữ không bị cắt ngang giữa hai trang.
 */
object ReportPdf {
    private const val W = 595f; private const val H = 842f; private const val M = 34f; private const val GAP = 16f
    private const val TOP = 58f; private const val BOTTOM = H - 40f
    private val COL = (W - 2 * M - GAP) / 2
    private val pages = mutableMapOf<String, Int>()
    fun pageCount(f: File) = pages[f.path] ?: 0
    /** Lỗi bố cục của lần tạo gần nhất (khối tràn chân trang, đè lên nhau). Dùng cho kiểm thử. */
    var layoutProblems: List<String> = emptyList(); private set
    private val problems = mutableListOf<String>()

    private const val TEAL = 0xFF2FB5B0.toInt(); private const val TEAL_DEEP = 0xFF13706B.toInt(); private const val TEAL_SOFT = 0xFFE3F5F2.toInt()
    private const val CORAL = 0xFFFF6B6B.toInt(); private const val INK = 0xFF103F43.toInt(); private const val INK_SOFT = 0xFF5E7C7E.toInt()
    private const val LINE = 0xFFCFE4E0.toInt(); private const val PAPER = 0xFFF5FBFA.toInt()
    private const val GOOD = 0xFF1D7A46.toInt(); private const val GOOD_SOFT = 0xFFDCF5E5.toInt()
    private const val BAD = 0xFFC62D44.toInt(); private const val BAD_SOFT = 0xFFFFE3E6.toInt()
    private const val WARN = 0xFF8A5A00.toInt(); private const val WARN_SOFT = 0xFFFFF1C9.toInt()
    private const val INK_PEN = 0xFF173E8C.toInt()

    private lateinit var regular: Typeface; private lateinit var bold: Typeface; private lateinit var light: Typeface

    private class FontSpan(val tf: Typeface) : MetricAffectingSpan() {
        override fun updateMeasureState(p: TextPaint) { p.typeface = tf }
        override fun updateDrawState(p: TextPaint) { p.typeface = tf }
    }

    private fun paint(size: Float, tf: Typeface = regular, color: Int = INK) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; typeface = tf; this.color = color }

    // ---------- Khối nội dung ----------
    private abstract class Piece { abstract val h: Float; abstract fun draw(c: Canvas, x: Float, y: Float); open fun split(avail: Float): Pair<Piece, Piece>? = null }

    private class TextPiece(val lay: StaticLayout, val from: Int, val to: Int, val padTop: Float) : Piece() {
        override val h get() = padTop + lay.getLineBottom(to - 1) - lay.getLineTop(from)
        override fun draw(c: Canvas, x: Float, y: Float) {
            c.save(); val t = lay.getLineTop(from).toFloat()
            c.translate(x, y + padTop - t); c.clipRect(0f, t, lay.width.toFloat(), lay.getLineBottom(to - 1).toFloat()); lay.draw(c); c.restore()
        }
        override fun split(avail: Float): Pair<Piece, Piece>? {
            var k = from
            while (k < to && padTop + lay.getLineBottom(k) - lay.getLineTop(from) <= avail) k++
            if (k == from || k == to) return null
            return TextPiece(lay, from, k, padTop) to TextPiece(lay, k, to, 0f)
        }
    }

    private class BoxPiece(override val h: Float, val f: (Canvas, Float, Float) -> Unit) : Piece() {
        override fun draw(c: Canvas, x: Float, y: Float) = f(c, x, y)
    }

    private fun text(s: CharSequence, width: Float, size: Float = 8.6f, tf: Typeface = regular, color: Int = INK, padTop: Float = 4f): TextPiece {
        val lay = StaticLayout.Builder.obtain(s, 0, s.length, paint(size, tf, color), width.toInt())
            .setLineSpacing(0f, 1.12f).setIncludePad(false).build()
        return TextPiece(lay, 0, lay.lineCount, padTop)
    }

    /** Nhãn đậm + nội dung. */
    private fun labeled(label: String, body: String, width: Float, labelColor: Int = TEAL_DEEP, size: Float = 8.6f, padTop: Float = 5f): TextPiece {
        val sb = SpannableStringBuilder()
        sb.append(label, FontSpan(bold), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(ForegroundColorSpan(labelColor), 0, label.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.append(body)
        return text(sb, width, size, padTop = padTop)
    }

    private fun spacer(h: Float) = BoxPiece(h) { _, _, _ -> }

    private fun chip(label: String, bg: Int, fg: Int, width: Float): Piece {
        val p = paint(8.6f, bold, fg)
        if (p.measureText(label) + 16f > width) problems += "Nhãn \"$label\" dài hơn cột"
        val w = minOf(width, p.measureText(label) + 16f)
        return BoxPiece(22f) { c, x, y ->
            c.drawRoundRect(RectF(x, y + 5f, x + w, y + 21f), 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg })
            c.drawText(label, x + 8f, y + 16.5f, p)
        }
    }

    private fun inkPiece(strokes: List<List<Float>>, width: Float): Piece {
        val w = width; val h = w * INK_RATIO
        return BoxPiece(h + 6f) { c, x, y0 ->
            val y = y0 + 4f
            val frame = RectF(x, y, x + w, y + h)
            c.drawRoundRect(frame, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            val rule = Paint().apply { color = TEAL_SOFT; strokeWidth = 0.6f }
            for (k in 1..5) c.drawLine(x, y + h * k / 6, x + w, y + h * k / 6, rule)
            c.drawRoundRect(frame, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LINE; style = Paint.Style.STROKE; strokeWidth = 0.8f })
            val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK_PEN; style = Paint.Style.STROKE; strokeWidth = maxOf(0.8f, INK_WIDTH * w); strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
            strokes.forEach { s ->
                if (s.size < 2) return@forEach
                if (s.size == 2) { c.drawCircle(x + s[0] * w, y + s[1] * w, pen.strokeWidth / 2, Paint(pen).apply { style = Paint.Style.FILL }); return@forEach }
                val p = Path(); p.moveTo(x + s[0] * w, y + s[1] * w)
                var i = 2; while (i + 1 < s.size) { p.lineTo(x + s[i] * w, y + s[i + 1] * w); i += 2 }
                c.drawPath(p, pen)
            }
        }
    }

    private fun diagramPiece(ctx: Context, id: String, width: Float): Piece? = runCatching {
        val svg = ctx.assets.open("diagrams/$id.svg").use { SVG.getFromInputStream(it) }
        val vb = svg.documentViewBox ?: RectF(0f, 0f, svg.documentWidth, svg.documentHeight)
        var w = width; var h = w * vb.height() / vb.width()
        if (h > 230f) { h = 230f; w = h * vb.width() / vb.height() }
        // Vẽ hình thành Picture đúng kích thước gốc rồi co vào ô dành sẵn (có cắt mép), để hình không bao giờ
        // tràn ra đè chữ, kể cả trên máy coi đơn vị trong SVG khác đi.
        svg.setDocumentWidth(vb.width()); svg.setDocumentHeight(vb.height()); svg.setDocumentViewBox(vb.left, vb.top, vb.width(), vb.height())
        val pic = svg.renderToPicture(vb.width().toInt().coerceAtLeast(1), vb.height().toInt().coerceAtLeast(1))
        BoxPiece(h + 8f) { c, x, y ->
            val dst = RectF(x + (width - w) / 2, y + 4f, x + (width + w) / 2, y + 4f + h)
            c.save(); c.clipRect(dst); c.drawPicture(pic, dst); c.restore()
        }
    }.getOrNull()

    /** Bài làm trực tiếp trên app, vẽ lại bằng chính bộ vẽ của màn hình. */
    private fun visualPiece(item: vn.toan6.core.content.Item, a: kotlinx.serialization.json.JsonObject?, width: Float): Piece? {
        if (a == null) return null
        val u = 0.72f
        return when (item.input.type) {
            "bar_chart" -> { val h = width * 0.72f; BoxPiece(h + 6f) { c, x, y -> c.save(); c.translate(x, y + 3f); vn.toan6.app.draw.BarPainter.draw(c, item.input, width, h, u, barValues(item.input, a), regular); c.restore() } }
            "pictogram" -> { val h = vn.toan6.app.draw.PictoPainter.height(item.input.categories!!.size, u); BoxPiece(h + 6f) { c, x, y -> c.save(); c.translate(x, y + 3f)
                vn.toan6.app.draw.PictoPainter.draw(c, item.input.categories!!, pictoCounts(item.input, a), pictoValue(a), width, u, regular); c.restore() } }
            "geo" -> {
                val cv = item.input.canvas ?: vn.toan6.core.content.GeoCanvas(); val h = width * cv.rows / cv.cols
                val st = GeoState.of(item.input, a); val avail = item.input.tools ?: emptyList()
                BoxPiece(h + 6f) { c, x, y -> c.save(); c.translate(x, y + 3f)
                    vn.toan6.app.draw.GeoPainter.draw(c, cv, width, u, st.points, item.input.given?.points?.keys ?: emptySet(), st.objects, null,
                        "ruler" in avail || "segment" in avail, "protractor" in avail, regular); c.restore() }
            }
            "experiment" -> {
                val d = draws(a); if (d.isEmpty()) return null
                val cols = item.input.bag!!.keys.toList()
                val cv = List(cols.size) { j -> ((a["chart"] as? kotlinx.serialization.json.JsonArray)?.getOrNull(j))?.let { (it as kotlinx.serialization.json.JsonPrimitive).content.toDoubleOrNull() } }
                val spec = vn.toan6.core.content.InputSpec(type = "bar_chart", categories = cols, series = listOf("Số lần"),
                    axis = vn.toan6.core.content.Axis(item.input.draws.toDouble(), if (item.input.draws > 10) 2.0 else 1.0, 1.0), xLabel = "Màu bóng", yLabel = "Số lần")
                val h = width * 0.55f
                BoxPiece(h + 26f) { c, x, y ->
                    val r = 4.2f
                    d.forEachIndexed { k, col -> c.drawCircle(x + r + k * (r * 2 + 2f), y + 8f, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = vn.toan6.app.draw.Palette.ball(col) }) }
                    if (cv.any { it != null }) { c.save(); c.translate(x, y + 20f); vn.toan6.app.draw.BarPainter.draw(c, spec, width, h, u, listOf(cv), regular); c.restore() }
                }
            }
            else -> null
        }
    }

    // ---------- Trang ----------
    private class Pager(val ctx: Context, val profile: ProfileEntity?, val created: String) {
        val doc = PdfDocument(); var page: PdfDocument.Page? = null; var n = 0; var y = TOP
        val c: Canvas get() = page!!.canvas
        val rects = mutableListOf<Pair<RectF, String>>()
        var where = ""
        fun newPage() {
            page?.let { doc.finishPage(it) }
            rects.clear()
            n++; page = doc.startPage(PdfDocument.PageInfo.Builder(W.toInt(), H.toInt(), n).create()); y = TOP
            val cv = page!!.canvas
            cv.drawRect(0f, 0f, W, 36f, Paint().apply { color = TEAL })
            cv.drawText("BÁO CÁO HỌC TẬP · GIẢI BÀI TẬP TOÁN LỚP 6", M, 23f, paint(10f, bold, Color.WHITE))
            val who = profile?.let { "${it.name} · Lớp ${it.className}" } ?: ""
            val wp = paint(9f, regular, Color.WHITE); cv.drawText(who, W - M - wp.measureText(who), 23f, wp)
            val fp = paint(7.5f, regular, INK_SOFT)
            cv.drawLine(M, H - 30f, W - M, H - 30f, Paint().apply { color = LINE; strokeWidth = 0.6f })
            cv.drawText("Tạo lúc $created · Chấm theo đáp án soạn sẵn, không dùng AI", M, H - 18f, fp)
            val pg = "Trang $n"; cv.drawText(pg, W - M - fp.measureText(pg), H - 18f, fp)
        }
        val avail get() = BOTTOM - y

        /** Đặt một hàng gồm các cột (x, bề rộng, khối, màu nền); tự sang trang khi hết chỗ. */
        fun row(cols: List<Triple<Float, MutableList<Piece>, Int?>>, widths: List<Float>, minStart: Float = 70f, gapAfter: Float = 8f) {
            if (avail < minStart) newPage()
            while (cols.any { it.second.isNotEmpty() }) {
                val placed = mutableListOf<Triple<Piece, Float, Float>>(); var used = 0f
                cols.forEach { (x, list, _) ->
                    var yy = y; var rem = avail
                    while (list.isNotEmpty()) {
                        val p = list.first()
                        if (p.h <= rem) { placed += Triple(p, x, yy); yy += p.h; rem -= p.h; list.removeAt(0) }
                        else { p.split(rem)?.let { (a, b) -> placed += Triple(a, x, yy); yy += a.h; rem -= a.h; list[0] = b }; break }
                    }
                    used = maxOf(used, yy - y)
                }
                if (placed.isEmpty() && y == TOP) {  // khối quá cao so với một trang: vẫn vẽ để không mất nội dung
                    cols.forEach { (x, list, _) -> if (list.isNotEmpty()) { placed += Triple(list.removeAt(0), x, y) } }
                    used = avail
                }
                cols.forEachIndexed { i, (x, _, bg) -> if (bg != null && used > 0) c.drawRoundRect(RectF(x - 6f, y, x + widths[i] + 6f, y + used + 6f), 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg }) }
                placed.forEach { (p, x, yy) ->
                    val wi = cols.indexOfFirst { it.first == x }.coerceAtLeast(0)
                    val r = RectF(x, yy, x + widths[wi], yy + p.h)
                    if (r.bottom > BOTTOM + 0.5f) problems += "Trang $n, $where: khối tràn xuống chân trang (${r.bottom.toInt()} > ${BOTTOM.toInt()})"
                    rects.forEach { (o, ow) -> if (p.h > 0.5f && RectF.intersects(o, RectF(r.left + 0.5f, r.top + 0.5f, r.right - 0.5f, r.bottom - 0.5f))) problems += "Trang $n, $where: đè lên $ow" }
                    if (p.h > 0.5f) rects += r to where
                    p.draw(c, x, yy)
                }
                y += used
                if (cols.any { it.second.isNotEmpty() }) newPage()
            }
            y += gapAfter
        }
        fun full(vararg pieces: Piece, gapAfter: Float = 6f, minStart: Float = 40f) = row(listOf(Triple(M, pieces.toMutableList(), null)), listOf(W - 2 * M), minStart, gapAfter)
        fun rule() { if (avail > 10) { c.drawLine(M, y, W - M, y, Paint().apply { color = LINE; strokeWidth = 0.7f }); y += 8f } }
        fun finish(f: File) { page?.let { doc.finishPage(it) }; f.outputStream().use { doc.writeTo(it) }; doc.close() }
    }

    fun build(app: Toan6App, subs: List<SubmissionEntity>): File {
        val ctx: Context = app
        regular = ResourcesCompat.getFont(ctx, R.font.be_vietnam_pro_regular) ?: Typeface.DEFAULT
        bold = ResourcesCompat.getFont(ctx, R.font.be_vietnam_pro_bold) ?: Typeface.DEFAULT_BOLD
        light = ResourcesCompat.getFont(ctx, R.font.be_vietnam_pro_light) ?: Typeface.DEFAULT
        val profile = kotlinx.coroutines.runBlocking { app.db.dao().profile() }
        val now = Date()
        val created = SimpleDateFormat("HH:mm, dd/MM/yyyy", Locale("vi")).format(now)
        problems.clear()
        val pg = Pager(ctx, profile, created)
        pg.newPage()
        val fullW = W - 2 * M

        // Trang tóm tắt
        val data = subs.map { s -> Triple(s, s.results(), s.review()) }
        pg.full(text("Báo cáo học tập", fullW, 20f, bold, INK, 0f), text(profile?.let { "Học sinh: ${it.name}   ·   Lớp: ${it.className}" } ?: "", fullW, 11f, regular, INK_SOFT, 2f))
        val n = data.size
        val scored = data.filter { it.first.maxScore > 0 }   // bài làm vào vở không có điểm
        val avg = if (scored.isEmpty()) 0.0 else scored.sumOf { it.first.score / it.first.maxScore * 10 } / scored.size
        val items = data.flatMap { (_, r, rv) -> r.items.filter { it.max > 0 }.map { it.finalScore(rv) } }
        val dur = data.sumOf { it.first.durationMillis }
        val tiles = listOf("Số bài" to "$n", "Điểm trung bình" to "${fmt(avg)}/10", "Câu đúng" to "${items.count { it >= 0.999 }}/${items.size}",
            "Thời gian làm" to duration(dur))
        pg.full(BoxPiece(54f) { c, x, y ->
            val tw = (fullW - 3 * 8f) / 4
            tiles.forEachIndexed { i, (k, v) ->
                val tx = x + i * (tw + 8f)
                c.drawRoundRect(RectF(tx, y + 6f, tx + tw, y + 50f), 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (i == 1) 0xFFFFE9E6.toInt() else TEAL_SOFT })
                c.drawText(v, tx + 10f, y + 29f, paint(13f, bold, if (i == 1) CORAL else TEAL_DEEP))
                c.drawText(k, tx + 10f, y + 43f, paint(8f, regular, INK_SOFT))
            }
        }, gapAfter = 10f)
        // Bảng tổng hợp
        val colX = floatArrayOf(0f, 150f, 265f, 350f, 410f)
        val head = listOf("Bài", "Nộp lúc", "Thời gian", "Điểm", "Ghi chú")
        pg.full(BoxPiece(20f) { c, x, y ->
            c.drawRoundRect(RectF(x, y, x + fullW, y + 18f), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TEAL })
            head.forEachIndexed { i, h -> c.drawText(h, x + colX[i] + 6f, y + 12.5f, paint(8.4f, bold, Color.WHITE)) }
        }, gapAfter = 0f)
        data.forEachIndexed { idx, (s, r, rv) ->
            val ex = app.content.exercise(s.exerciseId)!!
            val pend = r.items.count { it.needsParent && rv?.items?.containsKey(it.itemId) != true }
            val note = when { pend > 0 -> "Còn $pend câu chờ phụ huynh chấm"; rv != null -> "Phụ huynh đã chấm"; else -> "Máy chấm" }
            val cells = listOf(exTitleFull(app, ex), SimpleDateFormat("HH:mm dd/MM/yyyy", Locale("vi")).format(Date(s.submittedAt)), duration(s.durationMillis),
                if (s.maxScore > 0) "${fmt(s.score / s.maxScore * 10)}/10" else "Vở", if (s.maxScore > 0) note else "Làm vào vở")
            pg.full(BoxPiece(17f) { c, x, y ->
                if (idx % 2 == 1) c.drawRect(x, y, x + fullW, y + 17f, Paint().apply { color = PAPER })
                cells.forEachIndexed { i, t ->
                    val maxW = (if (i + 1 < colX.size) colX[i + 1] else fullW) - colX[i] - 10f
                    val p = paint(8.2f, if (i == 3) bold else regular, if (i == 3) CORAL else INK)
                    c.drawText(TextUtils.ellipsize(t, p, maxW, TextUtils.TruncateAt.END).toString(), x + colX[i] + 6f, y + 11.5f, p)
                }
            }, gapAfter = 0f, minStart = 20f)
        }
        pg.y += 14f

        // Từng bài
        data.forEach { (s, r, rv) -> exercise(app, pg, app.content.exercise(s.exerciseId)!!, s, r, rv) }

        val dir = File(ctx.cacheDir, "reports").apply { mkdirs() }
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(4)?.forEach { it.delete() }
        val slug = Normalizer.normalize(profile?.name ?: "hoc-sinh", Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").replace('đ', 'd').replace('Đ', 'D')
            .replace(Regex("[^A-Za-z0-9]+"), "-").trim('-').ifEmpty { "hoc-sinh" }
        val f = File(dir, "BaoCao-Toan6-$slug-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(now)}.pdf")
        pg.finish(f)
        pages[f.path] = pg.n
        layoutProblems = problems.toList()
        return f
    }

    private fun exTitleFull(app: Toan6App, ex: Exercise): String = vn.toan6.app.ui.screens.exTitle(ex.no)

    private fun exercise(app: Toan6App, pg: Pager, ex: Exercise, s: SubmissionEntity, r: SubmissionResults, rv: ParentReview?) {
        val fullW = W - 2 * M
        pg.where = vn.toan6.app.ui.screens.exTitle(ex.no)
        val lesson = app.content.lessonOf(ex.id)
        val title = vn.toan6.app.ui.screens.exTitle(ex.no) + (lesson?.let { " · " + vn.toan6.app.ui.screens.lessonTitle(it.id, it.title) } ?: "")
        val info = (if (s.maxScore > 0) "Điểm ${fmt(s.score / s.maxScore * 10)}/10" else "Làm vào vở") + "   ·   ${duration(s.durationMillis)}   ·   nộp lúc ${SimpleDateFormat("HH:mm dd/MM/yyyy", Locale("vi")).format(Date(s.submittedAt))}"
        if (pg.avail < 200f) pg.newPage()
        pg.full(BoxPiece(40f) { c, x, y ->
            c.drawRoundRect(RectF(x, y + 2f, x + fullW, y + 38f), 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK })
            val tp = paint(10.5f, bold, Color.WHITE)
            c.drawText(TextUtils.ellipsize(title, tp, fullW - 20f, TextUtils.TruncateAt.END).toString(), x + 10f, y + 17f, tp)
            c.drawText(info, x + 10f, y + 31f, paint(8.2f, regular, 0xFFD4F1EC.toInt()))
        }, gapAfter = 2f, minStart = 200f)
        if (rv != null && rv.overall.isNotBlank()) pg.full(labeled("Nhận xét chung của phụ huynh: ", rv.overall, fullW, CORAL), gapAfter = 4f)
        pg.full(BoxPiece(16f) { c, x, y ->
            c.drawText("BÀI LÀM CỦA HỌC SINH", x, y + 12f, paint(7.8f, bold, CORAL))
            c.drawText("LỜI GIẢI VÀ NHẬN XÉT", x + COL + GAP, y + 12f, paint(7.8f, bold, TEAL_DEEP))
        }, gapAfter = 0f, minStart = 160f)

        ex.items.forEachIndexed { i, item ->
            val res = r.items.firstOrNull { it.itemId == item.id }
            val left = mutableListOf<Piece>(); val right = mutableListOf<Piece>()
            if (i == 0) {
                left += labeled("Đề bài: ", PlainMath.of(ex.stem), COL, padTop = 2f)
                ex.math?.let { left += text(PlainMath.of(it), COL, 9.5f, bold) }
                ex.diagram?.let { d -> diagramPiece(app, d, COL)?.let { left += it } }
                ex.text?.let { left += text(PlainMath.of(it), COL) }
                left += spacer(4f)
            }
            if (item.label != null || item.prompt != null)
                left += labeled(item.label?.let { "Câu $it) " } ?: "", item.prompt?.let { PlainMath.of(it) } ?: "", COL, CORAL)
            if (res == null) {
                left += text("(Không có dữ liệu bài làm)", COL, color = INK_SOFT)
            } else {
                left += labeled("Bài làm: ", res.answerText, COL, INK)
                if (res.state.ink.isNotEmpty()) { left += text("Bài làm viết tay:", COL, 8.2f, bold, INK); left += inkPiece(res.state.ink, COL) }
                if (res.state.work.isNotBlank()) left += labeled("Trình bày: ", res.state.work, COL, INK)
                visualPiece(item, res.state.answer, COL)?.let { left += it }
                if (res.max == 0.0) {
                    left += chip("Làm vào vở · phụ huynh kiểm tra trên vở", WARN_SOFT, WARN, COL)
                } else {
                val fin = res.finalScore(rv)
                val (bg, fg) = when { fin >= 0.999 -> GOOD_SOFT to GOOD; fin > 0 -> WARN_SOFT to WARN; else -> BAD_SOFT to BAD }
                val word = when { fin >= 0.999 -> "Đúng"; fin > 0 -> "Đúng một phần"; else -> "Chưa đúng" }
                left += chip("$word · ${fmt(fin)}/1 điểm", bg, fg, COL)
                val pr = rv?.items?.get(item.id)
                if (pr != null) left += text("Phụ huynh chấm ${fmt(pr.score)}/1 (máy chấm đáp số: ${fmt(res.score)}/1)", COL, 7.8f, regular, INK_SOFT, 2f)
                else if (res.needsParent) left += text("Câu có phần trình bày, chờ phụ huynh chấm (máy chấm đáp số: ${fmt(res.score)}/1)", COL, 7.8f, regular, INK_SOFT, 2f)
                }
            }
            val sol = item.solution
            if (i == 0 && runCatching { app.assets.list("diagrams")!!.contains("${ex.id}.sol.svg") }.getOrDefault(false)) {
                right += text("Hình mẫu:", COL, 8.6f, bold, TEAL_DEEP, 2f)
                diagramPiece(app, "${ex.id}.sol", COL)?.let { right += it }
            }
            right += labeled("Đáp án: ", PlainMath.of(sol.dapAn), COL, GOOD, padTop = 2f)
            right += labeled("Phương pháp: ", PlainMath.of(sol.phuongPhap), COL)
            right += text("Các bước:", COL, 8.6f, bold, TEAL_DEEP, 5f)
            sol.cacBuoc.forEachIndexed { k, st ->
                right += text("${k + 1}. ${PlainMath.of(st.buoc)}", COL - 6f, padTop = 2f)
                if (st.lyDo.isNotBlank()) right += text("   Vì sao: ${PlainMath.of(st.lyDo)}", COL - 6f, 7.8f, regular, INK_SOFT, 1f)
            }
            if (res != null && res.max > 0) right += labeled("Giải thích: ", PlainMath.of(res.feedback), COL)
            val cm = rv?.items?.get(item.id)?.comment.orEmpty()
            val remark = when {
                cm.isNotBlank() -> cm
                res != null && res.max == 0.0 -> "Bài làm vào vở: đối chiếu bài trong vở với lời giải mẫu."
                res != null && res.finalScore(rv) >= 0.999 -> "Em làm đúng. Hãy giữ thói quen kiểm tra lại: ${PlainMath.of(sol.kiemTra)}"
                else -> "Lưu ý lỗi hay gặp: " + sol.loiSai.joinToString("; ") { PlainMath.of(it).trim().trimEnd('.') } + "."
            }
            right += labeled(if (cm.isNotBlank()) "Nhận xét của phụ huynh: " else "Nhận xét: ", remark, COL, CORAL)
            pg.row(listOf(Triple(M, left, null), Triple(M + COL + GAP, right, PAPER)), listOf(COL, COL), minStart = 90f, gapAfter = 10f)
            pg.rule()
        }
        pg.y += 6f
    }
}
