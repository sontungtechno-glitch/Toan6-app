package vn.toan6.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.*
import vn.toan6.app.draw.*
import vn.toan6.app.ui.theme.*
import vn.toan6.core.content.GeoCanvas
import vn.toan6.core.content.InputSpec
import kotlin.math.*

/** Bài vẽ hình: điểm (tên → toạ độ ô lưới) và các đường. Điểm cho sẵn của đề nằm trong given. */
data class GeoState(val points: Map<String, GP>, val objects: List<GObj>) {
    fun toJson(): JsonObject = buildJsonObject {
        putJsonObject("points") { points.forEach { (n, p) -> putJsonArray(n) { add(r3(p.x)); add(r3(p.y)) } } }
        putJsonArray("objects") { objects.forEach { o -> addJsonObject {
            put("type", o.type); put("name", o.name)
            putJsonArray("p") { add(r3(o.p.x)); add(r3(o.p.y)) }; putJsonArray("q") { add(r3(o.q.x)); add(r3(o.q.y)) }
            if (o.given) put("given", true)
        } } }
    }
    fun nameAt(p: GP): String? = points.entries.firstOrNull { GeoMath.d(it.value, p) < 0.05 }?.key
    companion object {
        private fun r3(v: Double) = (v * 1000).roundToInt() / 1000.0
        private fun gp(e: JsonElement) = e.jsonArray.let { GP(it[0].jsonPrimitive.double, it[1].jsonPrimitive.double) }
        fun of(spec: InputSpec, a: JsonObject?): GeoState {
            val g = spec.given
            if (a == null) return GeoState(g?.points?.mapValues { GP(it.value[0], it.value[1]) } ?: emptyMap(),
                g?.objects?.map { GObj(it.type, it.name ?: "", GP(it.p[0], it.p[1]), GP(it.q[0], it.q[1]), true) } ?: emptyList())
            val pts = (a["points"] as? JsonObject)?.mapValues { gp(it.value) } ?: emptyMap()
            val objs = (a["objects"] as? JsonArray)?.map { e -> val o = e.jsonObject
                GObj(o["type"]!!.jsonPrimitive.content, o["name"]?.jsonPrimitive?.contentOrNull ?: "", gp(o["p"]!!), gp(o["q"]!!), o["given"]?.jsonPrimitive?.booleanOrNull == true)
            } ?: emptyList()
            return GeoState(pts, objs)
        }
    }
}

private val TOOL_NAMES = linkedMapOf(
    "point" to "Điểm", "segment" to "Đoạn thẳng", "ray" to "Tia", "line" to "Đường thẳng",
    "ruler" to "Thước thẳng", "protractor" to "Thước đo góc", "label" to "Đặt tên", "erase" to "Xoá",
)
private val RAY_LETTERS = listOf("x", "y", "z", "t", "m", "n", "u", "v")
private val LINE_LETTERS = listOf("d", "a", "b", "c", "m", "n", "p", "q")
private val POINT_SUGGEST = "ABCDEIJKMNOS".map { it.toString() }
fun normName(s: String) = s.trim().replace('′', '\'').replace('’', '\'').replace('‘', '\'').replace("\\s+".toRegex(), "")

private fun distVisible(p: GP, o: GObj, cv: GeoCanvas): Double {
    val (a, b) = GeoPainter.visible(o, cv.cols, cv.rows)
    val dx = b.x - a.x; val dy = b.y - a.y; val L2 = dx * dx + dy * dy
    val t = if (L2 < 1e-9) 0.0 else (((p.x - a.x) * dx + (p.y - a.y) * dy) / L2).coerceIn(0.0, 1.0)
    return GeoMath.d(p, GP(a.x + t * dx, a.y + t * dy))
}

/** Kết quả bắt điểm: vị trí, tên điểm có sẵn (nếu trùng) và nhãn giải thích (giao điểm, trung điểm, ...). */
private data class Snapped(val p: GP, val name: String? = null, val label: String? = null)

/**
 * Bắt điểm theo thứ tự ưu tiên: điểm đã có → giao điểm của hai đường → trung điểm đoạn thẳng → nút lưới
 * (nếu nút lưới không nằm trên đường gần ngón tay thì đặt lên đường đó).
 */
