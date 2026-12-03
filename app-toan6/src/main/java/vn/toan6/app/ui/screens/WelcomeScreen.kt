package vn.toan6.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.toan6.app.R
import vn.toan6.app.ui.components.*
import vn.toan6.app.ui.theme.*

/** Màn hình Chào mừng, chỉ hiện ở lần đầu mở app. */
@Composable
fun WelcomeScreen(onStart: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Teal).testTag("welcome")) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            Landscape(Modifier.fillMaxSize())
            Text("T6.", style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp), color = Color.White,
                modifier = Modifier.statusBarsPadding().padding(start = 24.dp, top = 12.dp))
            Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp), verticalAlignment = Alignment.Bottom) {
                KidImage(180.dp)
                Spacer(Modifier.width(12.dp))
                Picture(R.drawable.pizza, 110.dp, Modifier.padding(bottom = 6.dp))
            }
        }
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 28.dp)) {
            Text("Học Toán 6", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Light), color = Color.White)
            Text("thật nhẹ nhàng", style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Spacer(Modifier.height(6.dp))
            Text("Làm bài, chấm ngay, xem lời giải từng bước. Không cần mạng.", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
            Spacer(Modifier.height(20.dp))
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(54.dp).testTag("start"), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Coral, contentColor = Color.White)) {
                Text("Bắt đầu học", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
