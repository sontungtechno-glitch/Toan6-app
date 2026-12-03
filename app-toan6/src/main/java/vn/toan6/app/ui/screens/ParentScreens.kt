package vn.toan6.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.toan6.app.Toan6App
import vn.toan6.app.data.Pin
import vn.toan6.app.data.ProfileEntity
import vn.toan6.app.data.SubmissionEntity
import vn.toan6.app.report.ReportPdf
import vn.toan6.app.ui.*
import vn.toan6.app.ui.components.*
import vn.toan6.app.ui.theme.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun dateTime(ms: Long): String = SimpleDateFormat("HH:mm, dd/MM/yyyy", Locale("vi")).format(Date(ms))
fun exTitle(no: String) = if (no.startsWith("TN")) "Trắc nghiệm ${no.drop(2)}" else "Bài $no"

/** Chỉ hiện nội dung khi phụ huynh đã nhập đúng mã PIN (mở 10 phút). */
@Composable
fun ParentGuard(app: Toan6App, onBack: () -> Unit, content: @Composable () -> Unit) {
    var unlocked by remember { mutableStateOf(app.parentUnlocked()) }
    if (unlocked) content() else PinGate(app, onBack) { app.unlockParent(); unlocked = true }
}

@Composable
fun PinGate(app: Toan6App, onBack: () -> Unit, onOk: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var profile by remember { mutableStateOf<ProfileEntity?>(null) }
    LaunchedEffect(Unit) { profile = withContext(Dispatchers.IO) { app.db.dao().profile() } }
    LaunchedEffect(pin, profile) {
        val p = profile
        if (pin.length == 4 && p != null) {
            val ok = withContext(Dispatchers.Default) { Pin.check(p, pin) }
            if (ok) onOk() else { wrong = true; delay(350); pin = "" }
        }
    }
    Column(Modifier.fillMaxSize().background(Teal).testTag("pinGate")) {
        Box(Modifier.fillMaxWidth().height(230.dp)) {
            Landscape(Modifier.fillMaxSize())
            IconButton(onClick = onBack, modifier = Modifier.statusBarsPadding()) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = Ink) }
            Box(Modifier.align(Alignment.Center).size(74.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Lock, null, tint = Coral, modifier = Modifier.size(36.dp))
            }
        }
        Column(Modifier.offset(y = (-24).dp).fillMaxSize().clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).background(Paper).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Góc phụ huynh", style = MaterialTheme.typography.headlineSmall)
            Text(if (wrong) "Mã PIN chưa đúng, mời nhập lại." else "Nhập mã PIN 4 số của phụ huynh", style = MaterialTheme.typography.bodyMedium,
                color = if (wrong) Bad else InkSoft)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(4) { i -> Box(Modifier.size(18.dp).clip(CircleShape).background(if (i < pin.length) Coral else Line)) }
            }
            Spacer(Modifier.height(4.dp))
            val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "back")
            keys.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEach { k ->
                        Box(Modifier.size(width = 86.dp, height = 58.dp).clip(RoundedCornerShape(18.dp))
                            .background(if (k.isEmpty()) Color.Transparent else Color.White)
                            .then(if (k.isEmpty()) Modifier else Modifier.clickable {
                                wrong = false
                                pin = if (k == "back") pin.dropLast(1) else if (pin.length < 4) pin + k else pin
                            }).testTag("pin:$k"), contentAlignment = Alignment.Center) {
                            if (k == "back") Icon(Icons.AutoMirrored.Filled.Backspace, "Xoá", tint = InkSoft)
                            else Text(k, style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp))
                        }
                    }
                }
            }
        }
    }
}

