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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.toan6.app.R
import vn.toan6.app.Toan6App
import vn.toan6.app.data.SubmissionEntity
import vn.toan6.app.ui.SubmissionResults
import vn.toan6.app.ui.finalScore
import vn.toan6.app.ui.review
import vn.toan6.app.ui.components.*
import vn.toan6.app.ui.json
import vn.toan6.app.ui.theme.*

@Composable
fun rememberSubmission(app: Toan6App, id: Long): Pair<SubmissionEntity, SubmissionResults>? {
    var data by remember { mutableStateOf<Pair<SubmissionEntity, SubmissionResults>?>(null) }
    LaunchedEffect(id) {
        data = withContext(Dispatchers.IO) { app.db.dao().submission(id) }?.let { it to json.decodeFromString(SubmissionResults.serializer(), it.resultsJson) }
    }
    return data
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultScreen(app: Toan6App, submissionId: Long, onBack: () -> Unit, onSolution: (Long) -> Unit, onRetry: (String) -> Unit, onNext: (String) -> Unit = {}) {
    val d = rememberSubmission(app, submissionId) ?: return
    val (sub, res) = d
    val ex = app.content.exercise(sub.exerciseId)!!
    val rv = remember(sub.reviewJson) { sub.review() }
    val graded = res.items.filter { it.max > 0 }
    val n = graded.size
    val correct = graded.count { it.finalScore(rv) >= 0.999 }; val wrong = graded.count { it.finalScore(rv) == 0.0 }; val partial = n - correct - wrong
    val check = res.items.count { it.needsParent && rv?.items?.containsKey(it.itemId) != true }
    val answered = graded.count { it.answerText != "(bỏ trống)" }
    val s10 = sub.score / sub.maxScore * 10
    val stars = when { s10 >= 9.99 -> 3; s10 >= 7 -> 2; s10 >= 4 -> 1; else -> 0 }
    Column(Modifier.fillMaxSize().background(Teal).verticalScroll(rememberScrollState()).testTag("result")) {
        Box(Modifier.fillMaxWidth().height(320.dp)) {
            Landscape(Modifier.fillMaxSize())
            KidImage(190.dp, Modifier.align(Alignment.BottomCenter).padding(bottom = 30.dp))
            Picture(R.drawable.sao, 26.dp, Modifier.align(Alignment.CenterStart).padding(start = 64.dp))
            Picture(R.drawable.sao, 20.dp, Modifier.align(Alignment.TopEnd).padding(top = 120.dp, end = 70.dp))
            Row(Modifier.statusBarsPadding().padding(start = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = Ink) }
                Text("Kết quả · " + if (ex.no.startsWith("TN")) "Trắc nghiệm ${ex.no.drop(2)}" else "Bài ${ex.no}", style = MaterialTheme.typography.titleMedium)
            }
        }
        Column(Modifier.offset(y = (-28).dp).fillMaxWidth().clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).background(Paper)
            .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(when (stars) { 3 -> "Xuất sắc"; 2 -> "Làm tốt lắm"; 1 -> "Cố lên nhé"; else -> "Đừng nản nhé" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Light))
                    Text(when (stars) { 3 -> "Trọn điểm!"; 2 -> "Gần trọn rồi!"; 1 -> "Sắp được rồi!"; else -> "Xem lời giải nào!" }, style = MaterialTheme.typography.headlineSmall)
                }
                Text(fmt(s10), style = MaterialTheme.typography.displaySmall.copy(fontSize = 48.sp, lineHeight = 50.sp), color = Coral)
                Text("/10", style = MaterialTheme.typography.titleMedium, color = InkSoft, modifier = Modifier.padding(bottom = 6.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Stars(stars); Spacer(Modifier.width(10.dp))
                Text("Thời gian: ${duration(sub.durationMillis)}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("Đúng", "$correct", GoodSoft, Good, Modifier.weight(1f)); Stat("Một phần", "$partial", WarnSoft, Warn, Modifier.weight(1f))
                Stat("Sai", "$wrong", BadSoft, Bad, Modifier.weight(1f)); Stat("Cần PH xem", "$check", TealSoft, TealDeep, Modifier.weight(1f))
            }
            Text("Hoàn thành $answered/$n câu", style = MaterialTheme.typography.bodySmall, color = InkSoft)
            res.items.forEach { r ->
                val item = ex.items.first { it.id == r.itemId }
                val fin = r.finalScore(rv); val pr = rv?.items?.get(r.itemId)
                val (bg, fg) = scoreColors(fin)
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = CardShape, elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(item.label?.let { "Câu $it)" } ?: "Câu trả lời", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            if (r.max == 0.0) Chip("Làm vào vở", WarnSoft, Warn) else Chip(if (fin >= 0.999) "Đúng" else if (fin > 0) "Đúng một phần" else "Chưa đúng", bg, fg)
                        }
                        Row { Text("Bài làm: ", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold); MathText(slashToLatex(r.answerText), style = MaterialTheme.typography.bodyMedium) }
                        AnswerVisual(item, r.state)
                        if (r.max > 0) Text(r.feedback + "  (${fmt(r.score)}/1 điểm)", style = MaterialTheme.typography.bodyMedium, color = fg)
                        else Text("Em và bố mẹ kiểm tra bài này trên vở, rồi xem lời giải mẫu.", style = MaterialTheme.typography.bodyMedium, color = Warn)
                        if (r.state.ink.isNotEmpty()) InkView(r.state.ink)
                        if (pr != null) Text("Phụ huynh chấm: ${fmt(pr.score)}/1" + (if (pr.comment.isNotBlank()) " · ${pr.comment}" else ""), style = MaterialTheme.typography.bodyMedium, color = Coral)
                        else if (r.needsParent) Text("Phần trình bày đang chờ phụ huynh chấm.", style = MaterialTheme.typography.bodyMedium, color = TealDeep)
                    }
                }
            }
            Button(onClick = { onSolution(submissionId) }, modifier = Modifier.fillMaxWidth().height(54.dp).testTag("solution"), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Coral)) { Text("Xem lời giải chi tiết", style = MaterialTheme.typography.labelLarge) }
            val next = remember(sub.exerciseId) { nextExercise(app, sub.exerciseId) }
            if (next != null) Button(onClick = { onNext(next.id) }, modifier = Modifier.fillMaxWidth().height(54.dp).testTag("nextExercise"), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Teal, contentColor = Color.White)) {
                Text("Làm bài tiếp theo: ${exTitle(next.no)}", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(onClick = { onRetry(sub.exerciseId) }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.dp, Line)) { Text("Làm lại bài này", style = MaterialTheme.typography.labelLarge, color = Ink) }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun Stat(label: String, v: String, bg: Color, fg: Color, modifier: Modifier) {
    Column(modifier.background(bg, RoundedCornerShape(18.dp)).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(v, color = fg, style = MaterialTheme.typography.titleLarge.copy(color = fg, fontWeight = FontWeight.ExtraBold)); Text(label, color = fg, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
    }
}

/** Bài kế tiếp theo thứ tự trong sách (sang bài học sau nếu đã hết bài học này). */
fun nextExercise(app: Toan6App, exerciseId: String): vn.toan6.core.content.Exercise? {
    val all = app.content.chapters.flatMap { it.lessons }.flatMap { it.exercises }
    val i = all.indexOfFirst { it.id == exerciseId }
    return if (i >= 0) all.getOrNull(i + 1) else null
}
