package vn.toan6.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.toan6.app.Toan6App
import vn.toan6.app.data.Pin
import vn.toan6.app.data.ProfileEntity
import vn.toan6.app.ui.components.*
import vn.toan6.app.ui.theme.*

/**
 * Tạo hồ sơ lần đầu (edit = false) hoặc sửa hồ sơ, đổi mã PIN (edit = true, đã qua cửa PIN phụ huynh).
 */
@Composable
fun ProfileScreen(app: Toan6App, edit: Boolean, onDone: () -> Unit, onBack: (() -> Unit)? = null) {
    val dao = app.db.dao()
    var old by remember { mutableStateOf<ProfileEntity?>(null) }
    var name by remember { mutableStateOf("") }
    var cls by remember { mutableStateOf("6") }
    var pin by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { dao.profile() }?.let { old = it; name = it.name; cls = it.className }
    }
    Column(Modifier.fillMaxSize().background(Teal).verticalScroll(rememberScrollState()).testTag("profile")) {
        Box(Modifier.fillMaxWidth().height(250.dp)) {
            Landscape(Modifier.fillMaxSize())
            KidImage(170.dp, Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp))
            if (onBack != null) IconButton(onClick = onBack, modifier = Modifier.statusBarsPadding()) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = Ink) }
        }
        Column(Modifier.offset(y = (-24).dp).fillMaxWidth().clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).background(Paper)
            .padding(horizontal = 22.dp, vertical = 22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (edit) "Hồ sơ và mã PIN" else "Chào bạn mới!", style = MaterialTheme.typography.headlineSmall)
            Text(if (edit) "Sửa tên, lớp hoặc đổi mã PIN của phụ huynh." else "Nhập tên của em, rồi nhờ bố mẹ đặt mã PIN 4 số. Mã PIN dùng để phụ huynh chấm bài và xem báo cáo.",
                style = MaterialTheme.typography.bodyMedium, color = InkSoft)
            OutlinedTextField(name, { name = it.take(40) }, label = { Text("Tên học sinh") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("f:name"), shape = RoundedCornerShape(16.dp))
            OutlinedTextField(cls, { cls = it.take(10) }, label = { Text("Lớp") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("f:class"), shape = RoundedCornerShape(16.dp))
            Text(if (edit) "Mã PIN mới (để trống nếu giữ mã cũ)" else "Mã PIN phụ huynh", style = MaterialTheme.typography.labelLarge, color = TealDeep,
                modifier = Modifier.padding(top = 6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PinField(pin, { pin = it }, "Mã PIN 4 số", Modifier.weight(1f).testTag("f:pin"))
                PinField(pin2, { pin2 = it }, "Nhập lại", Modifier.weight(1f).testTag("f:pin2"))
            }
            error?.let { Text(it, color = Bad, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("profileError")) }
            Button(onClick = {
                val n = name.trim(); val c = cls.trim()
                error = when {
                    n.isEmpty() -> "Em hãy nhập tên nhé."
                    c.isEmpty() -> "Em hãy nhập lớp nhé."
                    !edit && !Pin.valid(pin) -> "Mã PIN gồm đúng 4 chữ số."
                    edit && pin.isNotEmpty() && !Pin.valid(pin) -> "Mã PIN gồm đúng 4 chữ số."
                    pin != pin2 -> "Hai lần nhập mã PIN chưa giống nhau."
                    else -> null
                }
                if (error == null) scope.launch {
                    val o = old
                    val p = if (pin.isNotEmpty() || o == null) { val salt = Pin.newSalt(); ProfileEntity(1, n, c, Pin.hash(pin, salt), salt, o?.createdAt ?: System.currentTimeMillis()) }
                            else o!!.copy(name = n, className = c)
                    withContext(Dispatchers.IO) { dao.saveProfile(p) }
                    withContext(Dispatchers.Main) { if (!edit) app.lockParent(); onDone() }
                }
            }, modifier = Modifier.fillMaxWidth().height(54.dp).testTag("saveProfile"), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Coral)) {
                Text(if (edit) "Lưu thay đổi" else "Bắt đầu học", style = MaterialTheme.typography.labelLarge)
            }
            Text("Tên và mã PIN chỉ lưu trên máy này, không gửi đi đâu.", style = MaterialTheme.typography.bodySmall, color = InkSoft)
            Spacer(Modifier.navigationBarsPadding().imePadding())
        }
    }
}

@Composable
private fun PinField(v: String, on: (String) -> Unit, label: String, modifier: Modifier) =
    OutlinedTextField(v, { t -> on(t.filter { it.isDigit() }.take(4)) }, label = { Text(label) }, singleLine = true, modifier = modifier,
        shape = RoundedCornerShape(16.dp), visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
