package vn.toan6.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import vn.toan6.app.ui.ExerciseViewModel
import vn.toan6.app.data.isNotebook
import vn.toan6.app.data.isInteractive
import vn.toan6.app.data.notebookOnly
import vn.toan6.app.ui.components.*
import vn.toan6.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseScreen(vm: ExerciseViewModel, onBack: () -> Unit, onSubmitted: (Long) -> Unit, onModel: (String) -> Unit = {}, onKnowledge: (() -> Unit)? = null) {
    val notebookOnly = vm.exercise.notebookOnly()
    val ex = vm.exercise
    var confirm by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val scope = rememberCoroutineScope()
    Scaffold(
        topBar = {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).background(Teal)) {
                Landscape(Modifier.matchParentSize(), alpha = 0.45f)
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = Color.White) }
                    Column(Modifier.weight(1f)) {
                        Text(if (ex.no.startsWith("TN")) "Trắc nghiệm ${ex.no.drop(2)}" else "Bài ${ex.no}", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                        Text("${duration(now - vm.startedAt)} · tự động lưu", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Light), color = Color.White)
                    }
                    onKnowledge?.let { open ->
                        IconButton(onClick = open, modifier = Modifier.testTag("openKnowledge")) {
                            Icon(Icons.Outlined.Lightbulb, "Kiến thức cần nhớ", tint = Color.White)
                        }
                    }
                    Button(onClick = { if (notebookOnly) onModel(ex.id) else confirm = true }, modifier = Modifier.testTag("submit"), shape = PillShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Coral, contentColor = Color.White)) { Text(if (notebookOnly) "Lời giải mẫu" else "Nộp bài", style = MaterialTheme.typography.labelLarge) }
                }
            }
        },
        bottomBar = { if (vm.focus.value != null) MathKeypad(onKey = vm::key, hasNext = vm.nextSlot() != null) },
        containerColor = Paper,
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).testTag("exercise"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = CardShape, elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MathText(ex.stem)
                    ex.math?.let { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { MathText(it) } }
                    ex.diagram?.let { DiagramImage(it) }
                    ex.text?.let { MathText(it) }
                }
            }
            if (vm.loaded.value) ex.items.forEach { item ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = CardShape, elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (item.label != null || item.prompt != null) Row(verticalAlignment = Alignment.CenterVertically) {
                            item.label?.let { Text("$it) ", style = MaterialTheme.typography.titleMedium, color = Coral) }
                            item.prompt?.let { MathText(it) }
                        }
                        ItemInput(item, vm)
                        if (!item.isNotebook() && !item.isInteractive()) WorkArea(vm, item)
                    }
                }
            }
            Spacer(Modifier.height(if (vm.focus.value != null) 8.dp else 40.dp))
        }
    }
    if (confirm) {
        val missing = vm.unanswered()
        AlertDialog(onDismissRequest = { confirm = false },
            title = { Text("Nộp bài?") },
            text = { Text(if (missing > 0) "Còn $missing/${vm.gradedCount()} câu chưa làm. Sau khi nộp em sẽ xem được điểm và lời giải chi tiết." else "Em đã làm đủ ${vm.gradedCount()} câu. Sau khi nộp em sẽ xem được điểm và lời giải chi tiết.") },
            confirmButton = { Button(onClick = { confirm = false; scope.launch { val id = vm.submit(); withContext(Dispatchers.Main) { onSubmitted(id) } } }, modifier = Modifier.testTag("confirm")) { Text("Nộp bài") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Làm tiếp") } })
    }
}

/** Phần trình bày: viết tay (mặc định với câu cần trình bày) hoặc gõ chữ. */
@Composable
private fun WorkArea(vm: ExerciseViewModel, item: vn.toan6.core.content.Item) {
    val st = vm.state(item.id)
    var mode by rememberSaveable(item.id) {
        mutableStateOf(when { st.ink.isNotEmpty() -> "ink"; st.work.isNotBlank() -> "text"; item.workArea -> "ink"; else -> "none" })
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(if (item.workArea) "Trình bày lời giải" else "Nháp", style = MaterialTheme.typography.labelLarge, color = TealDeep, modifier = Modifier.weight(1f))
        ModeChip("Viết tay", mode == "ink", Modifier.testTag("mode:ink:${item.id}")) { mode = if (mode == "ink" && !item.workArea) "none" else "ink" }
        ModeChip("Gõ chữ", mode == "text", Modifier.testTag("mode:text:${item.id}")) { mode = if (mode == "text" && !item.workArea) "none" else "text" }
    }
    when (mode) {
        "ink" -> InkPad(st.ink, { ink -> vm.update(item.id) { it.copy(ink = ink) } }, tag = "ink:${item.id}")
        "text" -> OutlinedTextField(value = st.work, onValueChange = { t -> vm.update(item.id) { it.copy(work = t) } },
            label = { Text(if (item.workArea) "Trình bày lời giải (phụ huynh xem lại)" else "Nháp") }, minLines = 3, modifier = Modifier.fillMaxWidth())
    }
    if (item.workArea) Text("Phụ huynh sẽ xem phần trình bày và chấm lại câu này.", style = MaterialTheme.typography.bodySmall, color = InkSoft)
}

@Composable
private fun ModeChip(text: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    // Vùng chạm cao 44dp cho ngón tay học sinh, nhìn vẫn là viên thuốc gọn
    Box(modifier.heightIn(min = 44.dp).clip(PillShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = if (on) Color.White else TealDeep,
            modifier = Modifier.clip(PillShape).background(if (on) Teal else TealSoft).padding(horizontal = 14.dp, vertical = 8.dp))
    }
}
