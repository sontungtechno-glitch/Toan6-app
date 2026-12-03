package vn.toan6.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import vn.toan6.app.Toan6App
import vn.toan6.app.ui.components.*
import vn.toan6.app.ui.theme.*
import vn.toan6.core.content.LessonKnowledge

private val SunSoft = Color(0xFFFFF4D6)
private val SunDeep = Color(0xFF8A5A00)

/** Các phần của trang Kiến thức cần nhớ, theo đúng trình tự học. */
private enum class Part(val title: String, val short: String, val icon: ImageVector, val tint: Color) {
    SoDo("Sơ đồ chương", "Sơ đồ", Icons.Outlined.AccountTree, TealDeep),
    KhaiNiem("Khái niệm", "Khái niệm", Icons.AutoMirrored.Outlined.MenuBook, TealDeep),
    QuyTac("Quy tắc và công thức", "Quy tắc", Icons.Outlined.Functions, TealDeep),
    ViDu("Ví dụ mẫu", "Ví dụ", Icons.Outlined.Edit, Coral),
    LoiSai("Lỗi hay gặp", "Lỗi hay gặp", Icons.Outlined.ErrorOutline, Bad),
    MeoNho("Mẹo nhớ", "Mẹo nhớ", Icons.Outlined.Lightbulb, SunDeep),
    TuKiemTra("Tự kiểm tra", "Tự kiểm tra", Icons.Outlined.Quiz, Coral),
}

private fun LessonKnowledge.parts(): List<Part> = Part.entries.filter {
    when (it) {
        Part.SoDo -> soDo.isNotEmpty(); Part.KhaiNiem -> khaiNiem.isNotEmpty(); Part.QuyTac -> quyTac.isNotEmpty()
        Part.ViDu -> viDuMau.isNotEmpty(); Part.LoiSai -> loiSai.isNotEmpty(); Part.MeoNho -> meoNho.isNotEmpty()
        Part.TuKiemTra -> tuKiemTra.isNotEmpty()
    }
}