private fun snap(raw: GP, st: GeoState, cv: GeoCanvas, inters: List<GeoMath.Inter>): Snapped {
    st.points.minByOrNull { GeoMath.d(it.value, raw) }?.let { if (GeoMath.d(it.value, raw) < 0.45) return Snapped(it.value, it.key) }
    if (cv.snapToIntersections) inters.minByOrNull { GeoMath.d(it.p, raw) }?.let { if (GeoMath.d(it.p, raw) < 0.45) return Snapped(it.p, null, it.label) }
    st.objects.filter { it.type == "segment" }.map { GP((it.p.x + it.q.x) / 2, (it.p.y + it.q.y) / 2) }
        .minByOrNull { GeoMath.d(it, raw) }?.let { if (GeoMath.d(it, raw) < 0.3) return Snapped(it, null, "trung điểm") }
    fun clamp(p: GP) = GP(p.x.coerceIn(0.0, cv.cols.toDouble()), p.y.coerceIn(0.0, cv.rows.toDouble()))
    val g = clamp(GP(raw.x.roundToInt().toDouble(), raw.y.roundToInt().toDouble()))
    val near = st.objects.filter { distVisible(raw, it, cv) < 0.22 }.minByOrNull { distVisible(raw, it, cv) }
    if (near != null && !GeoMath.onObj(g, near, 0.05)) {
        // nút lưới gần nhất không thuộc đường: đặt điểm ngay trên đường (vẫn bắt nút lưới nếu nút đó rất gần ngón tay)
        if (!cv.snapToGrid || GeoMath.d(g, raw) > 0.2) return Snapped(clamp(GeoMath.project(raw, near)), null, "trên ${near.name.ifEmpty { "đường" }}")
    }
    return Snapped(if (cv.snapToGrid) g else clamp(raw))
}

