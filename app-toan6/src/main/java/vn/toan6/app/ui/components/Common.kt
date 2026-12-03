package vn.toan6.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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

/** Hình vẽ lại (SVG 2D) đóng gói trong assets. */
@Composable
fun DiagramImage(id: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    AsyncImage(
        model = ImageRequest.Builder(ctx).data("file:///android_asset/diagrams/$id.svg").decoderFactory(SvgDecoder.Factory()).build(),
        contentDescription = "Hình minh họa",
        contentScale = ContentScale.Fit,
        modifier = modifier.fillMaxWidth().heightIn(max = 260.dp).background(Color.White, RoundedCornerShape(12.dp)).padding(8.dp),
    )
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

fun duration(ms: Long): String { val s = ms / 1000; return if (s >= 3600) "${s / 3600} giờ ${(s % 3600) / 60} phút" else "${s / 60} phút ${s % 60} giây" }