/** Trang "Kiến thức cần nhớ" ở đầu mỗi bài học. */
@Composable
fun KnowledgeScreen(app: Toan6App, lessonId: String, onBack: () -> Unit) {
    val lesson = app.content.lesson(lessonId) ?: return
    val k = app.content.knowledgeOf(lessonId) ?: return
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val offsets = remember { mutableStateMapOf<Part, Int>() }
    val parts = remember(k) { k.parts() }

    Scaffold(
        topBar = {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).background(Teal)) {
                Landscape(Modifier.matchParentSize(), alpha = 0.45f)
                Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 4.dp, end = 16.dp, top = 6.dp, bottom = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = Color.White) }
                        Column(Modifier.weight(1f)) {
                            Text("KIẾN THỨC CẦN NHỚ", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.9f))
                            Text(lessonTitle(lesson.id, lesson.title), style = MaterialTheme.typography.titleLarge, color = Color.White)
                        }
                    }
                    // Mục lục nhanh: chạm để nhảy tới phần cần xem
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 12.dp, top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        parts.forEach { p ->
                            Text(p.short, color = TealDeep, style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.clip(PillShape).background(Color.White).clickable {
                                    offsets[p]?.let { y -> scope.launch { scroll.animateScrollTo(y) } }
                                }.padding(horizontal = 12.dp, vertical = 6.dp).testTag("toc:${p.name}"))
                        }
                    }
                }
            }
        },
        containerColor = Paper,
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(scroll).padding(16.dp).testTag("knowledge"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Ý chính
            Row(Modifier.fillMaxWidth().background(SunSoft, CardShape).padding(16.dp)) {
                Icon(Icons.Outlined.Star, null, tint = SunDeep, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Ý chính của bài", style = MaterialTheme.typography.labelLarge, color = SunDeep)
                    Spacer(Modifier.height(2.dp))
                    MathText(k.tomTat, bold = true)
                }
            }
            // Mục tiêu
            WhiteCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Flag, null, tint = Teal); Spacer(Modifier.width(8.dp))
                    Text("Học xong bài này, em sẽ", style = MaterialTheme.typography.titleMedium)
                }
                k.mucTieu.forEach { g ->
                    Row {
                        Box(Modifier.padding(top = 4.dp).size(18.dp).background(TealSoft, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Check, null, tint = TealDeep, modifier = Modifier.size(13.dp))
                        }
                        Spacer(Modifier.width(8.dp)); MathText(g, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            parts.forEachIndexed { idx, p ->
                Column(Modifier.onGloballyPositioned { offsets[p] = it.positionInParent().y.toInt() }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PartHeader(idx + 1, p)
                    when (p) {
                        Part.SoDo -> k.soDo.forEachIndexed { i, n ->
                            WhiteCard {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    NumberBubble(i + 1, Teal); Spacer(Modifier.width(10.dp))
                                    Text(n.ten, style = MaterialTheme.typography.titleMedium, color = TealDeep)
                                }
                                n.y.forEach { MathText("• $it", style = MaterialTheme.typography.bodyMedium) }
                            }
                        }
                        Part.KhaiNiem -> k.khaiNiem.forEach { c ->
                            AccentCard(Teal) {
                                Text(c.ten, style = MaterialTheme.typography.titleMedium, color = TealDeep)
                                MathText(c.noiDung)
                                c.viDu?.let {
                                    Column(Modifier.fillMaxWidth().background(TealSoft, RoundedCornerShape(12.dp)).padding(10.dp)) {
                                        Text("Ví dụ", style = MaterialTheme.typography.labelMedium, color = TealDeep)
                                        MathText(it, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                        Part.QuyTac -> k.quyTac.forEach { r ->
                            AccentCard(Coral) {
                                Text(r.ten, style = MaterialTheme.typography.titleMedium)
                                MathText(r.noiDung)
                                r.congThuc?.let {
                                    Box(Modifier.fillMaxWidth().background(SunSoft, RoundedCornerShape(12.dp)).border(1.5.dp, Sun, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                                        MathText(it, bold = true)
                                    }
                                }
                            }
                        }
                        Part.ViDu -> k.viDuMau.forEachIndexed { i, ex ->
                            WhiteCard {
                                Chip("Ví dụ ${i + 1}", Coral.copy(alpha = 0.14f), CoralDeep)
                                MathText(ex.de, bold = true)
                                ex.cacBuoc.forEachIndexed { j, st ->
                                    Row {
                                        NumberBubble(j + 1, Teal, small = true); Spacer(Modifier.width(8.dp))
                                        MathText(st, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                Row(Modifier.fillMaxWidth().background(GoodSoft, RoundedCornerShape(12.dp)).padding(10.dp)) {
                                    Text("Kết quả: ", style = MaterialTheme.typography.labelLarge, color = Good, modifier = Modifier.padding(top = 2.dp))
                                    MathText(ex.ketQua, style = MaterialTheme.typography.bodyMedium, bold = true)
                                }
                            }
                        }
                        Part.LoiSai -> k.loiSai.forEach { m ->
                            WhiteCard {
                                Verdict(false, m.sai)
                                Verdict(true, m.dung)
                                MathText("Vì sao? " + m.viSao, style = MaterialTheme.typography.bodyMedium.copy(color = InkSoft))
                            }
                        }
                        Part.MeoNho -> Column(Modifier.fillMaxWidth().background(SunSoft, CardShape).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            k.meoNho.forEach { t ->
                                Row {
                                    Icon(Icons.Outlined.Lightbulb, null, tint = SunDeep, modifier = Modifier.size(20.dp).padding(top = 2.dp))
                                    Spacer(Modifier.width(8.dp)); MathText(t)
                                }
                            }
                        }
                        Part.TuKiemTra -> k.tuKiemTra.forEachIndexed { i, q ->
                            var open by rememberSaveable(lessonId, i) { mutableStateOf(false) }
                            WhiteCard {
                                Row {
                                    NumberBubble(i + 1, Coral, small = true); Spacer(Modifier.width(8.dp))
                                    MathText(q.hoi)
                                }
                                if (open) Row(Modifier.fillMaxWidth().background(GoodSoft, RoundedCornerShape(12.dp)).padding(10.dp)) {
                                    Text("Đáp án: ", style = MaterialTheme.typography.labelLarge, color = Good, modifier = Modifier.padding(top = 2.dp))
                                    MathText(q.dap, style = MaterialTheme.typography.bodyMedium)
                                } else OutlinedButton(onClick = { open = true }, shape = PillShape, modifier = Modifier.testTag("check:$i")) {
                                    Text("Nghĩ xong rồi, xem đáp án", style = MaterialTheme.typography.labelLarge, color = CoralDeep)
                                }
                            }
                        }
                    }
                }
            }

            Button(onClick = onBack, modifier = Modifier.fillMaxWidth().height(52.dp).testTag("knowledgeDone"), shape = PillShape,
                colors = ButtonDefaults.buttonColors(containerColor = Coral, contentColor = Color.White)) {
                Text("Đã nắm vững, vào làm bài", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Thẻ "Kiến thức cần nhớ" đặt ở đầu danh sách bài tập. */
@Composable
fun KnowledgeEntryCard(k: LessonKnowledge, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(CardShape).background(Teal).clickable(onClick = onClick).padding(16.dp).testTag("knowledgeCard"),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Lightbulb, null, tint = Coral, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Kiến thức cần nhớ", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text("Khái niệm · Quy tắc · Ví dụ · Lỗi hay gặp · Tự kiểm tra", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.92f))
        }
        Text("Xem", color = CoralDeep, style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.background(Color.White, PillShape).padding(horizontal = 14.dp, vertical = 6.dp))
    }
}

@Composable
private fun PartHeader(n: Int, p: Part) {
    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp).background(p.tint.copy(alpha = 0.14f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(p.icon, null, tint = p.tint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text("$n. ${p.title}", style = MaterialTheme.typography.titleLarge, color = Ink)
    }
}

@Composable
private fun WhiteCard(content: @Composable ColumnScope.() -> Unit) =
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = CardShape, elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }

/** Thẻ trắng có vạch màu bên trái (khái niệm: ngọc lam, quy tắc: san hô). */
@Composable
private fun AccentCard(accent: Color, content: @Composable ColumnScope.() -> Unit) =
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = CardShape, elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        // Vạch màu vẽ phía sau (không đo chiều cao nội tại, vì FlowRow của công thức đo sai và làm cụt chữ)
        Column(Modifier.fillMaxWidth().drawBehind { drawRect(accent, size = Size(6.dp.toPx(), size.height)) }
            .padding(start = 22.dp, end = 16.dp, top = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }

@Composable
private fun NumberBubble(n: Int, color: Color, small: Boolean = false) {
    val s = if (small) 22.dp else 28.dp
    Box(Modifier.padding(top = if (small) 2.dp else 0.dp).size(s).background(color, CircleShape), contentAlignment = Alignment.Center) {
        Text("$n", color = Color.White, fontWeight = FontWeight.Bold, style = if (small) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge)
    }
}

/** Một dòng "Sai" (đỏ) hoặc "Đúng" (xanh) trong mục Lỗi hay gặp. */
@Composable
private fun Verdict(ok: Boolean, text: String) {
    val (bg, fg) = if (ok) GoodSoft to Good else BadSoft to Bad
    Row(Modifier.fillMaxWidth().background(bg, RoundedCornerShape(12.dp)).padding(10.dp)) {
        Icon(if (ok) Icons.Filled.Check else Icons.Filled.Close, null, tint = fg, modifier = Modifier.size(20.dp).padding(top = 2.dp))
        Spacer(Modifier.width(6.dp))
        Column {
            Text(if (ok) "Đúng" else "Sai", style = MaterialTheme.typography.labelMedium, color = fg)
            MathText(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
