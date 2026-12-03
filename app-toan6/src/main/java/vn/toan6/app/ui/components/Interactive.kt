package vn.toan6.app.ui.components

import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import kotlinx.serialization.json.*
import vn.toan6.app.R
import vn.toan6.app.data.ItemState
import vn.toan6.app.draw.*
import vn.toan6.app.ui.ExerciseViewModel
import vn.toan6.app.ui.theme.*
import vn.toan6.core.content.InputSpec
import vn.toan6.core.content.Item
import kotlin.math.roundToInt

@Composable
fun rememberTypeface(): Typeface? { val ctx = LocalContext.current; return remember { runCatching { ResourcesCompat.getFont(ctx, R.font.be_vietnam_pro_regular) }.getOrNull() } }

// ============================================================ Biểu đồ cột
fun barValues(spec: InputSpec, a: JsonObject?): List<List<Double?>> {
    val nS = spec.series?.size ?: 1; val nC = spec.categories?.size ?: 0
    val ser = a?.get("series") as? JsonArray
    return List(nS) { i -> List(nC) { j -> ((ser?.getOrNull(i) as? JsonArray)?.getOrNull(j))?.jsonPrimitive?.content?.replace(',', '.')?.toDoubleOrNull() } }
}
fun barJson(v: List<List<Double?>>): JsonObject = buildJsonObject { putJsonArray("series") { v.forEach { s -> addJsonArray { s.forEach { add(it?.let { v -> numText(v) } ?: "") } } } } }

private fun setAt(v: List<List<Double?>>, s: Int, k: Int, x: Double?) = v.mapIndexed { i, row -> if (i != s) row else row.mapIndexed { j, y -> if (j == k) x else y } }

/** Kéo (hoặc chạm) để đặt chiều cao từng cột; chiều cao bắt theo bước snap. Có nút −/+ để chỉnh chính xác. */
@Composable
fun BarChartInput(spec: InputSpec, values: List<List<Double?>>, onChange: (List<List<Double?>>) -> Unit, tag: String, height: Dp = 300.dp) {
    val tf = rememberTypeface()
    val acc = remember { arrayOf(values) }; acc[0] = values
    var live by remember { mutableStateOf<List<List<Double?>>?>(null) }
    var sel by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val ax = spec.axis!!; val snap = if (ax.snap > 0) ax.snap else 1.0
    val shown = live ?: values
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Kéo từng cột lên hoặc xuống cho đúng số liệu. Chạm vào cột rồi dùng nút − / + để chỉnh từng đơn vị.", style = MaterialTheme.typography.bodySmall, color = InkSoft)
        Canvas(Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(14.dp)).border(1.2.dp, Line, RoundedCornerShape(14.dp)).testTag(tag)
            .pointerInput(spec) {
                awaitEachGesture {
                    val down = awaitFirstDown(); down.consume()
                    val g = BarPainter.geo(spec, size.width.toFloat(), size.height.toFloat(), density)
                    val (s, k) = BarPainter.hit(g, down.position.x); sel = s to k
                    fun value(y: Float): Double = (Math.round(g.valueAt(y) / snap) * snap).coerceIn(0.0, ax.max)
                    var cur = acc[0]; var changed = false
                    if (down.position.y <= g.bottom + 2f) { cur = setAt(cur, s, k, value(down.position.y)); live = cur; changed = true }
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) { ch.consume(); break }
                        cur = setAt(cur, s, k, value(ch.position.y)); live = cur; changed = true; ch.consume()
                    }
                    live = null
                    if (changed) { acc[0] = cur; onChange(cur) }
                }
            }) {
            drawIntoCanvas { BarPainter.draw(it.nativeCanvas, spec, size.width, size.height, density, shown, tf, sel) }
        }
        sel?.let { (s, k) ->
            val v = shown.getOrNull(s)?.getOrNull(k)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val nm = spec.series?.takeIf { it.size > 1 }?.getOrNull(s)?.let { " · $it" } ?: ""
                Text("${spec.categories!![k]}$nm: ${v?.let { numText(it) } ?: "chưa có"}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                RoundBtn(Icons.Filled.Remove, "Bớt", Modifier.testTag("$tag:-")) { onChange(setAt(values, s, k, ((v ?: 0.0) - snap).coerceIn(0.0, ax.max))) }
                RoundBtn(Icons.Filled.Add, "Thêm", Modifier.testTag("$tag:+")) { onChange(setAt(values, s, k, ((v ?: 0.0) + snap).coerceIn(0.0, ax.max))) }
            }
        }
    }
}

@Composable
private fun RoundBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.size(40.dp).clip(CircleShape).background(TealSoft).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = TealDeep)
    }
}

/** Xem lại biểu đồ cột (chỉ đọc). */
@Composable
fun BarChartView(spec: InputSpec, values: List<List<Double?>>, height: Dp = 260.dp) {
    val tf = rememberTypeface()
    Canvas(Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(14.dp)).border(1.dp, Line, RoundedCornerShape(14.dp))) {
        drawIntoCanvas { BarPainter.draw(it.nativeCanvas, spec, size.width, size.height, density, values, tf) }
    }
}