/** Trang chính của phụ huynh: bài cần chấm, lịch sử bài nộp, báo cáo PDF, hồ sơ và mã PIN. */
@Composable
fun ParentHomeScreen(app: Toan6App, onBack: () -> Unit, onReview: (Long) -> Unit, onProfile: () -> Unit) {
    val subs by app.db.dao().allSubmissions().collectAsState(initial = emptyList())
    val profile by app.db.dao().profileFlow().collectAsState(initial = null)
    val exporter = rememberPdfExporter(app)
    val pending = remember(subs) { subs.filter { it.pendingReview() > 0 } }
    val avg = if (subs.isEmpty()) 0.0 else latestPerExercise(subs).filter { it.maxScore > 0 }.let { l -> if (l.isEmpty()) 0.0 else l.sumOf { it.score / it.maxScore * 10 } / l.size }
    Column(Modifier.fillMaxSize().background(Paper).verticalScroll(rememberScrollState()).testTag("parentHome")) {
        Header("Góc phụ huynh", profile?.let { "${it.name} · Lớp ${it.className}" } ?: "", onBack)
        Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile("Bài đã nộp", "${subs.size}", TealSoft, TealDeep, Modifier.weight(1f))
                Tile("Điểm TB", fmt(avg), WarnSoft, Warn, Modifier.weight(1f))
                Tile("Cần chấm", "${pending.sumOf { it.pendingReview() }} câu", BadSoft, Bad, Modifier.weight(1f))
            }
            Button(onClick = { exporter.export(latestPerExercise(subs)) }, enabled = subs.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("exportAll"), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Coral)) {
                Icon(Icons.Filled.PictureAsPdf, null); Spacer(Modifier.width(8.dp)); Text("Xuất báo cáo tổng hợp (PDF)", style = MaterialTheme.typography.labelLarge)
            }
            if (pending.isNotEmpty()) {
                Text("Cần phụ huynh chấm", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
                pending.forEach { SubRow(app, it, onReview) }
            }
            Text("Lịch sử bài nộp", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
            if (subs.isEmpty()) Text("Em chưa nộp bài nào.", style = MaterialTheme.typography.bodyMedium, color = InkSoft)
            subs.forEach { SubRow(app, it, onReview) }
            OutlinedButton(onClick = onProfile, modifier = Modifier.fillMaxWidth().height(52.dp).testTag("editProfile"), shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.dp, Line)) { Text("Hồ sơ học sinh và mã PIN", style = MaterialTheme.typography.labelLarge, color = Ink) }
            TextButton(onClick = { app.lockParent(); onBack() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Icon(Icons.Filled.Lock, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Khoá góc phụ huynh")
            }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
    exporter.Dialog()
}

/** Bài nộp mới nhất của mỗi bài tập, theo thứ tự trong sách. */
fun latestPerExercise(subs: List<SubmissionEntity>): List<SubmissionEntity> =
    subs.groupBy { it.exerciseId }.map { (_, l) -> l.maxBy { it.submittedAt } }.sortedBy { it.exerciseId }

@Composable
private fun SubRow(app: Toan6App, s: SubmissionEntity, onReview: (Long) -> Unit) {
    val ex = app.content.exercise(s.exerciseId) ?: return
    val pend = s.pendingReview()
    Row(Modifier.fillMaxWidth().clip(CardShape).background(Color.White).clickable { onReview(s.id) }.testTag("sub:${s.id}").padding(14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(exTitle(ex.no), style = MaterialTheme.typography.labelLarge, color = Ink)
            Text("${dateTime(s.submittedAt)} · ${duration(s.durationMillis)}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
        }
        Spacer(Modifier.width(10.dp))
        Text(if (s.maxScore > 0) fmt(s.score / s.maxScore * 10) else "–", style = MaterialTheme.typography.titleLarge, color = Coral)
        Text("/10", style = MaterialTheme.typography.bodySmall, color = InkSoft)
        Spacer(Modifier.width(8.dp))
        when {
            pend > 0 -> Pill("Cần chấm", BadSoft, Bad)
            s.reviewedAt != null -> Pill("PH đã chấm", GoodSoft, Good)
            else -> Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = InkSoft)
        }
    }
}

@Composable
private fun Tile(label: String, v: String, bg: Color, fg: Color, modifier: Modifier) {
    Column(modifier.background(bg, RoundedCornerShape(18.dp)).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(v, style = MaterialTheme.typography.titleLarge.copy(color = fg, fontWeight = FontWeight.ExtraBold))
        Text(label, style = MaterialTheme.typography.bodySmall.copy(color = fg, fontWeight = FontWeight.SemiBold))
    }
}

@Composable
private fun Header(title: String, sub: String, onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).background(Teal)) {
        Landscape(Modifier.matchParentSize(), alpha = 0.45f)
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = Color.White) }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Light), color = Color.White)
            }
        }
    }
}

