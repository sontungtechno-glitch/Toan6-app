package vn.toan6.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import vn.toan6.app.ui.theme.*
import kotlin.math.roundToInt

/** Tỉ lệ cao/rộng của khung viết tay. */
const val INK_RATIO = 0.62f
/** Độ dày nét bút, tính theo bề rộng khung. */
const val INK_WIDTH = 0.0065f
val InkColor = Color(0xFF173E8C)

private fun r3(v: Float) = (v * 1000f).roundToInt() / 1000f

/** Vẽ các nét (toạ độ đã chuẩn hoá theo bề rộng) lên khung có bề rộng w pixel. */
fun DrawScope.drawInk(strokes: List<List<Float>>, w: Float, color: Color = InkColor) {
    val sw = (INK_WIDTH * w).coerceAtLeast(1.5f)
    strokes.forEach { s ->
        if (s.size < 2) return@forEach
        if (s.size == 2) { drawCircle(color, sw / 2, Offset(s[0] * w, s[1] * w)); return@forEach }
        val p = Path(); p.moveTo(s[0] * w, s[1] * w)
        var i = 2
        while (i + 1 < s.size) { p.lineTo(s[i] * w, s[i + 1] * w); i += 2 }
        drawPath(p, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun DrawScope.ruled() {
    val step = size.height / 6
    for (k in 1..5) drawLine(TealSoft, Offset(0f, step * k), Offset(size.width, step * k), strokeWidth = 1.5f)
}

/** Khung viết tay bằng ngón tay hoặc bút S Pen. Chỉ báo thay đổi khi nhấc bút (để tự lưu). */
@Composable
fun InkPad(strokes: List<List<Float>>, onChange: (List<List<Float>>) -> Unit, modifier: Modifier = Modifier, tag: String = "ink") {
    // Giữ danh sách nét mới nhất ngay cả khi nhiều nét được vẽ liên tiếp trước khi giao diện kịp vẽ lại.
    val acc = remember { arrayOf(strokes) }
    acc[0] = strokes
    val change by rememberUpdatedState(onChange)
    val current = remember { mutableStateListOf<Float>() }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f / INK_RATIO).clip16().background(Color.White).border(1.5.dp, Line, RoundedCornerShape(16.dp))
            .testTag(tag)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(); down.consume()
                    val w = size.width.toFloat()
                    current.clear(); current += r3(down.position.x / w); current += r3(down.position.y / w)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) { ch.consume(); break }
                        val x = r3(ch.position.x.coerceIn(0f, w) / w); val y = r3(ch.position.y.coerceIn(0f, size.height.toFloat()) / w)
                        if (x != current[current.size - 2] || y != current[current.size - 1]) { current += x; current += y }
                        ch.consume()
                    }
                    if (current.isNotEmpty()) { acc[0] = acc[0] + listOf(current.toList()); change(acc[0]) }
                    current.clear()
                }
            }) {
            ruled()
            drawInk(strokes, size.width)
            if (current.isNotEmpty()) drawInk(listOf(current.toList()), size.width)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Viết bằng ngón tay hoặc bút", style = MaterialTheme.typography.bodySmall, color = InkSoft, modifier = Modifier.weight(1f))
            TextButton(onClick = { if (strokes.isNotEmpty()) onChange(strokes.dropLast(1)) }, enabled = strokes.isNotEmpty()) {
                Icon(Icons.AutoMirrored.Filled.Undo, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Hoàn tác")
            }
            TextButton(onClick = { onChange(emptyList()) }, enabled = strokes.isNotEmpty()) {
                Icon(Icons.Filled.DeleteOutline, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Xoá")
            }
        }
    }
}

/** Xem lại nét viết tay (chỉ đọc). */
@Composable
fun InkView(strokes: List<List<Float>>, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().aspectRatio(1f / INK_RATIO).clip16().background(Color.White).border(1.dp, Line, RoundedCornerShape(16.dp))) {
        ruled(); drawInk(strokes, size.width)
    }
}

private fun Modifier.clip16() = this.clip(RoundedCornerShape(16.dp))
