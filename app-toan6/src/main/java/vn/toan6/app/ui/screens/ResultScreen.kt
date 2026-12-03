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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.toan6.app.Toan6App
import vn.toan6.app.data.SubmissionEntity
import vn.toan6.app.ui.SubmissionResults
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
fun ResultScreen(app: Toan6App, submissionId: Long, onBack: () -> Unit, onSolution: (Long) -> Unit, onRetry: (String) -> Unit) {
    val d = rememberSubmission(app, submissionId) ?: return
    val (sub, res) = d
    val ex = app.content.exercise(sub.exerciseId)!!
    val n = res.items.size
    val correct = res.items.count { it.score >= 0.999 }; val wrong = res.items.count { it.score == 0.0 }; val partial = n - correct - wrong
    val check = res.items.count { it.needsParent }
    val answered = res.items.count { it.answerText != "(bỏ trống)" }
    Scaffold(topBar = {
        TopAppBar(title = { Text("Kết quả · " + if (ex.no.startsWith("TN")) "Trắc nghiệm ${ex.no.drop(2)}" else "Bài ${ex.no}", style = MaterialTheme.typography.titleMedium) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = SkyTop))
    }, containerColor = Paper) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).testTag("result"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val s10 = sub.score / sub.maxScore * 10
            val stars = when { s10 >= 9.99 -> 3; s10 >= 7 -> 2; s10 >= 4 -> 1; else -> 0 }
            SkyCard(rainbowAlpha = 0.35f, rainbowTop = true) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    MascotImage(if (stars == 3) Mascot.CaoCam else Mascot.Mam, 60.dp)
                    Text(when (stars) { 3 -> "Cả vườn nở hoa!"; 2 -> "Cây của em vừa ra hoa!"; 1 -> "Cây đang lớn dần!"; else -> "Mầm cần thêm nước!" },
                        style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    Text("${fmt(s10)}/10", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 46.sp, lineHeight = 52.sp), color = Ink)
                    Stars(stars)
                    Spacer(Modifier.height(6.dp))
                    Text(when {
                        stars == 3 -> "Cáo Cam ghé thăm vườn để chúc mừng em."
                        partial > 0 -> "Mầm: xem lại câu đúng một phần để được thêm sao nhé."
                        else -> "Mầm: đọc lời giải rồi làm lại, cây sẽ lớn nhanh hơn."
                    }, style = MaterialTheme.typography.bodyMedium, color = InkSoft, textAlign = TextAlign.Center)
                    Text("Thời gian làm bài: ${duration(sub.durationMillis)}", style = MaterialTheme.typography.bodyMedium, color = InkSoft)
                    if (stars > 0) { Spacer(Modifier.height(8.dp)); Pill("+$stars giọt nước cho cây", Color.White, Sky) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("Đúng", "$correct", GoodSoft, Good, Modifier.weight(1f)); Stat("Một phần", "$partial", WarnSoft, Warn, Modifier.weight(1f))
                Stat("Sai", "$wrong", BadSoft, Bad, Modifier.weight(1f)); Stat("Cần PH xem", "$check", BlueSoft, Blue, Modifier.weight(1f))
            }
            Text("Hoàn thành $answered/$n câu", style = MaterialTheme.typography.bodyMedium)
            res.items.forEach { r ->
                val item = ex.items.first { it.id == r.itemId }
                val (bg, fg) = scoreColors(r.score)
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = CardShape, border = BorderStroke(2.dp, Line)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(item.label?.let { "Câu $it)" } ?: "Câu trả lời", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Chip(if (r.score >= 0.999) "Đúng" else if (r.score > 0) "Đúng một phần" else "Chưa đúng", bg, fg)
                        }
                        Row { Text("Bài làm: ", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold); MathText(slashToLatex(r.answerText), style = MaterialTheme.typography.bodyMedium) }
                        Text(r.feedback + "  (${fmt(r.score)}/1 điểm)", style = MaterialTheme.typography.bodyMedium, color = fg)
                        if (r.needsParent) Text("Có phần trình bày lời giải để phụ huynh xem.", style = MaterialTheme.typography.bodyMedium, color = Blue)
                    }
                }
            }
            Button(onClick = { onSolution(submissionId) }, modifier = Modifier.fillMaxWidth().height(54.dp).testTag("solution"), shape = PillShape) { Text("Xem lời giải chi tiết", style = MaterialTheme.typography.labelLarge) }
            OutlinedButton(onClick = { onRetry(sub.exerciseId) }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = PillShape, border = BorderStroke(2.dp, Line)) { Text("Làm lại bài này", style = MaterialTheme.typography.labelLarge, color = Ink) }
        }
    }
}

@Composable
private fun Stat(label: String, v: String, bg: Color, fg: Color, modifier: Modifier) {
    Column(modifier.background(bg, RoundedCornerShape(18.dp)).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(v, color = fg, style = MaterialTheme.typography.titleLarge.copy(color = fg)); Text(label, color = fg, style = MaterialTheme.typography.bodyMedium)
    }
}
