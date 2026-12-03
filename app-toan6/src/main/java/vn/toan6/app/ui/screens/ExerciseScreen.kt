package vn.toan6.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import vn.toan6.app.ui.ExerciseViewModel
import vn.toan6.app.ui.components.*
import vn.toan6.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseScreen(vm: ExerciseViewModel, onBack: () -> Unit, onSubmitted: (Long) -> Unit) {
    val ex = vm.exercise
    var confirm by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val scope = rememberCoroutineScope()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Column { Text(if (ex.no.startsWith("TN")) "Trắc nghiệm ${ex.no.drop(2)}" else "Bài ${ex.no}", style = MaterialTheme.typography.titleMedium)
                    Text("Thời gian: ${duration(now - vm.startedAt)} · Tự động lưu", style = MaterialTheme.typography.bodyMedium, color = InkSoft) } },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") } },
                actions = { Button(onClick = { confirm = true }, modifier = Modifier.padding(end = 8.dp).testTag("submit"), shape = PillShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Coral, contentColor = Color.White)) { Text("Nộp bài", style = MaterialTheme.typography.labelLarge) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SkyTop))
        },
        bottomBar = { if (vm.focus.value != null) MathKeypad(onKey = vm::key) },
        containerColor = Paper,
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).testTag("exercise"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = CardShape, border = BorderStroke(2.dp, Line)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MathText(ex.stem)
                    ex.math?.let { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { MathText(it) } }
                    ex.diagram?.let { DiagramImage(it) }
                    ex.text?.let { MathText(it) }
                }
            }
            if (vm.loaded.value) ex.items.forEach { item ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = CardShape, border = BorderStroke(2.dp, Line)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (item.label != null || item.prompt != null) Row(verticalAlignment = Alignment.CenterVertically) {
                            item.label?.let { Text("$it) ", style = MaterialTheme.typography.titleMedium, color = Sky) }
                            item.prompt?.let { MathText(it) }
                        }
                        ItemInput(item, vm)
                        if (item.workArea) {
                            OutlinedTextField(value = vm.state(item.id).work, onValueChange = { t -> vm.update(item.id) { it.copy(work = t) } },
                                label = { Text("Trình bày lời giải (phụ huynh xem lại)") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                        }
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
            text = { Text(if (missing > 0) "Còn $missing/${ex.items.size} câu chưa làm. Sau khi nộp em sẽ xem được điểm và lời giải chi tiết." else "Em đã làm đủ ${ex.items.size} câu. Sau khi nộp em sẽ xem được điểm và lời giải chi tiết.") },
            confirmButton = { Button(onClick = { confirm = false; scope.launch { val id = vm.submit(); withContext(Dispatchers.Main) { onSubmitted(id) } } }, modifier = Modifier.testTag("confirm")) { Text("Nộp bài") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Làm tiếp") } })
    }
}
