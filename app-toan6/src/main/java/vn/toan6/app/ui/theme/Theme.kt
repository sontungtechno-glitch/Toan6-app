package vn.toan6.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.toan6.app.R

/*
 * Giao diện "Vườn cầu vồng": trời xanh, mây trắng, cầu vồng, cây lớn lên theo bài làm.
 * Linh vật: Mầm (chậu cây biết cười) và các bạn thú (Cáo Cam...) ghé thăm vườn.
 */

// Bảng màu chính
val Sky = Color(0xFF3A8DDE)        // xanh trời: nút chính, tiêu đề câu
val SkyDeep = Color(0xFF2A6FB3)    // bóng dưới nút chính
val SkySoft = Color(0xFFE3F1FD)
val SkyTop = Color(0xFFD3EDFF)     // nền trời phía trên màn hình
val Leaf = Color(0xFF5CC46B)       // xanh lá: tiến độ, đúng
val LeafSoft = Color(0xFFE4F6E7)
val LeafDeep = Color(0xFF2F8A3E)
val Sun = Color(0xFFFFD23F)        // vàng nắng: sao, chuỗi ngày
val Coral = Color(0xFFFF8A65)      // cam san hô: Nộp bài, chậu của Mầm
val Ink = Color(0xFF23344A)
val InkSoft = Color(0xFF6B7C92)
val Paper = Color(0xFFF7FBFF)
val Line = Color(0xFFE3EEF8)

// Tên cũ, giữ để các màn hình khác dùng chung
val Blue = Sky
val BlueLight = Color(0xFF8CC4F2)
val BlueSoft = SkySoft
val Good = LeafDeep
val GoodSoft = Color(0xFFDCF7E2)
val Bad = Color(0xFFC62D44)
val BadSoft = Color(0xFFFFE3E8)
val Warn = Color(0xFFA15C00)
val WarnSoft = Color(0xFFFFF3CC)

val SkyBrush = Brush.verticalGradient(listOf(SkyTop, Paper))
val HeroBrush = Brush.verticalGradient(listOf(Color(0xFFBFE5FF), Color(0xFFEAF7FF)))

val Comfortaa = FontFamily(Font(R.font.comfortaa_medium, FontWeight.Medium), Font(R.font.comfortaa_bold, FontWeight.Bold))
val Nunito = FontFamily(
    Font(R.font.nunito_regular, FontWeight.Normal), Font(R.font.nunito_semibold, FontWeight.SemiBold),
    Font(R.font.nunito_bold, FontWeight.Bold), Font(R.font.nunito_extrabold, FontWeight.ExtraBold),
)

private val scheme = lightColorScheme(
    primary = Sky, onPrimary = Color.White, primaryContainer = SkySoft, onPrimaryContainer = Ink,
    secondary = Leaf, onSecondary = Color.White, secondaryContainer = LeafSoft, onSecondaryContainer = LeafDeep,
    tertiary = Coral, onTertiary = Color.White,
    background = Paper, surface = Color.White, onSurface = Ink, onBackground = Ink,
    surfaceVariant = Color(0xFFEEF5FC), onSurfaceVariant = InkSoft, outline = Color(0xFFC6D8EA),
)
private val typo = Typography(
    headlineMedium = TextStyle(fontFamily = Comfortaa, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, color = Ink),
    titleLarge = TextStyle(fontFamily = Comfortaa, fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, color = Ink),
    titleMedium = TextStyle(fontFamily = Comfortaa, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = Ink),
    bodyLarge = TextStyle(fontFamily = Nunito, fontSize = 17.sp, lineHeight = 26.sp, color = Ink),
    bodyMedium = TextStyle(fontFamily = Nunito, fontSize = 15.sp, lineHeight = 22.sp, color = Ink),
    labelLarge = TextStyle(fontFamily = Nunito, fontSize = 16.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(fontFamily = Nunito, fontSize = 13.sp, fontWeight = FontWeight.Bold),
)
private val shapes = Shapes(
    small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(26.dp),
)
val CardShape = RoundedCornerShape(24.dp)
val PillShape = RoundedCornerShape(50)

@Composable
fun Toan6Theme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = scheme, typography = typo, shapes = shapes, content = content)