/** Bảng vẽ hình học có lưới (1 ô = 1 cm): điểm, đoạn thẳng, tia, đường thẳng, thước thẳng, thước đo góc, đặt tên, xoá. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeoBoard(spec: InputSpec, a: JsonObject?, onChange: (JsonObject) -> Unit, tag: String) {
    val cv = spec.canvas ?: GeoCanvas()
    val tf = rememberTypeface()
    val given = remember(spec) { spec.given?.points?.keys ?: emptySet() }
    val state = GeoState.of(spec, a)
    val acc = remember { arrayOf(state) }; acc[0] = state
    val history = remember { mutableStateListOf<JsonObject>() }
    val avail = spec.tools ?: listOf("point", "segment", "ray", "line", "label")
    val tools = TOOL_NAMES.keys.filter { it in avail || it == "erase" || (it == "label" && avail.any { t -> t in listOf("ray", "line") }) }
    var tool by remember { mutableStateOf(tools.firstOrNull { it != "label" && it != "erase" } ?: "point") }
    var preview by remember { mutableStateOf<GObj?>(null) }
    var live by remember { mutableStateOf<GeoOverlay?>(null) }        // lớp phủ khi đang chạm
    var protractor by remember { mutableStateOf<Protractor?>(null) }  // thước đo góc đang đặt trên hình
    var ruler by remember { mutableStateOf<Pair<GP, GP>?>(null) }     // lần đo gần nhất bằng thước thẳng
    var renaming by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // (tên cũ, là điểm?)
    var message by remember { mutableStateOf<String?>(null) }
    val showLen = "ruler" in avail || "segment" in avail
    val showAng = "protractor" in avail

    fun commit(ns: GeoState) { history += acc[0].toJson(); acc[0] = ns; onChange(ns.toJson()) }
    fun nextPointName(ps: Map<String, GP>): String {
        for (c in 'A'..'Z') if (c.toString() !in ps) return c.toString()
        var i = 1; while ("P$i" in ps) i++; return "P$i"
    }
    /** Các hướng có thể làm vạch 0° của thước đo góc đặt tại c: các tia, đường qua c; mặc định nằm ngang. */
    fun baselines(c: GP, st: GeoState): List<Double> {
        val out = mutableListOf<Double>()
        st.objects.forEach { o ->
            if (o.type == "ray" && GeoMath.d(o.p, c) < 0.05) out += GeoMath.angleOf(o.p, o.q)
            else if (o.type != "ray" && GeoMath.onObj(c, o, 0.05)) { val t = GeoMath.angleOf(o.p, o.q); out += t; out += t + PI }
        }
        out += 0.0; out += PI
        return out.fold(mutableListOf<Double>()) { acc2, t -> if (acc2.none { abs(sin((it - t) / 2)) < 0.01 }) acc2 += t; acc2 }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            tools.forEach { t ->
                FilterChip(selected = tool == t, onClick = { tool = t; message = null; if (t != "ruler") ruler = null },
                    label = { Text(TOOL_NAMES[t]!!, style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier.testTag("$tag:tool:$t"))
            }
        }
        Text(message ?: when (tool) {
            "point" -> "Chạm để chấm điểm. Điểm tự bắt vào nút lưới, giao điểm của hai đường hoặc trung điểm đoạn thẳng. Chạm vào điểm đã có để đổi tên."
            "segment" -> "Kéo từ đầu mút này đến đầu mút kia." + if (showLen) " Độ dài hiện ngay trên hình (1 ô = 1 cm)." else ""
            "ray" -> "Kéo từ gốc của tia về phía tia đi qua." + when {
                protractor != null -> " Kéo từ tâm thước đo góc để vẽ tia theo số đo trên thước."
                showAng -> " Hai tia chung gốc sẽ hiện số đo góc."
                else -> ""
            }
            "line" -> "Kéo qua hai điểm mà đường thẳng đi qua."
            "ruler" -> "Kéo thước từ điểm này đến điểm kia để đo độ dài (1 ô = 1 cm)."
            "protractor" -> "Chạm vào đỉnh góc để đặt thước đo góc. Chạm lại để xoay vạch 0° theo tia khác. Chạm chỗ trống để cất thước."
            "label" -> "Chạm vào một điểm, đường thẳng hoặc tia để đặt tên (ví dụ d, Mx, Mx')."
            else -> "Chạm vào điểm hoặc đường muốn xoá (hình cho sẵn của đề không xoá được)."
        }, style = MaterialTheme.typography.bodySmall, color = if (message != null) TealDeep else InkSoft, modifier = Modifier.testTag("$tag:help"))
        spec.hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TealDeep) }
        Canvas(Modifier.fillMaxWidth().aspectRatio(cv.cols.toFloat() / cv.rows).clip(RoundedCornerShape(12.dp)).border(1.2.dp, Line, RoundedCornerShape(12.dp))
            .testTag(tag)
            .pointerInput(spec, tool) {
                awaitEachGesture {
                    val down = awaitFirstDown(); down.consume()
                    val cell = size.width.toDouble() / cv.cols
                    val st0 = acc[0]
                    val inters = GeoMath.intersections(st0.objects, cv.cols, cv.rows)
                    fun rawAt(o: androidx.compose.ui.geometry.Offset) = GP(o.x / cell, o.y / cell)
                    val tap = rawAt(down.position)
                    val s0 = snap(tap, st0, cv, inters)
                    val start = s0.p
                    val pr = protractor
                    val fromProtractor = tool == "ray" && pr != null && GeoMath.d(start, pr.c) < 0.05
                    var end = start
                    var reading: Int? = null
                    var curPr = pr
                    var lastSnap = s0

                    /** Điểm cuối khi kéo: bắt theo thước đo góc, theo tia đối của tia đã có, hoặc như bình thường. */
                    fun endAt(raw: GP): Snapped {
                        val L = GeoMath.d(start, raw)
                        if (tool == "ray" && L > 0.3) {
                            // gần ngược hướng một tia chung gốc: bắt đúng thành tia đối
                            val phi = GeoMath.angleOf(start, raw)
                            val onPoint = !fromProtractor && snap(raw, st0, cv, inters).let { it.name != null || it.label != null }
                            if (!onPoint) st0.objects.filter { it.type == "ray" && GeoMath.d(it.p, start) < 0.05 }.forEach { r ->
                                val opp = GeoMath.angleOf(r.p, r.q) + PI
                                if (abs(sin((phi - opp) / 2)) < sin(Math.toRadians(4.0) / 2)) {
                                    reading = null
                                    val len = max(L, 2.0)
                                    return Snapped(GP(start.x + len * cos(opp), start.y + len * sin(opp)), null, "tia đối của ${r.name}")
                                }
                            }
                        }
                        if (fromProtractor && L > 0.3) {
                            val phi = GeoMath.angleOf(start, raw)
                            var p = curPr!!
                            if (p.reading(phi) == null) p = p.copy(side = -p.side)   // ngón tay ở nửa bên kia: lật thước
                            curPr = p
                            val k = (p.reading(phi) ?: 0.0).roundToInt()
                            reading = k
                            val dir = p.dirOf(k.toDouble()); val len = max(L, 2.0)
                            return Snapped(GP(start.x + len * cos(dir), start.y + len * sin(dir)), null, "$k°")
                        }
                        reading = null
                        return snap(raw, st0, cv, inters)
                    }

                    when (tool) {
                        "point", "segment", "ray", "line", "ruler" -> live = GeoOverlay(snap = start, snapLabel = s0.label, protractor = pr)
                        else -> {}
                    }
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) { ch.consume(); break }
                        val raw = rawAt(ch.position)
                        when (tool) {
                            "point" -> { val s = snap(raw, st0, cv, inters); end = s.p; lastSnap = s; live = GeoOverlay(snap = s.p, snapLabel = s.label, protractor = pr) }
                            "segment", "ray", "line" -> {
                                val s = endAt(raw); end = s.p
                                preview = GObj(tool, "", start, end)
                                live = GeoOverlay(snap = if (reading == null) s.p else null, snapLabel = if (reading == null) s.label else null,
                                    protractor = curPr, angleReading = reading)
                            }
                            "ruler" -> { val s = snap(raw, st0, cv, inters); end = s.p; live = GeoOverlay(snap = s.p, snapLabel = s.label, ruler = start to end) }
                        }
                        ch.consume()
                    }
                    preview = null; live = null
                    val ps = st0.points.toMutableMap(); val os = st0.objects.toMutableList()
                    fun ensurePoint(p: GP): String = ps.entries.firstOrNull { GeoMath.d(it.value, p) < 0.05 }?.key ?: nextPointName(ps).also { ps[it] = p }
                    when (tool) {
                        "point" -> {
                            val s = lastSnap
                            if (s.name != null) { if (s.name !in given) renaming = s.name to true }
                            else { val n = nextPointName(ps); ps[n] = s.p; commit(GeoState(ps, os)); message = "Đã chấm điểm $n. Chạm vào điểm để đổi tên." }
                        }
                        "segment", "ray", "line" -> if (GeoMath.d(start, end) > 0.3) {
                            val name = when (tool) {
                                "segment" -> ensurePoint(start) + ensurePoint(end)
                                "ray" -> {
                                    val o = ensurePoint(start)
                                    // tia đối của một tia đã có thì gợi ý tên có dấu phẩy: Mx -> Mx'
                                    val opp = os.firstOrNull { it.type == "ray" && GeoMath.d(it.p, start) < 0.15 && run {
                                        val ux = it.q.x - it.p.x; val uy = it.q.y - it.p.y; val vx = end.x - start.x; val vy = end.y - start.y
                                        abs(ux * vy - uy * vx) / (hypot(ux, uy) * hypot(vx, vy)) < 0.02 && ux * vx + uy * vy < 0 } }
                                    val names = os.map { it.name }.toSet()
                                    if (opp != null && "${opp.name}'" !in names) "${opp.name}'" else o + (RAY_LETTERS.firstOrNull { "$o$it" !in names } ?: "r${os.size}")
                                }
                                else -> LINE_LETTERS.firstOrNull { l -> os.none { it.name == l } } ?: "d${os.size}"
                            }
                            os += GObj(tool, name, start, end); commit(GeoState(ps, os))
                            if (curPr != null) protractor = curPr
                            message = when (tool) {
                                "segment" -> "Đã vẽ đoạn thẳng $name dài ${String.format(java.util.Locale.US, "%.1f", GeoMath.d(start, end)).replace('.', ',')} cm."
                                "ray" -> "Đã vẽ tia $name" + (reading?.let { " (số đo trên thước: $it°)" } ?: "") + ". Đổi tên bằng công cụ Đặt tên."
                                else -> "Đã vẽ đường thẳng $name. Đổi tên bằng công cụ Đặt tên."
                            }
                        }
                        "ruler" -> { ruler = if (GeoMath.d(start, end) > 0.05) start to end else null
                            message = ruler?.let { "Thước đo được ${String.format(java.util.Locale.US, "%.1f", GeoMath.d(start, end)).replace('.', ',')} cm." } }
                        "protractor" -> {
                            val np = st0.points.entries.minByOrNull { GeoMath.d(it.value, tap) }?.takeIf { GeoMath.d(it.value, tap) < 0.5 }
                            val c0 = np?.value ?: inters.firstOrNull { GeoMath.d(it.p, tap) < 0.45 }?.p
                            if (c0 == null) { protractor = null; message = "Đã cất thước đo góc." }
                            else {
                                val bases = baselines(c0, st0)
                                val cur = protractor
                                protractor = if (cur != null && GeoMath.d(cur.c, c0) < 0.05) {
                                    val i = bases.indexOfFirst { abs(sin((it - cur.base) / 2)) < 0.01 }
                                    cur.copy(base = bases[(i + 1).mod(bases.size)])
                                } else Protractor(c0, bases.first())
                                message = "Thước đo góc đặt tại ${np?.key ?: "giao điểm"}. Chọn Tia rồi kéo từ tâm thước để vẽ tia theo số đo."
                            }
                        }
                        "label", "erase" -> {
                            val np = ps.entries.minByOrNull { GeoMath.d(it.value, tap) }?.takeIf { GeoMath.d(it.value, tap) < 0.5 }
                            val no = os.minByOrNull { distVisible(tap, it, cv) }?.takeIf { distVisible(tap, it, cv) < 0.4 }
                            if (tool == "label") {
                                if (np != null) { if (np.key in given) message = "Điểm ${np.key} của đề, không đổi tên." else renaming = np.key to true }
                                else if (no != null) {
                                    if (no.given) message = "Đường ${no.name} của đề, không đổi tên."
                                    else if (no.type == "segment") message = "Đoạn thẳng mang tên theo hai đầu mút. Hãy đổi tên hai điểm đầu mút."
                                    else renaming = no.name to false
                                }
                            } else {
                                if (np != null && np.key !in given) { ps.remove(np.key); commit(GeoState(ps, os)); message = "Đã xoá điểm ${np.key}." }
                                else if (no != null && !no.given) { os.remove(no); commit(GeoState(ps, os)); message = "Đã xoá ${no.name.ifEmpty { "đường" }}." }
                            }
                        }
                    }
                }
            }) {
            val ov = live ?: GeoOverlay(protractor = protractor, ruler = ruler)
            drawIntoCanvas { GeoPainter.draw(it.nativeCanvas, cv, size.width, density, state.points, given, state.objects, preview, showLen, showAng, tf, null, ov) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { if (history.isNotEmpty()) { val prev = history.removeAt(history.size - 1); acc[0] = GeoState.of(spec, prev); onChange(prev); message = null } },
                enabled = history.isNotEmpty(), modifier = Modifier.testTag("$tag:undo")) {
                Icon(Icons.AutoMirrored.Filled.Undo, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Hoàn tác") }
            TextButton(onClick = { val fresh = GeoState.of(spec, null); if (fresh != acc[0]) { commit(fresh); protractor = null; ruler = null; message = "Đã xoá hình em vẽ. Bấm Hoàn tác nếu muốn lấy lại." } },
                modifier = Modifier.testTag("$tag:clear")) {
                Icon(Icons.Filled.Delete, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Xoá hết") }
            Spacer(Modifier.weight(1f))
            Text("${state.points.size} điểm · ${state.objects.size} đường", style = MaterialTheme.typography.bodySmall, color = InkSoft)
        }
    }
    renaming?.let { (old, isPoint) ->
        var txt by remember(old) { mutableStateOf(old) }
        var err by remember(old) { mutableStateOf<String?>(null) }
        val st = acc[0]
        val obj = if (isPoint) null else st.objects.firstOrNull { it.name == old && !it.given }
        val suggestions: List<String> = when {
            isPoint -> (POINT_SUGGEST + ('A'..'Z').map { it.toString() }).distinct().filter { it !in st.points || it == old }.take(10)
            obj?.type == "ray" -> {
                val o = st.nameAt(obj.p) ?: ""
                val names = st.objects.filter { it !== obj }.map { it.name }.toSet()
                val opp = st.objects.filter { it.type == "ray" && it !== obj && GeoMath.d(it.p, obj.p) < 0.05 && !it.name.endsWith("'") }.map { it.name + "'" }
                (opp + RAY_LETTERS.take(5).map { o + it }).distinct().filter { it !in names }.take(8)
            }
            else -> { val names = st.objects.filter { it !== obj }.map { it.name }.toSet(); LINE_LETTERS.filter { it !in names }.take(7) }
        }
        fun save(raw: String) {
            val n = normName(raw)
            when {
                n.isEmpty() -> err = "Tên không được để trống."
                isPoint && n != old && n in st.points -> err = "Đã có điểm tên $n."
                !isPoint && n != old && st.objects.any { it.name == n } -> err = "Đã có đường tên $n."
                isPoint && !n[0].isUpperCase() -> err = "Tên điểm viết bằng chữ in hoa, ví dụ A, M."
                else -> {
                    val ns = if (isPoint) {
                        val pos = st.points[old]!!
                        val pts = st.points.entries.associate { (k, v) -> (if (k == old) n else k) to v }
                        // tia có gốc tại điểm này và đoạn thẳng có đầu mút này đổi tên theo
                        val objs = st.objects.map { o ->
                            when {
                                o.given -> o
                                o.type == "ray" && GeoMath.d(o.p, pos) < 0.05 && o.name.startsWith(old) -> o.copy(name = n + o.name.removePrefix(old))
                                o.type == "segment" -> {
                                    val pn = pts.entries.firstOrNull { GeoMath.d(it.value, o.p) < 0.05 }?.key
                                    val qn = pts.entries.firstOrNull { GeoMath.d(it.value, o.q) < 0.05 }?.key
                                    if (pn != null && qn != null) o.copy(name = pn + qn) else o
                                }
                                else -> o
                            }
                        }
                        GeoState(pts, objs)
                    } else GeoState(st.points, st.objects.map { if (it.name == old && !it.given) it.copy(name = n) else it })
                    commit(ns); renaming = null; message = "Đã đặt tên $n."
                }
            }
        }
        AlertDialog(onDismissRequest = { renaming = null },
            title = { Text(if (isPoint) "Tên điểm" else if (obj?.type == "ray") "Tên tia" else "Tên đường thẳng") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    suggestions.forEach { s -> AssistChip(onClick = { save(s) }, label = { Text(s) }, modifier = Modifier.testTag("$tag:sug:$s")) }
                }
                OutlinedTextField(txt, { txt = it.take(6) }, singleLine = true, label = { Text("Hoặc gõ tên khác") }, modifier = Modifier.testTag("$tag:name"))
                err?.let { e -> Text(e, color = Bad, style = MaterialTheme.typography.bodySmall) }
                if (obj?.type == "ray") Text("Tia đối thêm dấu phẩy, ví dụ Mx'.", style = MaterialTheme.typography.bodySmall, color = InkSoft)
            } },
            confirmButton = { Button(onClick = { save(txt) }, modifier = Modifier.testTag("$tag:nameOk")) { Text("Lưu") } },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Huỷ") } })
    }
}

/** Xem lại hình đã vẽ (chỉ đọc): màn kết quả, chấm bài, lời giải. */
@Composable
fun GeoView(spec: InputSpec, a: JsonObject?) {
    val cv = spec.canvas ?: GeoCanvas(); val tf = rememberTypeface(); val st = GeoState.of(spec, a)
    val given = spec.given?.points?.keys ?: emptySet()
    val avail = spec.tools ?: emptyList()
    Canvas(Modifier.fillMaxWidth().aspectRatio(cv.cols.toFloat() / cv.rows).clip(RoundedCornerShape(12.dp)).border(1.dp, Line, RoundedCornerShape(12.dp))) {
        drawIntoCanvas { GeoPainter.draw(it.nativeCanvas, cv, size.width, density, st.points, given, st.objects, null, "ruler" in avail || "segment" in avail, "protractor" in avail, tf) }
    }
}
