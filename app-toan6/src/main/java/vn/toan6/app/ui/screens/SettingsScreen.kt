package vn.toan6.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import vn.toan6.app.Toan6App
import vn.toan6.app.ui.components.*
import vn.toan6.app.ui.theme.*

/** Tab Cài đặt: cỡ chữ, hồ sơ và mã PIN (cần PIN), giới thiệu và quyền riêng tư. */
@Composable
fun SettingsScreen(app: Toan6App, onProfile: () -> Unit) {
    val profile by app.db.dao().profileFlow().collectAsState(initial = null)
    Column(Modifier.fillMaxSize().background(Paper).verticalScroll(rememberScrollState()).testTag("settings")) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).background(Teal)
            .statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 20.dp)) {
            Text("Cài đặt", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            profile?.let { Text("${it.name} · Lớp ${it.className}", style = MaterialTheme.typography.bodyMedium, color = Color.White) }
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = CardShape) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Cỡ chữ", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Toan6App.FONT_SCALES.forEach { (label, k) ->
                            val on = app.fontScale == k
                            Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
                                color = if (on) Color.White else TealDeep,
                                modifier = Modifier.weight(1f).clip(PillShape).background(if (on) Teal else TealSoft)
                                    .clickable { app.updateFontScale(k) }.testTag("font:$label").padding(vertical = 12.dp))
                        }
                    }
                    Text("Đề bài: Tính 1/2 + 1/3 rồi rút gọn kết quả.", style = MaterialTheme.typography.bodyLarge)
                    MathText("\\frac{1}{2} + \\frac{1}{3} = \\frac{5}{6}")
                }
            }
            Row(Modifier.fillMaxWidth().clip(CardShape).background(Color.White).clickable(onClick = onProfile).testTag("settingsProfile").padding(16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Lock, null, tint = Coral)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Hồ sơ học sinh và mã PIN", style = MaterialTheme.typography.labelLarge, color = Ink)
                    Text("Cần mã PIN phụ huynh", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = InkSoft)
            }
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = CardShape, border = BorderStroke(0.dp, Color.Transparent)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Giới thiệu", style = MaterialTheme.typography.titleMedium)
                    Text("Giải bài tập Toán 6, Tập 2 (Kết nối tri thức). Bản xem thử ${app.versionName}.", style = MaterialTheme.typography.bodyMedium)
                    Text("Quyền riêng tư", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
                    Text("App chạy hoàn toàn trên máy, không cần mạng. Tên, lớp và bài làm của em chỉ lưu trong điện thoại này, " +
                        "không gửi đi đâu. Báo cáo PDF chỉ rời máy khi phụ huynh tự bấm Chia sẻ.", style = MaterialTheme.typography.bodyMedium, color = InkSoft)
                }
            }
        }
    }
}