/** Phụ huynh xem bài làm thực tế (đáp án, viết tay, trình bày), chấm 0 / 0,5 / 1 và nhận xét. */
@Composable
fun ParentReviewScreen(app: Toan6App, sid: Long, onBack: () -> Unit) {
    val sub by app.db.dao().submissionFlow(sid).collectAsState(initial = null)
    val s = sub ?: return
    val ex = app.content.exercise(s.exerciseId)!!
    val res = remember(s.resultsJson) { s.results() }
    val saved = remember(s.reviewJson) { s.review() }
    val scores = remember(saved) { mutableStateMapOf<String, Double?>().apply { res.items.forEach { put(it.itemId, saved?.items?.get(it.itemId)?.score) } } }
    val comments = remember(saved) { mutableStateMapOf<String, String>().apply { res.items.forEach { put(it.itemId, saved?.items?.get(it.itemId)?.comment ?: "") } } }
    var overall by remember(saved) { mutableStateOf(saved?.overall ?: "") }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val exporter = rememberPdfExporter(app)
    val total = res.items.sumOf { r -> scores[r.itemId] ?: r.score }
    var savedMsg by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().background(Paper).verticalScroll(rememberScrollState()).testTag("review")) {
        Header("Chấm ${exTitle(ex.no)}", "Nộp lúc ${dateTime(s.submittedAt)} · ${fmt(total / s.maxScore * 10)}/10", onBack)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = CardShape) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MathText(ex.stem, style = MaterialTheme.typography.bodyMedium); ex.math?.let { MathText(it) }
                    ex.diagram?.let { DiagramImage(it) }; ex.text?.let { MathText(it, style = MaterialTheme.typography.bodyMedium) }
                }
            }
            res.items.forEach { r ->
                val item = ex.items.first { it.id == r.itemId }
                val (bg, fg) = scoreColors(r.score)
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = CardShape,
                    border = if (r.needsParent) BorderStroke(2.dp, Coral) else null) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(item.label?.let { "Câu $it)" } ?: "Câu trả lời", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            if (r.needsParent) Pill("Cần chấm", BadSoft, Bad)
                        }
                        item.prompt?.let { MathText(it, style = MaterialTheme.typography.bodyMedium) }
                        Row { Text("Đáp số em nhập: ", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold); MathText(slashToLatex(r.answerText), style = MaterialTheme.typography.bodyMedium) }
                        if (r.state.ink.isNotEmpty()) { Text("Bài viết tay của em:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold); InkView(r.state.ink) }
                        if (r.state.work.isNotBlank()) Text("Em trình bày: " + r.state.work, style = MaterialTheme.typography.bodyMedium)
                        AnswerVisual(item, r.state)
                        if (r.max == 0.0) { NotebookCard(item.input); return@Column }
                        Column(Modifier.fillMaxWidth().background(bg, RoundedCornerShape(12.dp)).padding(10.dp)) {
                            Text("Máy chấm đáp số: ${fmt(r.score)}/1", color = fg, style = MaterialTheme.typography.labelLarge)
                            Text(r.feedback, color = fg, style = MaterialTheme.typography.bodySmall)
                        }
                        Column(Modifier.fillMaxWidth().background(GoodSoft, RoundedCornerShape(12.dp)).padding(10.dp)) {
                            Text("Đáp án đúng", color = Good, style = MaterialTheme.typography.labelLarge)
                            MathText(item.solution.dapAn, style = MaterialTheme.typography.bodyMedium)
                        }
                        Text("Phụ huynh chấm câu này", style = MaterialTheme.typography.labelLarge, color = TealDeep)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf<Double?>(null, 0.0, 0.5, 1.0).forEach { v ->
                                val on = scores[r.itemId] == v
                                Text(if (v == null) "Theo máy" else fmt(v), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
                                    color = if (on) Color.White else TealDeep,
                                    modifier = Modifier.weight(if (v == null) 1.6f else 1f).clip(PillShape).background(if (on) Teal else TealSoft)
                                        .clickable { scores[r.itemId] = v }.testTag("score:${r.itemId}:${v ?: "auto"}").padding(vertical = 9.dp))
                            }
                        }
                        OutlinedTextField(comments[r.itemId] ?: "", { comments[r.itemId] = it }, label = { Text("Nhận xét (không bắt buộc)") },
                            modifier = Modifier.fillMaxWidth().testTag("comment:${r.itemId}"), shape = RoundedCornerShape(14.dp))
                    }
                }
            }
            OutlinedTextField(overall, { overall = it }, label = { Text("Nhận xét chung cho bài này") }, minLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("overall"), shape = RoundedCornerShape(14.dp))
            Button(onClick = {
                val rv = ParentReview(res.items.mapNotNull { r ->
                    val sc = scores[r.itemId]; val cm = comments[r.itemId].orEmpty().trim()
                    if (sc == null && cm.isEmpty()) null else r.itemId to ItemReview(sc ?: r.score, cm)
                }.toMap(), overall.trim())
                val fin = res.items.sumOf { it.finalScore(rv) }
                scope.launch {
                    withContext(Dispatchers.IO) { app.db.dao().saveReview(s.id, json.encodeToString(ParentReview.serializer(), rv), System.currentTimeMillis(), fin) }
                    withContext(Dispatchers.Main) { savedMsg = "Đã lưu điểm. Tổng điểm mới: ${fmt(fin / s.maxScore * 10)}/10" }
                }
            }, modifier = Modifier.fillMaxWidth().height(54.dp).testTag("saveReview"), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Coral)) { Text("Lưu điểm và nhận xét", style = MaterialTheme.typography.labelLarge) }
            savedMsg?.let { Text(it, color = Good, style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag("savedMsg")) }
            OutlinedButton(onClick = { exporter.export(listOf(s)) }, modifier = Modifier.fillMaxWidth().height(52.dp).testTag("exportOne"),
                shape = RoundedCornerShape(16.dp), border = BorderStroke(2.dp, Line)) {
                Icon(Icons.Filled.PictureAsPdf, null, tint = Coral); Spacer(Modifier.width(8.dp)); Text("Xuất báo cáo PDF bài này", style = MaterialTheme.typography.labelLarge, color = Ink)
            }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
    exporter.Dialog()
}

