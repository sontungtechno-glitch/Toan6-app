package vn.toan6.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import vn.toan6.app.Toan6App
import vn.toan6.app.ui.components.*
import vn.toan6.app.ui.theme.*

/** Giải đề chi tiết: chỉ mở được từ một lần nộp bài (lời giải hiện sau khi nộp). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SolutionScreen(app: Toan6App, submissionId: Long, onBack: () -> Unit) {
    val d = rememberSubmission(app, submissionId) ?: return
    val (sub, res) = d
    SolutionBody(app.content.exercise(sub.exerciseId)!!, res, onBack)
}

/** Lời giải mẫu cho bài làm vào vở (không có lần nộp). */
@Composable
fun ModelSolutionScreen(app: Toan6App, exerciseId: String, onBack: () -> Unit) = SolutionBody(app.content.exercise(exerciseId)!!, null, onBack)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SolutionBody(ex: vn.toan6.core.content.Exercise, res: vn.toan6.app.ui.SubmissionResults?, onBack: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val solDiagram = remember(ex.id) { ctx.assets.list("diagrams")?.contains("${ex.id}.sol.svg") == true }
    Scaffold(topBar = {
        TopAppBar(title = { Text("Lời giải · " + if (ex.no.startsWith("TN")) "Trắc nghiệm ${ex.no.drop(2)}" else "Bài ${ex.no}", style = MaterialTheme.typography.titleMedium) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Paper))
    }, containerColor = Paper) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).testTag("solutionScreen"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Section("1. Đề bài") {
                MathText(ex.stem); ex.math?.let { MathText(it) }; ex.diagram?.let { DiagramImage(it) }; ex.text?.let { MathText(it) }
            }
            if (solDiagram) Section("Hình mẫu") { DiagramImage("${ex.id}.sol") }
            ex.items.forEach { item ->
                val r = res?.items?.firstOrNull { it.itemId == item.id }
                val s = item.solution
                if (item.label != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Câu ${item.label}) ", style = MaterialTheme.typography.titleLarge, color = Blue); item.prompt?.let { MathText(it) }
                }
                if (item.input.type == "notebook") NotebookCard(item.input)
                if (r != null && r.max > 0) {
                    val (bg, fg) = scoreColors(r.score)
                    Card(colors = CardDefaults.cardColors(containerColor = bg), shape = RoundedCornerShape(12.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Row { Text("Bài làm của em: ", fontWeight = FontWeight.SemiBold, color = fg); MathText(slashToLatex(r.answerText), style = MaterialTheme.typography.bodyMedium) }
                            Text(r.feedback, color = fg, style = MaterialTheme.typography.bodyMedium)
                            if (r.state.work.isNotBlank()) Text("Lời giải em viết: " + r.state.work, style = MaterialTheme.typography.bodyMedium)
                            if (r.state.ink.isNotEmpty()) { Spacer(Modifier.height(6.dp)); InkView(r.state.ink) }
                            item.takeIf { vn.toan6.app.data.INTERACTIVE_TYPES.contains(it.input.type) }?.let { Spacer(Modifier.height(6.dp)); AnswerVisual(it, r.state) }
                        }
                    }
                }
                Section("2. Phân tích đề") { MathText(s.phanTich) }
                Section("3. Kiến thức cần dùng") { s.kienThuc.forEach { MathText("• $it") } }
                Section("4. Phương pháp giải") { MathText(s.phuongPhap) }
                Section("5. Các bước thực hiện") {
                    s.cacBuoc.forEachIndexed { i, st ->
                        Row(Modifier.padding(vertical = 4.dp)) {
                            Box(Modifier.size(26.dp).background(Blue, CircleShape), contentAlignment = Alignment.Center) { Text("${i + 1}", color = Color.White, fontWeight = FontWeight.Bold) }
                            Spacer(Modifier.width(10.dp))
                            Column { MathText(st.buoc); if (st.lyDo.isNotBlank()) MathText("Vì sao: " + st.lyDo, style = MaterialTheme.typography.bodyMedium.copy(color = Ink.copy(alpha = 0.7f))) }
                        }
                    }
                }
                Section("6. Kết quả") { MathText(s.ketQua) }
                Card(colors = CardDefaults.cardColors(containerColor = GoodSoft), shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) { Text("7. Đáp án cuối cùng", style = MaterialTheme.typography.titleMedium, color = Good); Spacer(Modifier.height(4.dp)); MathText(s.dapAn, bold = true) }
                }
                Section("8. Kiểm tra lại kết quả") { MathText(s.kiemTra) }
                Section("9. Lỗi sai thường gặp") { s.loiSai.forEach { MathText("• $it") } }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Blue); content()
        }
    }
}
