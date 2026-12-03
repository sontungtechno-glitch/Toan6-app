package vn.toan6.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import kotlin.math.abs
import kotlin.math.roundToInt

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

private val TOOL_NAMES = linkedMapOf("point" to "Điểm", "segment" to "Đoạn thẳng", "ray" to "Tia", "line" to "Đường thẳng", "label" to "Đặt tên", "erase" to "Xoá")
private val RAY_LETTERS = listOf("x", "y", "z", "t", "m", "n", "u", "v")
private val LINE_LETTERS = listOf("d", "a", "b", "c", "m", "n", "p", "q")
fun normName(s: String) = s.trim().replace('′', '\'').replace('’', '\'').replace('‘', '\'')

private fun distSeg(p: GP, o: GObj, cv: GeoCanvas): Double {
    val (a, b) = GeoPainter.visible(o, cv.cols, cv.rows)
    val dx = b.x - a.x; val dy = b.y - a.y; val L2 = dx * dx + dy * dy
    val t = if (L2 < 1e-9) 0.0 else (((p.x - a.x) * dx + (p.y - a.y) * dy) / L2).coerceIn(0.0, 1.0)
    return GeoPainter.d(p, GP(a.x + t * dx, a.y + t * dy))
}

/** Bảng vẽ hình học có lưới (1 ô = 1 cm). Điểm bắt vào giao điểm lưới hoặc điểm đã có. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeoBoard(spec: InputSpec, a: JsonObject?, onChange: (JsonObject) -> Unit, tag: String) {
    val cv = spec.canvas ?: GeoCanvas()
    val tf = rememberTypeface()
    val given = remember(spec) { spec.given?.points?.keys ?: emptySet() }
    val state = GeoState.of(spec, a)
    val acc = remember { arrayOf(state) }; acc[0] = state
    val history = remember { mutableStateListOf<JsonObject?>() }
    val avail = spec.tools ?: listOf("point", "segment", "ray", "line", "label")
    val tools = TOOL_NAMES.keys.filter { it in avail || it == "erase" || (it == "label" && avail.any { t -> t in listOf("ray", "line") }) }
    var tool by remember { mutableStateOf(tools.firstOrNull { it != "label" && it != "erase" } ?: "point") }
    var preview by remember { mutableStateOf<GObj?>(null) }
    var renaming by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // (tên cũ, là điểm?)
    val showLen = "ruler" in avail || "segment" in avail
    val showAng = "protractor" in avail

    fun commit(ns: GeoState) { history += acc[0].toJson(); acc[0] = ns; onChange(ns.toJson()) }
    fun nextPointName(ps: Map<String, GP>): String {
        for (c in 'A'..'Z') if (c.toString() !in ps) return c.toString()
        var i = 1; while ("P$i" in ps) i++; return "P$i"
    }
    fun snap(x: Double, y: Double, ps: Map<String, GP>): Pair<GP, String?> {
        val raw = GP(x, y)
        ps.minByOrNull { GeoPainter.d(it.value, raw) }?.let { if (GeoPainter.d(it.value, raw) < 0.45) return it.value to it.key }
        val sx = if (cv.snapToGrid || cv.snapToIntersections) x.roundToInt().toDouble() else x
        val sy = if (cv.snapToGrid || cv.snapToIntersections) y.roundToInt().toDouble() else y
        return GP(sx.coerceIn(0.0, cv.cols.toDouble()), sy.coerceIn(0.0, cv.rows.toDouble())) to null
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            tools.forEach { t ->
                FilterChip(selected = tool == t, onClick = { tool = t }, label = { Text(TOOL_NAMES[t]!!, style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier.testTag("$tag:tool:$t"))
            }
        }
        Text(when (tool) {
            "point" -> "Chạm vào giao điểm lưới để chấm điểm. Điểm được đặt tên A, B, C… (đổi tên bằng công cụ Đặt tên)."
            "segment" -> "Kéo từ đầu mút này đến đầu mút kia." + if (showLen) " Độ dài hiện ngay trên hình (1 ô = 1 cm)." else ""
            "ray" -> "Kéo từ gốc của tia về phía tia đi qua." + if (showAng) " Hai tia chung gốc sẽ hiện số đo góc." else ""
            "line" -> "Kéo qua hai điểm mà đường thẳng đi qua."
            "label" -> "Chạm vào một điểm, đường thẳng hoặc tia để đặt tên (ví dụ d, Mx, Mx')."
            else -> "Chạm vào điểm hoặc đường muốn xoá (hình cho sẵn của đề không xoá được)."
        }, style = MaterialTheme.typography.bodySmall, color = InkSoft)
        spec.hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TealDeep) }
        Canvas(Modifier.fillMaxWidth().aspectRatio(cv.cols.toFloat() / cv.rows).clip(RoundedCornerShape(12.dp)).border(1.2.dp, Line, RoundedCornerShape(12.dp))
            .testTag(tag)
            .pointerInput(spec, tool) {
                awaitEachGesture {
                    val down = awaitFirstDown(); down.consume()
                    val cell = size.width.toDouble() / cv.cols
                    val st0 = acc[0]
                    val (start, startName) = snap(down.position.x / cell, down.position.y / cell, st0.points)
                    var end = start
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) { ch.consume(); break }
                        end = snap(ch.position.x / cell, ch.position.y / cell, st0.points).first
                        if (tool in listOf("segment", "ray", "line")) preview = GObj(tool, "", start, end)
                        ch.consume()
                    }
                    preview = null
                    val ps = st0.points.toMutableMap(); val os = st0.objects.toMutableList()
                    fun ensurePoint(p: GP): String = ps.entries.firstOrNull { GeoPainter.d(it.value, p) < 0.05 }?.key ?: nextPointName(ps).also { ps[it] = p }
                    when (tool) {
                        "point" -> { if (startName == null) { ps[nextPointName(ps)] = start; commit(GeoState(ps, os)) } }
                        "segment", "ray", "line" -> if (GeoPainter.d(start, end) > 0.3) {
                            val name = when (tool) {
                                "segment" -> ensurePoint(start) + ensurePoint(end)
                                "ray" -> {
                                    val o = ensurePoint(start)
                                    // tia đối của một tia đã có thì gợi ý tên có dấu phẩy: Mx -> Mx'
                                    val opp = os.firstOrNull { it.type == "ray" && GeoPainter.d(it.p, start) < 0.15 && run {
                                        val ux = it.q.x - it.p.x; val uy = it.q.y - it.p.y; val vx = end.x - start.x; val vy = end.y - start.y
                                        abs(ux * vy - uy * vx) / (Math.hypot(ux, uy) * Math.hypot(vx, vy)) < 0.02 && ux * vx + uy * vy < 0 } }
                                    val names = os.map { it.name }.toSet()
                                    if (opp != null && "${opp.name}'" !in names) "${opp.name}'" else o + (RAY_LETTERS.firstOrNull { "$o$it" !in names } ?: "r${os.size}")
                                }
                                else -> LINE_LETTERS.firstOrNull { l -> os.none { it.name == l } } ?: "d${os.size}"
                            }
                            os += GObj(tool, name, start, end); commit(GeoState(ps, os))
                        }
                        "label", "erase" -> {
                            val tap = GP(down.position.x / cell, down.position.y / cell)
                            val np = ps.entries.minByOrNull { GeoPainter.d(it.value, tap) }?.takeIf { GeoPainter.d(it.value, tap) < 0.5 }
                            val no = os.minByOrNull { distSeg(tap, it, cv) }?.takeIf { distSeg(tap, it, cv) < 0.4 }
                            if (tool == "label") { if (np != null) renaming = np.key to true else if (no != null) renaming = no.name to false }
                            else {
                                if (np != null && np.key !in given) { ps.remove(np.key); commit(GeoState(ps, os)) }
                                else if (no != null && !no.given) { os.remove(no); commit(GeoState(ps, os)) }
                            }
                        }
                    }
                }
            }) {
            drawIntoCanvas { GeoPainter.draw(it.nativeCanvas, cv, size.width, density, state.points, given, state.objects, preview, showLen, showAng, tf) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { if (history.isNotEmpty()) { val prev = history.removeAt(history.size - 1); onChange(prev ?: GeoState.of(spec, null).toJson()) } },
                enabled = history.isNotEmpty()) { Icon(Icons.AutoMirrored.Filled.Undo, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Hoàn tác") }
            Text("${state.points.size} điểm · ${state.objects.size} đường", style = MaterialTheme.typography.bodySmall, color = InkSoft,
                modifier = Modifier.align(androidx.compose.ui.Alignment.CenterVertically))
        }
    }
    renaming?.let { (old, isPoint) ->
        var txt by remember(old) { mutableStateOf(old) }
        var err by remember(old) { mutableStateOf<String?>(null) }
        AlertDialog(onDismissRequest = { renaming = null }, title = { Text(if (isPoint) "Tên điểm" else "Tên đường") },
            text = { Column { OutlinedTextField(txt, { txt = it.take(6) }, singleLine = true, modifier = Modifier.testTag("$tag:name"))
                err?.let { e -> Text(e, color = Bad, style = MaterialTheme.typography.bodySmall) } } },
            confirmButton = { Button(onClick = {
                val n = normName(txt); val st = acc[0]
                when {
                    n.isEmpty() -> err = "Tên không được để trống."
                    isPoint && n != old && n in st.points -> err = "Đã có điểm tên $n."
                    isPoint && old in given -> err = "Điểm của đề, không đổi tên."
                    else -> {
                        val ns = if (isPoint) GeoState(st.points.entries.associate { (k, v) -> (if (k == old) n else k) to v }, st.objects)
                                 else GeoState(st.points, st.objects.map { if (it.name == old && !it.given) it.copy(name = n) else it })
                        commit(ns); renaming = null
                    }
                }
            }, modifier = Modifier.testTag("$tag:nameOk")) { Text("Lưu") } },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Huỷ") } })
    }
}

@Composable
fun GeoView(spec: InputSpec, a: JsonObject?) {
    val cv = spec.canvas ?: GeoCanvas(); val tf = rememberTypeface(); val st = GeoState.of(spec, a)
    val given = spec.given?.points?.keys ?: emptySet()
    val avail = spec.tools ?: emptyList()
    Canvas(Modifier.fillMaxWidth().aspectRatio(cv.cols.toFloat() / cv.rows).clip(RoundedCornerShape(12.dp)).border(1.dp, Line, RoundedCornerShape(12.dp))) {
        drawIntoCanvas { GeoPainter.draw(it.nativeCanvas, cv, size.width, density, st.points, given, st.objects, null, "ruler" in avail || "segment" in avail, "protractor" in avail, tf) }
    }
}