/** Tạo PDF ở nền, sau đó hỏi phụ huynh muốn chia sẻ hay mở. */
class PdfExporter(private val app: Toan6App, private val scope: kotlinx.coroutines.CoroutineScope, private val ctx: Context) {
    var busy by mutableStateOf(false)
    var file by mutableStateOf<File?>(null)
    var error by mutableStateOf<String?>(null)
    fun export(subs: List<SubmissionEntity>) {
        if (busy || subs.isEmpty()) return
        busy = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { ReportPdf.build(app, subs) } }
            withContext(Dispatchers.Main) { busy = false
            
            r.onSuccess { file = it }.onFailure { error = it.message ?: it.toString() } }
        }
    }
    @Composable fun Dialog() {
        if (busy) AlertDialog(onDismissRequest = {}, confirmButton = {}, title = { Text("Đang tạo báo cáo…") },
            text = { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Coral) })
        error?.let { e -> AlertDialog(onDismissRequest = { error = null }, confirmButton = { TextButton(onClick = { error = null }) { Text("Đóng") } },
            title = { Text("Chưa tạo được báo cáo") }, text = { Text(e) }) }
        file?.let { f ->
            AlertDialog(onDismissRequest = { file = null }, modifier = Modifier.testTag("pdfReady"),
                title = { Text("Báo cáo đã sẵn sàng") },
                text = { Text("${f.name}\nKhổ A4, ${ReportPdf.pageCount(f)} trang. Có thể gửi qua Zalo, Gmail hoặc in ra.") },
                confirmButton = { Button(onClick = { sharePdf(ctx, f) }, colors = ButtonDefaults.buttonColors(containerColor = Coral)) { Text("Chia sẻ") } },
                dismissButton = { Row { TextButton(onClick = { openPdf(ctx, f) }) { Text("Mở") }; TextButton(onClick = { file = null }, modifier = Modifier.testTag("pdfClose")) { Text("Đóng") } } })
        }
    }
}

@Composable
fun rememberPdfExporter(app: Toan6App): PdfExporter {
    val scope = rememberCoroutineScope(); val ctx = LocalContext.current
    return remember { PdfExporter(app, scope, ctx) }
}

private fun uriOf(ctx: Context, f: File) = FileProvider.getUriForFile(ctx, ctx.packageName + ".reports", f)

fun sharePdf(ctx: Context, f: File) {
    val i = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uriOf(ctx, f))
        .putExtra(Intent.EXTRA_SUBJECT, f.nameWithoutExtension).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(i, "Gửi báo cáo"))
}

fun openPdf(ctx: Context, f: File) {
    val i = Intent(Intent.ACTION_VIEW).setDataAndType(uriOf(ctx, f), "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try { ctx.startActivity(i) } catch (e: ActivityNotFoundException) { Toast.makeText(ctx, "Máy chưa có ứng dụng đọc PDF, hãy dùng nút Chia sẻ.", Toast.LENGTH_LONG).show() }
}
