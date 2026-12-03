package vn.toan6.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import vn.toan6.app.ui.theme.*

/** Kích thước gốc (viewBox) của hình SVG, để biết hình có quá dẹt không. */
private val svgSizeCache = mutableMapOf<String, Pair<Float, Float>?>()
private fun svgSize(ctx: android.content.Context, id: String): Pair<Float, Float>? = svgSizeCache.getOrPut(id) {
    runCatching {
        val head = ctx.assets.open("diagrams/$id.svg").use { val b = ByteArray(600); val n = it.read(b); String(b, 0, maxOf(n, 0), Charsets.UTF_8) }
        Regex("""viewBox="\s*[-\d.]+[\s,]+[-\d.]+[\s,]+([\d.]+)[\s,]+([\d.]+)""").find(head)?.let { it.groupValues[1].toFloat() to it.groupValues[2].toFloat() }
    }.getOrNull()
}

/**
 * Hình vẽ lại (SVG 2D) đóng gói trong assets.
 * Hình rất dẹt (bảng số liệu một hàng dài) nếu co cho vừa màn hình thì chữ quá nhỏ:
 * khi đó giữ cỡ chữ đọc được và cho vuốt ngang để xem hết.
 */
@Composable
fun DiagramImage(id: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val size = remember(id) { svgSize(ctx, id) }
    val req = remember(id) { ImageRequest.Builder(ctx).data("file:///android_asset/diagrams/$id.svg").decoderFactory(SvgDecoder.Factory()).build() }
    BoxWithConstraints(modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(12.dp)).padding(8.dp)) {
        val wide = size != null && size.first / size.second > 3f && size.first.dp > maxWidth
        if (wide) Column {
            val (w, h) = size!!
            Box(Modifier.horizontalScroll(rememberScrollState())) {
                AsyncImage(model = req, contentDescription = "Hình minh họa", contentScale = ContentScale.Fit, modifier = Modifier.size(w.dp, h.dp))
            }
            Text("Vuốt ngang để xem hết hình →", style = MaterialTheme.typography.bodySmall, color = InkSoft)
        } else AsyncImage(model = req, contentDescription = "Hình minh họa", contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp))
    }
}

@Composable
fun Chip(text: String, bg: Color, fg: Color) {
    Text(text, color = fg, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        modifier = Modifier.background(bg, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp))
}

fun scoreColors(score: Double): Pair<Color, Color> = when {
    score >= 0.999 -> GoodSoft to Good
    score > 0 -> WarnSoft to Warn
    else -> BadSoft to Bad
}

fun fmt(d: Double): String = if (d == Math.floor(d)) d.toInt().toString() else String.format("%.2f", d).trimEnd('0').trimEnd(',', '.').replace('.', ',')

fun duration(ms: Long): String { val s = ms / 1000; return when { s >= 3600 -> "${s / 3600} giờ ${(s % 3600) / 60} phút"; s < 60 -> "$s giây"; else -> "${s / 60} phút ${s % 60} giây" } }
