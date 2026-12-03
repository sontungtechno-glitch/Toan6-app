package vn.toan6.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.toan6.app.R

/*
 * Giao diện minh hoạ phẳng, bảng màu "Ngọc lam và san hô".
 * Tranh phẳng lớn (học sinh, đồi núi tam giác, bánh phân số), chữ kiểu nhẹ + đậm.
 */

// Bảng màu chính
val Teal = Color(0xFF2FB5B0)       // màu chủ đạo: đầu trang, nền tranh
val TealDeep = Color(0xFF13706B)
val TealSoft = Color(0xFFD4F1EC)   // phím phụ, gợi ý
val Coral = Color(0xFFFF6B6B)      // nút chính, điểm nhấn
val CoralDeep = Color(0xFFE65E51)
val Sun = Color(0xFFFFD166)        // sao, phần thưởng
val Ink = Color(0xFF103F43)
val InkSoft = Color(0xFF5E7C7E)
val Paper = Color(0xFFEFFAF8)
val Line = Color(0xFFDDEEEA)

// Tên cũ, giữ để các màn hình khác dùng chung
val Blue = Teal
val BlueLight = Color(0xFF93DAD1)
val BlueSoft = TealSoft
val Good = Color(0xFF1D7A46)
val GoodSoft = Color(0xFFDCF5E5)
val Bad = Color(0xFFC62D44)
val BadSoft = Color(0xFFFFE3E6)
val Warn = Color(0xFF8A5A00)
val WarnSoft = Color(0xFFFFF1C9)

val BeVietnam = FontFamily(
    Font(R.font.be_vietnam_pro_light, FontWeight.Light), Font(R.font.be_vietnam_pro_regular, FontWeight.Normal),
    Font(R.font.be_vietnam_pro_semibold, FontWeight.SemiBold), Font(R.font.be_vietnam_pro_bold, FontWeight.Bold),
    Font(R.font.be_vietnam_pro_extrabold, FontWeight.ExtraBold),
)

private val scheme = lightColorScheme(
    primary = Coral, onPrimary = Color.White, primaryContainer = TealSoft, onPrimaryContainer = Ink,
    secondary = Teal, onSecondary = Color.White, secondaryContainer = TealSoft, onSecondaryContainer = TealDeep,
    tertiary = Sun, onTertiary = Ink,
    background = Paper, surface = Color.White, onSurface = Ink, onBackground = Ink,
    surfaceVariant = Color(0xFFE6F4F1), onSurfaceVariant = InkSoft, outline = Color(0xFFBFDCD7),
)
private fun t(size: Int, line: Int, w: FontWeight = FontWeight.Normal, color: Color = Ink) =
    TextStyle(fontFamily = BeVietnam, fontSize = size.sp, lineHeight = line.sp, fontWeight = w, color = color)
private val typo = Typography(
    displaySmall = t(40, 44, FontWeight.ExtraBold),
    headlineMedium = t(26, 32, FontWeight.ExtraBold),
    headlineSmall = t(22, 28, FontWeight.ExtraBold),
    titleLarge = t(20, 26, FontWeight.Bold),
    titleMedium = t(17, 24, FontWeight.Bold),
    bodyLarge = t(17, 26),
    bodyMedium = t(15, 22),
    bodySmall = t(13, 18),
    labelLarge = t(15, 20, FontWeight.Bold, Color.Unspecified),
    labelMedium = t(13, 18, FontWeight.Bold, Color.Unspecified),
)
private val shapes = Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(22.dp))
val CardShape = RoundedCornerShape(22.dp)
val PillShape = RoundedCornerShape(50)

@Composable
fun Toan6Theme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = scheme, typography = typo, shapes = shapes, content = content)