// ============================================================ Biểu đồ tranh
fun pictoCounts(spec: InputSpec, a: JsonObject?): List<Int> =
    List(spec.categories!!.size) { i -> (a?.get("counts") as? JsonArray)?.getOrNull(i)?.jsonPrimitive?.intOrNull ?: 0 }
fun pictoValue(a: JsonObject?): Int? = a?.get("iconValue")?.jsonPrimitive?.intOrNull

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PictogramInput(spec: InputSpec, a: JsonObject?, onChange: (JsonObject) -> Unit, id: String) {
    val counts = pictoCounts(spec, a); val iv = pictoValue(a)
    fun emit(v: Int?, c: List<Int>) = onChange(buildJsonObject { v?.let { put("iconValue", it) }; putJsonArray("counts") { c.forEach { add(it) } } })
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("1. Chọn mỗi biểu tượng ứng với bao nhiêu học sinh:", style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (spec.iconValueOptions ?: listOf(1, 2, 5, 10)).forEach { o ->
                FilterChip(selected = iv == o, onClick = { emit(o, counts) }, label = { Text("$o") }, modifier = Modifier.testTag("picto:iv:$o:$id"))
            }
        }
        Text("2. Chạm + hoặc − để thêm, bớt biểu tượng ở từng hàng:", style = MaterialTheme.typography.bodyMedium)
        spec.categories!!.forEachIndexed { i, cat ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(cat, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(78.dp))
                Canvas(Modifier.weight(1f).height(30.dp)) {
                    drawIntoCanvas { PictoPainter.row(it.nativeCanvas, counts[i], 0f, size.height * 0.08f, size.width, size.height * 0.84f) }
                }
                Text("${counts[i]}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 6.dp))
                RoundBtn(Icons.Filled.Remove, "Bớt", Modifier.testTag("picto:-:$i:$id")) { emit(iv, counts.mapIndexed { j, c -> if (j == i) maxOf(0, c - 1) else c }) }
                Spacer(Modifier.width(6.dp))
                RoundBtn(Icons.Filled.Add, "Thêm", Modifier.testTag("picto:+:$i:$id")) { emit(iv, counts.mapIndexed { j, c -> if (j == i) minOf(60, c + 1) else c }) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(22.dp)) { drawIntoCanvas { PictoPainter.icon(it.nativeCanvas, 0f, 0f, size.width, Palette.TEAL) } }
            Text("  = ${iv ?: "?"} học sinh", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun PictogramView(spec: InputSpec, a: JsonObject?) {
    val tf = rememberTypeface(); val counts = pictoCounts(spec, a)
    Canvas(Modifier.fillMaxWidth().height((spec.categories!!.size * 22 + 22).dp).background(Color.White, RoundedCornerShape(12.dp)).padding(6.dp)) {
        drawIntoCanvas { PictoPainter.draw(it.nativeCanvas, spec.categories!!, counts, pictoValue(a), size.width, density, tf) }
    }
}

// ============================================================ Túi bóng ảo
fun draws(a: JsonObject?): List<String> = (a?.get("draws") as? JsonArray)?.map { it.jsonPrimitive.content } ?: emptyList()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExperimentInput(item: Item, vm: ExerciseViewModel, slot: @Composable (String, Modifier) -> Unit) {
    val spec = item.input; val bag = spec.bag!!; val cols = bag.keys.toList(); val need = spec.draws
    val st = vm.state(item.id); val d = draws(st.answer)
    fun setAnswer(draws: List<String>, chart: List<Double?>?) = vm.update(item.id) { s ->
        s.copy(answer = buildJsonObject {
            putJsonArray("draws") { draws.forEach { add(it) } }
            chart?.let { c -> putJsonArray("chart") { c.forEach { add(it?.let { v -> numText(v) } ?: "") } } } ?: s.answer?.get("chart")?.let { put("chart", it) }
        })
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Túi bóng (không nhìn vào túi):", style = MaterialTheme.typography.labelLarge, color = TealDeep)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            bag.forEach { (c, n) -> Row(verticalAlignment = Alignment.CenterVertically) {
                repeat(n) { Box(Modifier.padding(1.dp).size(16.dp).clip(CircleShape).background(Color(Palette.ball(c)))) }
                Text(" $n $c", style = MaterialTheme.typography.bodySmall)
            } }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = {
                val total = bag.values.sum(); var r = kotlin.random.Random.nextInt(total); var pick = cols.first()
                for (c in cols) { if (r < bag[c]!!) { pick = c; break }; r -= bag[c]!! }
                setAnswer(d + pick, null)
            }, enabled = d.size < need, shape = PillShape, colors = ButtonDefaults.buttonColors(containerColor = Coral), modifier = Modifier.testTag("draw:${item.id}")) {
                Text(if (d.size < need) "Lấy một quả bóng (${d.size}/$need)" else "Đã lấy đủ $need lần")
            }
            if (d.isNotEmpty()) TextButton(onClick = { setAnswer(emptyList(), emptyList()) }) { Text("Làm lại") }
        }
        if (d.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            d.forEachIndexed { i, c ->
                Box(Modifier.size(26.dp).clip(CircleShape).background(Color(Palette.ball(c))), contentAlignment = Alignment.Center) {
                    Text("${i + 1}", style = MaterialTheme.typography.labelMedium, color = if (c.lowercase() == "vàng") Ink else Color.White)
                }
            }
        }
        val tasks = spec.tasks ?: emptyList()
        if (d.size == need) {
            if ("table" in tasks) {
                Text("Bảng số lần lấy được mỗi màu:", style = MaterialTheme.typography.labelLarge, color = TealDeep)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    cols.forEach { c -> Row(verticalAlignment = Alignment.CenterVertically) { Text("$c: ", style = MaterialTheme.typography.bodyMedium); slot("t:$c", Modifier) } }
                }
            }
            if ("chart" in tasks) {
                Text("Vẽ biểu đồ cột số lần mỗi màu:", style = MaterialTheme.typography.labelLarge, color = TealDeep)
                val chartSpec = InputSpec(type = "bar_chart", categories = cols, series = listOf("Số lần"),
                    axis = vn.toan6.core.content.Axis(need.toDouble(), if (need > 10) 2.0 else 1.0, 1.0), xLabel = "Màu bóng", yLabel = "Số lần")
                val cv = List(cols.size) { j -> ((st.answer?.get("chart") as? JsonArray)?.getOrNull(j))?.jsonPrimitive?.content?.toDoubleOrNull() }
                BarChartInput(chartSpec, listOf(cv), { v -> setAnswer(d, v[0]) }, tag = "bar:${item.id}", height = 240.dp)
            }
            if ("mostLeast" in tasks) {
                Text("Màu xuất hiện nhiều nhất (chọn hết nếu có nhiều màu bằng nhau):", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    cols.forEach { c -> FilterChip(selected = "most/$c" in st.selected, onClick = { vm.toggle(item.id, c, true, "most/") }, label = { Text(c) }, modifier = Modifier.testTag("most:$c")) }
                }
                Text("Màu xuất hiện ít nhất:", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    cols.forEach { c -> FilterChip(selected = "least/$c" in st.selected, onClick = { vm.toggle(item.id, c, true, "least/") }, label = { Text(c) }, modifier = Modifier.testTag("least:$c")) }
                }
            }
            if ("prob" in tasks) {
                Text("Xác suất thực nghiệm lấy được mỗi màu (viết dạng phân số):", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    cols.forEach { c -> Row(verticalAlignment = Alignment.CenterVertically) { Text("$c: ", style = MaterialTheme.typography.bodyMedium); slot("p:$c", Modifier) } }
                }
            }
        } else if (d.isNotEmpty()) Text("Lấy đủ $need lần rồi làm tiếp các phần sau.", style = MaterialTheme.typography.bodySmall, color = InkSoft)
    }
}

