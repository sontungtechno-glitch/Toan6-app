package vn.toan6.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.toan6.app.Toan6App
import vn.toan6.app.data.notebookOnly
import vn.toan6.app.ui.components.*
import vn.toan6.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonScreen(app: Toan6App, lessonId: String, onBack: () -> Unit, onExercise: (String) -> Unit, onResult: (Long) -> Unit, onKnowledge: () -> Unit = {}) {
    val lesson = app.content.lesson(lessonId)!!
    val knowledge = remember(lessonId) { app.content.knowledgeOf(lessonId) }
    val subs by app.db.dao().allSubmissions().collectAsState(initial = emptyList())
    val inProgress by app.db.dao().inProgress().collectAsState(initial = emptyList())
    val latest = subs.groupBy { it.exerciseId }.mapValues { it.value.maxBy { s -> s.submittedAt } }
    Scaffold(topBar = {
        TopAppBar(title = { Text(lessonTitle(lesson.id, lesson.title), maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Paper))
    }, containerColor = Paper) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize().testTag("lesson"), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            knowledge?.let { k -> item(key = "knowledge") { KnowledgeEntryCard(k, onKnowledge) } }
            items(lesson.exercises) { ex ->
                val sub = latest[ex.id]
                Card(Modifier.fillMaxWidth().clickable { onExercise(ex.id) }.testTag("ex:${ex.no}"), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (ex.no.startsWith("TN")) "Trắc nghiệm ${ex.no.drop(2)}" else "Bài ${ex.no}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            when {
                                ex.notebookOnly() -> Chip("Làm vào vở", WarnSoft, Warn)
                                sub != null -> { val (bg, fg) = scoreColors(sub.score / sub.maxScore); Chip("Đã nộp · ${fmt(sub.score / sub.maxScore * 10)}/10", bg, fg) }
                                ex.id in inProgress -> Chip("Đang làm", WarnSoft, Warn)
                                else -> Chip("Chưa làm", Color(0xFFEDF2F8), Ink.copy(alpha = 0.7f))
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(ex.stem.replace(Regex("""\\frac\{(-?\d+)\}\{(-?\d+)\}"""), "$1/$2").replace("\\", ""), maxLines = 2, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium, color = Ink.copy(alpha = 0.8f))
                        if (sub != null) TextButton(onClick = { onResult(sub.id) }, contentPadding = PaddingValues(0.dp)) { Text("Xem kết quả và lời giải") }
                    }
                }
            }
        }
    }
}
