package vn.toan6.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import vn.toan6.app.Toan6App
import vn.toan6.app.ui.components.*
import vn.toan6.app.ui.theme.*

@Composable
fun HomeScreen(app: Toan6App, onLesson: (String) -> Unit) {
    val subs by app.db.dao().allSubmissions().collectAsState(initial = emptyList())
    val doneIds = subs.map { it.exerciseId }.toSet()
    val chapters = app.content.chapters
    val total = chapters.sumOf { c -> c.lessons.sumOf { it.exercises.size } }
    val done = chapters.sumOf { c -> c.lessons.sumOf { l -> l.exercises.count { it.id in doneIds } } }
    val p = if (total == 0) 0f else done.toFloat() / total
    LazyColumn(Modifier.fillMaxSize().background(Paper).testTag("home"), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Box(Modifier.fillMaxWidth().background(SkyBrush)) {
                Cloud(64.dp, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 6.dp, start = 40.dp))
                Cloud(40.dp, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 44.dp, end = 70.dp))
                Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Chào em!", style = MaterialTheme.typography.headlineMedium)
                            Text("Hôm nay trời nắng đẹp, mình cùng học nhé", style = MaterialTheme.typography.bodyMedium, color = InkSoft)
                        }
                        MascotImage(Mascot.Mam, 68.dp)
                    }
                    Spacer(Modifier.height(16.dp))
                    SkyCard {
                        Text("Vườn Toán 6 của em", style = MaterialTheme.typography.titleLarge)
                        Text(chapters.first().book, style = MaterialTheme.typography.bodyMedium, color = InkSoft)
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Pill("Đã làm $done/$total bài", Color.White, LeafDeep)
                            Spacer(Modifier.width(8.dp))
                            Text(plantStage(p), style = MaterialTheme.typography.labelMedium, color = Ink)
                        }
                        Spacer(Modifier.height(10.dp))
                        LeafBar(p, Modifier.fillMaxWidth(0.62f))
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }
        chapters.forEach { ch ->
            item { Text(ch.chapter, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 8.dp)) }
            items(ch.lessons) { l ->
                val n = l.exercises.size; val d = l.exercises.count { it.id in doneIds }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp).clip(CardShape).background(Color.White)
                    .border(2.dp, Line, CardShape).clickable { onLesson(l.id) }.testTag("lesson:${l.id}").padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    LessonBadge(l.id.substringAfterLast('.').let { if (it.startsWith("L")) it.drop(1) else "ÔT" }, done = n > 0 && d == n)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(lessonTitle(l.id, l.title), style = MaterialTheme.typography.bodyLarge.copy(fontFamily = Nunito, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
                        Text("$d/$n bài đã làm", style = MaterialTheme.typography.bodyMedium, color = InkSoft)
                    }
                    Spacer(Modifier.width(8.dp))
                    when {
                        n > 0 && d == n -> Pill("Xong", Leaf, Color.White)
                        d > 0 -> Pill("${d * 100 / n}%", LeafSoft, LeafDeep)
                        else -> Pill("Mới", SkySoft, Sky)
                    }
                }
            }
        }
        item {
            Text("Bản xem thử 0.1 · Nội dung offline, không dùng AI khi học sinh làm bài.", style = MaterialTheme.typography.bodyMedium,
                color = InkSoft, modifier = Modifier.padding(20.dp))
        }
    }
}

fun lessonTitle(id: String, title: String): String {
    val code = id.substringAfterLast('.')
    return if (code.startsWith("L")) "Bài ${code.drop(1)}. $title" else title.ifEmpty { "Ôn tập chương" }
}
