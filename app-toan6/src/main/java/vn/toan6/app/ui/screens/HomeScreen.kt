package vn.toan6.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.toan6.app.Toan6App
import vn.toan6.app.ui.pendingReview
import vn.toan6.app.data.notebookOnly
import vn.toan6.app.ui.components.*
import vn.toan6.app.ui.theme.*

@Composable
fun HomeScreen(app: Toan6App, onLesson: (String) -> Unit, onParent: () -> Unit, onExercise: (String) -> Unit = {}) {
    val profile by app.db.dao().profileFlow().collectAsState(initial = null)
    val subs by app.db.dao().allSubmissions().collectAsState(initial = emptyList())
    val lastDraft by app.db.dao().lastDraftExercise().collectAsState(initial = null)
    val doneIds = remember(subs) { subs.map { it.exerciseId }.toSet() }
    val pend = remember(subs) { subs.sumOf { it.pendingReview() } }
    val chapters = app.content.chapters
    val lessons = remember(chapters) { chapters.flatMap { it.lessons }.map { l -> l.copy(exercises = l.exercises.filterNot { it.notebookOnly() }) } }
    val total = lessons.sumOf { it.exercises.size }
    val done = lessons.sumOf { l -> l.exercises.count { it.id in doneIds } }
    val next = lessons.firstOrNull { l -> l.exercises.any { it.id !in doneIds } }
    val resume = lastDraft?.let { app.content.exercise(it) }
    LazyColumn(Modifier.fillMaxSize().background(Paper).testTag("home"), contentPadding = PaddingValues(bottom = 28.dp)) {
        item {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(52.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Xin chào" + (profile?.className?.let { " · Lớp $it" } ?: ""), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Light))
                    Text(profile?.name ?: "Bạn học lớp 6", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("greeting"))
                }
                Pill("$done/$total bài", Color.White, TealDeep)
            }
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 14.dp)) {
                Text("Khám phá", style = MaterialTheme.typography.headlineMedium)
                Text("Mỗi ngày một bài, giỏi Toán lúc nào không hay.", style = MaterialTheme.typography.bodyMedium, color = InkSoft)
            }
        }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                itemsIndexed(lessons) { i, l ->
                    val n = l.exercises.size; val d = l.exercises.count { it.id in doneIds }
                    val (art, bg) = lessonArt(i)
                    Box(Modifier.size(168.dp, 228.dp).shadow(8.dp, CardShape).clip(CardShape).background(bg).clickable { onLesson(l.id) }) {
                        if (i == 0) Landscape(Modifier.fillMaxSize())
                        Image(painterResource(art), contentDescription = null, modifier = Modifier.align(Alignment.TopCenter).padding(top = 30.dp).size(104.dp))
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.5f))))
                        Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                            Text(lessonTitle(l.id, l.title), color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("$d/$n bài đã làm", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        if (resume != null || next != null) item {
            // Có bài đang làm dở: mở thẳng bài đó. Nếu không: mở bài học đầu tiên còn bài chưa làm.
            val resumeLesson = resume?.let { app.content.lessonOf(it.id) }
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp).shadow(6.dp, CardShape).clip(CardShape).background(Color.White)
                .clickable { if (resume != null) onExercise(resume.id) else onLesson(next!!.id) }.testTag("continue").padding(14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                NumberTile(lessonCode((resumeLesson ?: next)!!.id), if (resume != null) Coral else Teal)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    if (resume != null) {
                        Text("Làm tiếp ${exTitle(resume.no)}", style = MaterialTheme.typography.labelLarge, color = Ink)
                        Text("Bài đang làm dở, đã tự động lưu", style = MaterialTheme.typography.bodySmall, color = InkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else {
                        Text("Học tiếp", style = MaterialTheme.typography.labelLarge, color = Ink)
                        Text(lessonTitle(next!!.id, next.title), style = MaterialTheme.typography.bodySmall, color = InkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Coral)
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp).clip(CardShape).background(Ink)
                .clickable(onClick = onParent).testTag("parentCorner").padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).background(Coral), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Góc phụ huynh", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    Text(if (pend > 0) "$pend câu đang chờ chấm · báo cáo PDF" else "Chấm bài, lịch sử và báo cáo PDF", style = MaterialTheme.typography.bodySmall, color = TealSoft)
                }
                if (pend > 0) Pill("$pend", Coral, Color.White)
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.White)
            }
        }
        chapters.forEach { ch ->
            item { Text(ch.chapter, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 20.dp, top = 22.dp, bottom = 8.dp)) }
            items(ch.lessons.map { l -> l.copy(exercises = l.exercises.filterNot { it.notebookOnly() }) }) { l ->
                val n = l.exercises.size; val d = l.exercises.count { it.id in doneIds }
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp).clip(CardShape).background(Color.White)
                    .clickable { onLesson(l.id) }.testTag("lesson:${l.id}").padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    NumberTile(lessonCode(l.id), if (n > 0 && d == n) Coral else Teal)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(lessonTitle(l.id, l.title), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                        Text("$d/$n bài đã làm", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                    }
                    Spacer(Modifier.width(8.dp))
                    when {
                        n > 0 && d == n -> Pill("Xong", Coral, Color.White)
                        d > 0 -> Pill("${d * 100 / n}%", TealSoft, TealDeep)
                        else -> Pill("Mới", Paper, InkSoft)
                    }
                }
            }
        }
        item {
            Text("Bản xem thử ${app.versionName.substringBefore("-")} · Nội dung offline, không dùng AI khi học sinh làm bài.", style = MaterialTheme.typography.bodySmall,
                color = InkSoft, modifier = Modifier.padding(20.dp).navigationBarsPadding())
        }
    }
}

@Composable
fun NumberTile(text: String, bg: Color) {
    Box(Modifier.size(44.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).background(bg), contentAlignment = Alignment.Center) {
        Text(text, color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold))
    }
}

fun lessonCode(id: String): String = id.substringAfterLast('.').let { if (it.startsWith("L")) it.drop(1) else "ÔT" }

fun lessonTitle(id: String, title: String): String {
    val code = id.substringAfterLast('.')
    return if (code.startsWith("L")) "Bài ${code.drop(1)}. $title" else title.ifEmpty { "Ôn tập chương" }
}
