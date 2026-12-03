package vn.toan6.app.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import vn.toan6.core.content.InputSpec
import vn.toan6.core.content.Item

/** Trạng thái bài làm của một câu, lưu được vào Room dưới dạng JSON. */
@Serializable
data class ItemState(
    val slots: Map<String, String> = emptyMap(),
    val unit: String? = null,
    val selected: List<String> = emptyList(),
    val work: String = "",
    /** Nét viết tay: mỗi nét là dãy x0,y0,x1,y1,... chia cho bề rộng khung viết (không phụ thuộc kích thước màn hình). */
    val ink: List<List<Float>> = emptyList(),
) {
    fun isEmpty() = slots.values.all { it.isBlank() } && selected.isEmpty() && work.isBlank() && ink.isEmpty()
}

/** Chuyển trạng thái giao diện sang dạng bài làm mà Grader đọc được. */
object AnswerMapper {
    fun toJson(item: Item, st: ItemState): JsonObject = build(item.input, st, "")

    private fun build(spec: InputSpec, st: ItemState, prefix: String): JsonObject = buildJsonObject {
        fun slot(k: String) = st.slots[prefix + k]?.trim() ?: ""
        val unit = st.unit
        when (spec.type) {
            "value" -> { put("value", slot("v")); unit?.let { put("unit", it) } }
            "values" -> {
                val vals = (0 until spec.count).map { slot("$it") }
                putJsonArray("values") { (if (spec.free) vals.filter { it.isNotEmpty() } else vals).forEach { add(it) } }
                unit?.let { put("unit", it) }
            }
            "named" -> { putJsonObject("values") { spec.labelMap()!!.keys.forEach { k -> if (slot(k).isNotEmpty()) put(k, slot(k)) } }; unit?.let { put("unit", it) } }
            "compare" -> put("value", st.selected.firstOrNull { it.startsWith(prefix) }?.removePrefix(prefix) ?: "")
            "choice" -> {
                val sel = st.selected.filter { it.startsWith(prefix) }.map { it.removePrefix(prefix) }
                if (spec.multi || prefix.isNotEmpty()) putJsonArray("values") { sel.forEach { add(it) } } else put("value", sel.firstOrNull() ?: "")
            }
            "table", "pyramid" -> putJsonObject("cells") {
                st.slots.filterKeys { it.startsWith(prefix) }.forEach { (k, v) -> if (v.isNotBlank()) put(k.removePrefix(prefix), v.trim()) }
            }
            "equations" -> putJsonObject("cells") {
                spec.lines!!.forEach { l -> val a = slot(l.key + ".a"); val b = slot(l.key + ".b"); if (a.isNotEmpty() && b.isNotEmpty()) put(l.key, "$a|$b") }
            }
            "multi" -> putJsonObject("parts") { spec.parts!!.forEach { p -> put(p.key, build(p.input, st, prefix + p.key + "/")) } }
        }
    }

    /** Văn bản ngắn mô tả bài làm (để hiện ở màn kết quả). */
    fun describe(item: Item, st: ItemState): String {
        val parts = mutableListOf<String>()
        st.slots.toSortedMap().forEach { (_, v) -> if (v.isNotBlank()) parts += v.trim() }
        st.selected.forEach { parts += it.substringAfterLast('/') }
        var s = parts.joinToString("; ")
        if (st.unit != null && s.isNotEmpty()) s += " (${st.unit})"
        return s.ifEmpty { "(bỏ trống)" }
    }
}
