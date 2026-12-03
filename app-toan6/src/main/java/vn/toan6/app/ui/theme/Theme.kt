package vn.toan6.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Blue = Color(0xFF1C7ED6)
val BlueLight = Color(0xFF74C0FC)
val BlueSoft = Color(0xFFD0EBFF)
val Ink = Color(0xFF1F3A5F)
val Paper = Color(0xFFF5F8FC)
val Good = Color(0xFF2B8A3E)
val GoodSoft = Color(0xFFD3F9D8)
val Bad = Color(0xFFC92A2A)
val BadSoft = Color(0xFFFFE3E3)
val Warn = Color(0xFFE67700)
val WarnSoft = Color(0xFFFFF3BF)

private val scheme = lightColorScheme(
    primary = Blue, onPrimary = Color.White, primaryContainer = BlueSoft, onPrimaryContainer = Ink,
    secondary = Ink, background = Paper, surface = Color.White, onSurface = Ink, onBackground = Ink,
    surfaceVariant = Color(0xFFEDF2F8), outline = Color(0xFFB8C6D6),
)
private val typo = Typography(
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink),
    titleMedium = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Ink),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 26.sp, color = Ink),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, color = Ink),
    labelLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun Toan6Theme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = scheme, typography = typo, content = content)
