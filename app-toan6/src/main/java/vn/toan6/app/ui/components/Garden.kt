package vn.toan6.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import vn.toan6.app.R
import vn.toan6.app.ui.theme.*

/** Linh vật của giao diện Vườn cầu vồng. */
enum class Mascot(val res: Int, val ten: String) { Mam(R.drawable.mam, "Mầm"), CaoCam(R.drawable.cao_cam, "Cáo Cam") }

@Composable
fun MascotImage(m: Mascot, size: Dp, modifier: Modifier = Modifier) =
    Image(painterResource(m.res), contentDescription = m.ten, modifier = modifier.size(size))

/** Mây trắng trang trí, đặt trong một Box. */
@Composable
fun Cloud(width: Dp, modifier: Modifier = Modifier) =
    Image(painterResource(R.drawable.may), contentDescription = null, modifier = modifier.size(width, width / 2))

@Composable
fun Rainbow(width: Dp, modifier: Modifier = Modifier, alpha: Float = 1f) =
    Image(painterResource(R.drawable.cau_vong), contentDescription = null, modifier = modifier.size(width, width * 62 / 120).alpha(alpha))

/** Thẻ lớn nền trời, có cầu vồng và mây ở góc. */
@Composable
fun SkyCard(modifier: Modifier = Modifier, rainbowAlpha: Float = 1f, rainbowTop: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier.fillMaxWidth().clip(CardShape).background(HeroBrush).border(2.dp, Color(0xFFCFE8FB), CardShape)) {
        if (rainbowTop) {
            Rainbow(220.dp, Modifier.align(Alignment.TopCenter).padding(top = 8.dp), alpha = rainbowAlpha)
            Cloud(56.dp, Modifier.align(Alignment.TopStart).padding(start = 6.dp, top = 74.dp))
            Cloud(50.dp, Modifier.align(Alignment.TopEnd).padding(end = 6.dp, top = 80.dp))
        } else {
            Rainbow(118.dp, Modifier.align(Alignment.BottomEnd).padding(end = 6.dp).offset(y = 6.dp), alpha = rainbowAlpha)
            Cloud(46.dp, Modifier.align(Alignment.BottomEnd).padding(end = 2.dp))
            Cloud(34.dp, Modifier.align(Alignment.BottomEnd).padding(end = 96.dp))
        }
        Column(Modifier.fillMaxWidth().padding(18.dp), content = content)
    }
}

/** Thanh tiến độ màu lá, bo tròn. */
@Composable
fun LeafBar(progress: Float, modifier: Modifier = Modifier, track: Color = Color.White) {
    Box(modifier.fillMaxWidth().height(12.dp).clip(PillShape).background(track)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).clip(PillShape).background(Leaf))
    }
}

/** Ba ngôi sao, sáng theo số sao đạt được. */
@Composable
fun Stars(count: Int, size: Dp = 30.dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(3) { i -> Image(painterResource(R.drawable.sao), contentDescription = null, modifier = Modifier.size(size).alpha(if (i < count) 1f else 0.22f)) }
    }
}

/** Huy hiệu số bài học: vòng tròn xanh lá. */
@Composable
fun LessonBadge(text: String, done: Boolean) {
    Box(Modifier.size(46.dp).clip(CircleShape).background(if (done) Leaf else LeafSoft), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = if (done) Color.White else LeafDeep)
    }
}

/** Cây của em lớn lên theo tỉ lệ bài đã làm. */
fun plantStage(p: Float): String = when {
    p <= 0f -> "Hạt giống đang chờ tưới"
    p < 0.25f -> "Cây vừa nảy mầm"
    p < 0.5f -> "Cây non đang lớn"
    p < 0.75f -> "Cây đã ra hoa"
    p < 1f -> "Cây sắp kết trái"
    else -> "Cây đã kết trái"
}

@Composable
fun Pill(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Text(text, color = fg, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
        modifier = modifier.clip(PillShape).background(bg).padding(horizontal = 10.dp, vertical = 4.dp))
}
