package vn.toan6.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import vn.toan6.app.Toan6App
import vn.toan6.app.ui.theme.*

@Composable
fun HomeScreen(app: Toan6App, onLesson: (String) -> Unit) {
    val subs by app.db.dao().allSubmissions().collectAsState(initial = emptyList())
    val doneIds = subs.map { it.exerciseId }.toSet()
    val chapters = app.content.chapters
    LazyColumn(Modifier.fillMaxSize().background(Paper).testTag("home"), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Column(Modifier.fillMaxWidth().background(Blue).statusBarsPadding().padding(20.dp)) {
                Text("Giải bài tập Toán 6", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(chapters.first().book, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
                Spacer(Modifier.height(14.dp))
                val total = chapters.sumOf { c -> c.lessons.sumOf { it.exercises.size } }
                val done = chapters.sumOf { c -> c.lessons.sumOf { l -> l.exercises.count { it.id in doneIds } } }
                Text("Đã làm $done/$total bài tập", color = Color.White, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(progress = { if (total == 0) 0f else done.toFloat() / total }, modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = Color.White, trackColor = Color.White.copy(alpha = 0.3f))
            }
        }
        chapters.forEach { ch ->
            item { Text(ch.chapter, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 8.dp)) }
            items(ch.lessons) { l ->
                val n = l.exercises.size; val d = l.exercises.count { it.id in doneIds }
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp).clickable { onLesson(l.id) }.testTag("lesson:${l.id}"),
                    colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).background(BlueSoft, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                            Text(l.id.substringAfterLast('.').let { if (it.startsWith("L")) it.drop(1) else "ÔT" }, color = Blue, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(lessonTitle(l.id, l.title), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                            Text("$d/$n bài đã làm", style = MaterialTheme.typography.bodyMedium, color = Ink.copy(alpha = 0.7f))
                        }
                        CircularProgressIndicator(progress = { if (n == 0) 0f else d.toFloat() / n }, modifier = Modifier.size(28.dp), strokeWidth = 4.dp, trackColor = BlueSoft)
                    }
                }
            }
        }
        item {
            Text("Bản xem thử 0.1 · Nội dung offline, không dùng AI khi học sinh làm bài.", style = MaterialTheme.typography.bodyMedium,
                color = Ink.copy(alpha = 0.55f), modifier = Modifier.padding(20.dp))
        }
    }
}

fun lessonTitle(id: String, title: String): String {
    val code = id.substringAfterLast('.')
    return if (code.startsWith("L")) "Bài ${code.drop(1)}. $title" else title.ifEmpty { "Ôn tập chương" }
}
