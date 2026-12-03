package vn.toan6.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import vn.toan6.app.R
import vn.toan6.app.ui.theme.*

/** Phong cảnh phẳng (trời, mặt trời, đồi, núi tam giác), phủ kín khung, neo đáy. */
@Composable
fun Landscape(modifier: Modifier = Modifier, alpha: Float = 1f) =
    Image(painterResource(R.drawable.canh_dong), contentDescription = null, contentScale = ContentScale.Crop,
        alignment = androidx.compose.ui.Alignment.BottomCenter, alpha = alpha, modifier = modifier)

@Composable
fun KidImage(height: Dp, modifier: Modifier = Modifier) =
    Image(painterResource(R.drawable.hoc_sinh), contentDescription = "Bạn học sinh", modifier = modifier.size(height * 120 / 196, height))

@Composable
fun Avatar(size: Dp, modifier: Modifier = Modifier) =
    Image(painterResource(R.drawable.mat_hoc_sinh), contentDescription = null,
        modifier = modifier.size(size).clip(CircleShape).border(2.5.dp, Color.White, CircleShape))

@Composable
fun Picture(res: Int, size: Dp, modifier: Modifier = Modifier) =
    Image(painterResource(res), contentDescription = null, modifier = modifier.size(size))

/** Tranh cho từng bài học trên thẻ ở Trang chủ. */
fun lessonArt(index: Int): Pair<Int, Color> = when (index % 3) {
    0 -> R.drawable.pizza to Color(0xFFC6ECE6)
    1 -> R.drawable.can_dia to Color(0xFFFF7B6B)
    else -> R.drawable.pizza to Color(0xFFFFD166)
}

@Composable
fun Stars(count: Int, size: Dp = 26.dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(3) { i -> Image(painterResource(R.drawable.sao), contentDescription = null, alpha = if (i < count) 1f else 0.25f, modifier = Modifier.size(size)) }
    }
}

@Composable
fun Pill(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Text(text, color = fg, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        modifier = modifier.clip(PillShape).background(bg).padding(horizontal = 12.dp, vertical = 6.dp))
}
