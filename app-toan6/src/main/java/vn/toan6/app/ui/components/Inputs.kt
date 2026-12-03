package vn.toan6.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import vn.toan6.app.data.ItemState
import vn.toan6.app.ui.ExerciseViewModel
import vn.toan6.app.ui.theme.*
import vn.toan6.core.content.InputSpec
import vn.toan6.core.content.Item

/** Ô nhập đáp án: hiển thị phân số/hỗn số dạng xếp chồng ngay khi gõ. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AnswerSlot(raw: String, focused: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, tag: String = "") {
    val shape = RoundedCornerShape(10.dp)
    // Khi ô được chọn, bàn phím toán hiện ở đáy màn hình: cuộn để ô đang nhập không bị bàn phím che.
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(focused) { if (focused) { delay(250); bring.bringIntoView() } }
    Box(
        modifier
            .bringIntoViewRequester(bring)
            .defaultMinSize(minWidth = 72.dp, minHeight = 52.dp)
            .background(if (focused) BlueSoft.copy(alpha = 0.45f) else Color.White, shape)
            .border(BorderStroke(if (focused) 2.dp else 1.2.dp, if (focused) Blue else MaterialTheme.colorScheme.outline), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .testTag("slot:$tag"),
        contentAlignment = Alignment.Center,
    ) {
        if (raw.isEmpty()) Text(if (focused) "|" else "…", color = if (focused) Blue else MaterialTheme.colorScheme.outline, style = MaterialTheme.typography.bodyLarge)
        else MathInline(slotNodes(raw), MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
    }
}

fun slotNodes(raw: String): List<MNode> {
    val box = "□"
    var whole: String? = null; var rest = raw
    if (raw.contains(' ')) { whole = raw.substringBefore(' '); rest = raw.substringAfter(' ') }
    val out = mutableListOf<MNode>()
    whole?.let { out += MText(it.replace("-", "−")) }
    if (rest.contains('/')) {
        val n = rest.substringBefore('/'); val d = rest.substringAfter('/')
        out += MFrac(listOf(MText(n.replace("-", "−").ifEmpty { box })), listOf(MText(d.replace("-", "−").ifEmpty { box })))
    } else if (whole != null) {
        out += MFrac(listOf(MText(rest.ifEmpty { box })), listOf(MText(box)))
    } else out += MText(rest.replace("-", "−"))
    return out
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnitChips(options: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 6.dp)) {
        Text("Đơn vị:", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.align(Alignment.CenterVertically))
        options.forEach { u ->
            FilterChip(selected = selected == u, onClick = { onSelect(if (selected == u) null else u) }, label = { Text(u) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemInput(item: Item, vm: ExerciseViewModel, spec: InputSpec = item.input, prefix: String = "") {
    val st: ItemState = vm.state(item.id)
    val focus = vm.focus.value
    @Composable fun slot(key: String, mod: Modifier = Modifier) {
        val full = prefix + key
        remember(item.id, full) { vm.registerSlot(item.id, full) }
        AnswerSlot(st.slots[full] ?: "", focus == item.id to full, { vm.focus.value = item.id to full }, mod, tag = "${item.id}:$full")
    }
    when (spec.type) {
        "value" -> Column {
            Row(verticalAlignment = Alignment.CenterVertically) { Text("Đáp số: ", style = MaterialTheme.typography.bodyLarge); slot("v") }
            spec.hint?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Ink.copy(alpha = 0.7f)) }
            spec.unit?.let { UnitChips(it, st.unit) { u -> vm.update(item.id) { s -> s.copy(unit = u) } } }
        }
        "values" -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val labels = spec.labelList()
            if (labels == null) {
                Text(if (spec.integer) "Điền các số tìm được (mỗi ô một số, có thể để trống ô thừa):" else "Điền các phân số tìm được (mỗi ô một phân số, có thể để trống ô thừa):", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { (0 until spec.count).forEach { slot("$it") } }
            } else labels.forEachIndexed { i, l ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.widthIn(min = 96.dp)) { MathText(l) }
                    Spacer(Modifier.width(8.dp)); slot("$i")
                }
            }
            spec.unit?.let { UnitChips(it, st.unit) { u -> vm.update(item.id) { s -> s.copy(unit = u) } } }
        }
        "named" -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            spec.labelMap()!!.forEach { (k, l) ->
                Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.widthIn(min = 96.dp)) { MathText(l) }; Spacer(Modifier.width(8.dp)); slot(k) }
            }
            spec.unit?.let { UnitChips(it, st.unit) { u -> vm.update(item.id) { s -> s.copy(unit = u) } } }
        }
        "compare" -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MathText(spec.left!!)
            listOf("<", "=", ">").forEach { c ->
                val sel = (prefix + c) in st.selected
                OutlinedButton(onClick = { vm.toggle(item.id, c, false, prefix) }, modifier = Modifier.size(52.dp), contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = if (sel) Blue else Color.White, contentColor = if (sel) Color.White else Ink)) { Text(c, style = MaterialTheme.typography.titleMedium) }
            }
            MathText(spec.right!!)
        }
        "choice" -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            spec.options!!.forEachIndexed { i, o ->
                val sel = (prefix + o) in st.selected
                val label = spec.optionText?.get(o)?.let { "$o. $it" } ?: spec.optionMath?.getOrNull(i) ?: o
                Surface(
                    shape = RoundedCornerShape(10.dp), color = if (sel) BlueSoft else Color.White,
                    border = BorderStroke(if (sel) 2.dp else 1.dp, if (sel) Blue else MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth().clickable { vm.toggle(item.id, o, spec.multi, prefix) }.testTag("opt:${item.id}:$o"),
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (spec.multi) Checkbox(checked = sel, onCheckedChange = null) else RadioButton(selected = sel, onClick = null)
                        Spacer(Modifier.width(8.dp)); MathText(label)
                    }
                }
            }
            if (spec.multi) Text("Có thể chọn nhiều đáp án.", style = MaterialTheme.typography.bodyMedium, color = Ink.copy(alpha = 0.7f))
        }
        "table" -> Box(Modifier.horizontalScroll(rememberScrollState())) {
            Column(Modifier.border(1.dp, Ink.copy(alpha = 0.6f))) {
                spec.rows!!.forEach { row ->
                    Row(Modifier.height(IntrinsicSize.Min)) {
                        Box(Modifier.width(72.dp).fillMaxHeight().background(BlueSoft).border(0.5.dp, Ink.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) { MathText(row.label, bold = true) }
                        row.cells.forEach { c ->
                            Box(Modifier.width(88.dp).fillMaxHeight().border(0.5.dp, Ink.copy(alpha = 0.5f)).padding(4.dp), contentAlignment = Alignment.Center) {
                                if (c.slot != null) slot(c.slot!!) else MathText(c.text ?: "")
                            }
                        }
                    }
                }
            }
        }
        "pyramid" -> Box(Modifier.horizontalScroll(rememberScrollState())) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                spec.rowsBottomUp!!.withIndex().reversed().forEach { (_, row) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { c ->
                            Box(Modifier.width(60.dp), contentAlignment = Alignment.Center) {
                                if (c.slot != null) slot(c.slot!!, Modifier.width(58.dp)) else
                                    Box(Modifier.size(58.dp, 52.dp).background(BlueSoft, RoundedCornerShape(26.dp)).border(1.5.dp, Blue, RoundedCornerShape(26.dp)), contentAlignment = Alignment.Center) { MathText(slashToLatex(c.text ?: ""), bold = true) }
                            }
                        }
                    }
                }
                Text("Mỗi ô bằng tổng hai ô kề bên dưới.", style = MaterialTheme.typography.bodyMedium, color = Ink.copy(alpha = 0.7f))
            }
        }
        "equations" -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            spec.lines!!.forEach { l ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MathText(l.left + " ="); slot(l.key + ".a"); Text("+", style = MaterialTheme.typography.titleMedium); slot(l.key + ".b")
                }
            }
        }
        "bar_chart" -> BarChartInput(spec, barValues(spec, st.answer), { v -> vm.update(item.id) { it.copy(answer = barJson(v)) } }, tag = "bar:${item.id}")
        "pictogram" -> PictogramInput(spec, st.answer, { a -> vm.update(item.id) { it.copy(answer = a) } }, item.id)
        "experiment" -> ExperimentInput(item, vm) { key, mod -> slot(key, mod) }
        "geo" -> GeoBoard(spec, st.answer, { a -> vm.update(item.id) { it.copy(answer = a) } }, tag = "geo:${item.id}")
        "notebook" -> NotebookCard(spec)
        "multi" -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            spec.parts!!.forEach { p ->
                Text(p.title, style = MaterialTheme.typography.titleMedium)
                ItemInput(item, vm, p.input, prefix + p.key + "/")
            }
        }
    }
}