// ============================================================ Làm vào vở
@Composable
fun NotebookCard(spec: InputSpec) {
    Column(Modifier.fillMaxWidth().background(WarnSoft, RoundedCornerShape(14.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Làm vào vở", style = MaterialTheme.typography.labelLarge, color = Warn)
        Text("Em làm bài này vào vở. Làm xong, em và bố mẹ cùng kiểm tra trên vở, rồi xem lời giải mẫu trong app. Câu này không tính điểm.",
            style = MaterialTheme.typography.bodyMedium, color = Ink)
    }
}

// ============================================================ Xem lại bài làm (chỉ đọc)
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnswerVisual(item: Item, st: ItemState) {
    val a = st.answer
    when (item.input.type) {
        "bar_chart" -> if (a != null) BarChartView(item.input, barValues(item.input, a))
        "pictogram" -> if (a != null) PictogramView(item.input, a)
        "geo" -> GeoView(item.input, a)
        "experiment" -> {
            val d = draws(a)
            if (d.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    d.forEach { c -> Box(Modifier.size(16.dp).clip(CircleShape).background(Color(Palette.ball(c)))) }
                }
                val cols = item.input.bag!!.keys.toList()
                val cv = List(cols.size) { j -> ((a?.get("chart") as? JsonArray)?.getOrNull(j))?.jsonPrimitive?.content?.toDoubleOrNull() }
                if (cv.any { it != null }) BarChartView(InputSpec(type = "bar_chart", categories = cols, series = listOf("Số lần"),
                    axis = vn.toan6.core.content.Axis(item.input.draws.toDouble(), if (item.input.draws > 10) 2.0 else 1.0, 1.0), xLabel = "Màu bóng", yLabel = "Số lần"), listOf(cv), 200.dp)
            }
        }
    }
}
