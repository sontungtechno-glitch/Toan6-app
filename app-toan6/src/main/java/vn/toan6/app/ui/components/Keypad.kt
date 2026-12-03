package vn.toan6.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.ui.Alignment
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import vn.toan6.app.ui.theme.*

/** Bàn phím toán riêng: số, dấu âm, phân số, hỗn số, dấu phẩy thập phân. */
@Composable
fun MathKeypad(onKey: (String) -> Unit, modifier: Modifier = Modifier, hasNext: Boolean = false) {
    val rows = listOf(
        listOf("7", "8", "9", "back"),
        listOf("4", "5", "6", "frac"),
        listOf("1", "2", "3", "neg"),
        listOf("mixed", "0", "comma", "done"),
    )
    Surface(color = Paper, tonalElevation = 0.dp, modifier = modifier.testTag("keypad")) {
        Column(Modifier.fillMaxWidth().padding(6.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Bàn phím toán", style = MaterialTheme.typography.labelMedium, color = InkSoft, modifier = Modifier.weight(1f).padding(start = 6.dp))
                TextButton(onClick = { onKey("hide") }, modifier = Modifier.height(36.dp).testTag("key:hide"), contentPadding = PaddingValues(horizontal = 10.dp)) {
                    Text("Ẩn bàn phím", style = MaterialTheme.typography.labelMedium, color = TealDeep)
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = TealDeep)
                }
            }
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { k ->
                        Button(
                            onClick = { onKey(k) },
                            modifier = Modifier.weight(1f).height(50.dp).testTag("key:$k"),
                            shape = MaterialTheme.shapes.medium,
                            contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = when (k) { "done" -> Coral; "frac", "mixed", "back", "neg", "comma" -> TealSoft; else -> Color.White },
                                contentColor = when (k) { "done" -> Color.White; "frac", "mixed", "back", "neg", "comma" -> TealDeep; else -> Ink }),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 1.dp, pressedElevation = 0.dp),
                        ) {
                            val fg = when (k) { "done" -> Color.White; "frac", "mixed", "back", "neg", "comma" -> TealDeep; else -> Ink }
                            when (k) {
                                "back" -> Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Xóa")
                                "frac" -> MathInline(MathParser.parse("\\frac{a}{b}"), MaterialTheme.typography.bodyMedium.copy(color = TealDeep))
                                "neg" -> Text("−", fontSize = 24.sp, color = fg)
                                "mixed" -> Text("Hỗn số", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = fg)
                                "comma" -> Text(",", fontSize = 24.sp, color = fg)
                                "done" -> Text(if (hasNext) "Ô tiếp ›" else "Xong", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = fg)
                                else -> Text(k, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = BeVietnam, color = fg)
                            }
                        }
                    }
                }
            }
        }
    }
}

