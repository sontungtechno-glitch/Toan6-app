package vn.toan6.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.toan6.app.Toan6App
import vn.toan6.app.data.SubmissionEntity
import vn.toan6.app.data.notebookOnly
import vn.toan6.app.ui.components.*
import vn.toan6.app.ui.finalScore
import vn.toan6.app.ui.results
import vn.toan6.app.ui.review
import vn.toan6.app.ui.theme.*

/** Tên dễ hiểu cho các lỗi mà bộ chấm nhận ra. */
private val mistakeNames = linkedMapOf(
    "not_simplified" to "Quên rút gọn phân số",
    "not_lcd" to "Chưa quy đồng về mẫu chung nhỏ nhất",
    "not_common_den" to "Chưa quy đồng mẫu số",
    "missing_unit" to "Thiếu đơn vị",
    "wrong_unit" to "Sai đơn vị",
    "wrong_form" to "Viết đáp số chưa đúng dạng",
    "sign" to "Nhầm dấu",
    "blank" to "Bỏ trống câu",
)

private data class Stats(
    val done: Int, val total: Int, val avg: Double?, val totalMillis: Long, val count: Int,
    val chapters: List<ChapterStat>, val review: List<Pair<SubmissionEntity, Double>>, val mistakes: List<Pair<String, Int>>,
)
private data class ChapterStat(val title: String, val lessons: List<LessonStat>) {
    val done get() = lessons.sumOf { it.done }; val total get() = lessons.sumOf { it.total }
}
private data class LessonStat(val id: String, val title: String, val done: Int, val total: Int, val avg: Double?)

private fun stats(app: Toan6App, subs: List<SubmissionEntity>): Stats {
    val latest = latestPerExercise(subs).associateBy { it.exerciseId }
    fun s10(s: SubmissionEntity) = s.score / s.maxScore * 10
    val chapters = app.content.chapters.map { ch ->
        ChapterStat(ch.chapter, ch.lessons.map { l ->
            val exs = l.exercises.filterNot { it.notebookOnly() }
            val mine = exs.mapNotNull { latest[it.id] }
            LessonStat(l.id, lessonTitle(l.id, l.title), mine.size, exs.size, if (mine.isEmpty()) null else mine.sumOf { s10(it) } / mine.size)
        })
    }
    val graded = latest.values.filter { it.maxScore > 0 }
    val mistakes = mutableMapOf<String, Int>()
    graded.forEach { s ->
        val rv = s.review()
        runCatching { s.results() }.getOrNull()?.items?.filter { it.max > 0 && it.finalScore(rv) < it.max - 1e-6 }?.forEach { r ->
            val key = if (r.answerText == "(bỏ trống)") "blank" else r.code
            if (key in mistakeNames) mistakes[key] = (mistakes[key] ?: 0) + 1
        }
    }
    return Stats(
        done = chapters.sumOf { it.done }, total = chapters.sumOf { it.total },
        avg = if (graded.isEmpty()) null else graded.sumOf { s10(it) } / graded.size,
        totalMillis = subs.sumOf { it.durationMillis }, count = subs.size, chapters = chapters,
        review = graded.map { it to s10(it) }.filter { it.second < 5.0 }.sortedBy { it.second }.take(8),
        mistakes = mistakes.entries.sortedByDescending { it.value }.map { mistakeNames[it.key]!! to it.value },
    )
}

/** Tab Tiến độ: tiến độ theo chương và bài, bài cần ôn lại, lỗi hay gặp. */
@Composable
fun ProgressScreen(app: Toan6App, onLesson: (String) -> Unit, onResult: (Long) -> Unit) {
    val subs by app.db.dao().allSubmissions().collectAsState(initial = emptyList())
    val st = remember(subs) { stats(app, subs) }
    var open by remember { mutableStateOf(setOf<Int>()) }
    LazyColumn(Modifier.fillMaxSize().background(Paper).testTag("progress"), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).background(Teal)
                .statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 20.dp)) {
                Text("Tiến độ học tập", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                Text("${st.done}/${st.total} bài đã làm", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                Spacer(Modifier.height(10.dp))
                Bar(if (st.total == 0) 0f else st.done.toFloat() / st.total, Color.White.copy(alpha = 0.35f), Color.White, 12.dp)
            }
        }
        item {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile3("Điểm TB", st.avg?.let { fmt(Math.round(it * 10) / 10.0) } ?: "–", WarnSoft, Warn, Modifier.weight(1f))
                Tile3("Lần nộp", "${st.count}", TealSoft, TealDeep, Modifier.weight(1f))
                Tile3("Thời gian", shortDuration(st.totalMillis), GoodSoft, Good, Modifier.weight(1f))
            }
        }
        if (st.count == 0) item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(CardShape).background(Color.White).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                KidImage(120.dp)
                Spacer(Modifier.height(8.dp))
                Text("Em chưa nộp bài nào", style = MaterialTheme.typography.titleMedium)
                Text("Làm và nộp bài đầu tiên, tiến độ của em sẽ hiện ở đây.", style = MaterialTheme.typography.bodyMedium, color = InkSoft)
            }
        }
        if (st.review.isNotEmpty()) {
            item { SectionTitle("Nên làm lại") }
            items(st.review) { (s, sc) ->
                val ex = app.content.exercise(s.exerciseId) ?: return@items
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(CardShape).background(Color.White)
                    .clickable { onResult(s.id) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(exTitle(ex.no), style = MaterialTheme.typography.labelLarge, color = Ink)
                        Text(app.content.lessonOf(ex.id)?.let { lessonTitle(it.id, it.title) } ?: "", style = MaterialTheme.typography.bodySmall,
                            color = InkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(fmt(Math.round(sc * 10) / 10.0), style = MaterialTheme.typography.titleLarge, color = Coral)
                    Text("/10", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = InkSoft)
                }
            }
        }
        if (st.mistakes.isNotEmpty()) {
            item { SectionTitle("Lỗi em hay gặp") }
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(CardShape).background(Color.White).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    st.mistakes.forEach { (name, n) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Pill("$n câu", BadSoft, Bad)
                        }
                    }
                }
            }
        }
        item { SectionTitle("Theo chương") }
        st.chapters.forEachIndexed { i, ch ->
            item {
                val isOpen = i in open
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(CardShape).background(Color.White)) {
                    Row(Modifier.fillMaxWidth().clickable { open = if (isOpen) open - i else open + i }.testTag("chapter:$i").padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(ch.title, style = MaterialTheme.typography.labelLarge, color = Ink)
                            Spacer(Modifier.height(6.dp))
                            Bar(if (ch.total == 0) 0f else ch.done.toFloat() / ch.total, TealSoft, Teal, 8.dp)
                            Text("${ch.done}/${ch.total} bài", style = MaterialTheme.typography.bodySmall, color = InkSoft, modifier = Modifier.padding(top = 4.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(if (isOpen) "Thu gọn" else "Xem bài", style = MaterialTheme.typography.labelMedium, color = TealDeep)
                    }
                    if (isOpen) ch.lessons.forEach { l ->
                        Row(Modifier.fillMaxWidth().clickable { onLesson(l.id) }.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(l.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                                Bar(if (l.total == 0) 0f else l.done.toFloat() / l.total, Line, if (l.done == l.total && l.total > 0) Coral else Teal, 6.dp)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(min = 56.dp)) {
                                Text("${l.done}/${l.total}", style = MaterialTheme.typography.labelMedium, color = InkSoft)
                                l.avg?.let { Text("${fmt(Math.round(it * 10) / 10.0)} điểm", style = MaterialTheme.typography.bodySmall, color = Coral) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(t: String) =
    Text(t, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 6.dp))

@Composable
private fun Bar(frac: Float, track: Color, fill: Color, h: androidx.compose.ui.unit.Dp) {
    Box(Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(50)).background(track)) {
        Box(Modifier.fillMaxWidth(frac.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(fill))
    }
}

@Composable
private fun Tile3(label: String, v: String, bg: Color, fg: Color, modifier: Modifier) {
    Column(modifier.background(bg, RoundedCornerShape(18.dp)).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(v, style = MaterialTheme.typography.titleLarge.copy(color = fg, fontWeight = FontWeight.ExtraBold), maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall.copy(color = fg, fontWeight = FontWeight.SemiBold))
    }
}

private fun shortDuration(ms: Long): String { val m = ms / 60000; return if (m >= 60) "${m / 60} giờ ${m % 60}" else "$m phút" }
