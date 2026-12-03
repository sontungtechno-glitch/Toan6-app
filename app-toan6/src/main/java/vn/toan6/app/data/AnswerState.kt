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
    /** Bài làm trực tiếp trên app (kéo cột, biểu đồ tranh, túi bóng, hình vẽ): đúng dạng bài làm mà bộ chấm đọc. */
    val answer: JsonObject? = null,
) {
    fun isEmpty() = slots.values.all { it.isBlank() } && selected.isEmpty() && work.isBlank() && ink.isEmpty() && answer == null
}

/** Kiểu bài làm trực tiếp trên app. */
val INTERACTIVE_TYPES = setOf("bar_chart", "pictogram", "experiment", "geo")
fun Item.isNotebook() = input.type == "notebook"
fun Item.isInteractive() = input.type in INTERACTIVE_TYPES
/** Điểm tối đa của câu (câu làm vào vở: 0, không tính điểm). */
fun Item.maxScore(): Double = if (isNotebook()) 0.0 else rule["maxScore"]?.jsonPrimitive?.doubleOrNull ?: 1.0
fun vn.toan6.core.content.Exercise.notebookOnly() = items.all { it.isNotebook() }

/** Chuyển trạng thái giao diện sang dạng bài làm mà Grader đọc được. */
object AnswerMapper {
    fun toJson(item: Item, st: ItemState): JsonObject = when (item.input.type) {
        "experiment" -> experiment(item.input, st)
        "notebook" -> JsonObject(emptyMap())
        in INTERACTIVE_TYPES -> st.answer ?: JsonObject(emptyMap())
        else -> build(item.input, st, "")
    }

    private fun experiment(spec: InputSpec, st: ItemState): JsonObject = buildJsonObject {
        val cols = spec.bag!!.keys
        put("draws", st.answer?.get("draws") ?: JsonArray(emptyList()))
        putJsonObject("table") { cols.forEach { c -> st.slots["t:$c"]?.trim()?.takeIf { it.isNotEmpty() }?.let { put(c, it) } } }
        put("chart", st.answer?.get("chart") ?: JsonArray(emptyList()))
        putJsonArray("most") { st.selected.filter { it.startsWith("most/") }.forEach { add(it.removePrefix("most/")) } }
        putJsonArray("least") { st.selected.filter { it.startsWith("least/") }.forEach { add(it.removePrefix("least/")) } }
        putJsonObject("prob") { cols.forEach { c -> st.slots["p:$c"]?.trim()?.takeIf { it.isNotEmpty() }?.let { put(c, it) } } }
    }

    /** Học sinh đã làm câu này chưa (để nhắc trước khi nộp). */
    fun answered(item: Item, st: ItemState): Boolean = when {
        item.isNotebook() -> true
        item.input.type == "experiment" -> (st.answer?.get("draws") as? JsonArray)?.isNotEmpty() == true
        item.isInteractive() -> st.answer != null
        else -> !(st.slots.values.all { it.isBlank() } && st.selected.isEmpty())
    }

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
        val a = st.answer
        when (item.input.type) {
            "notebook" -> return "Làm vào vở"
            "bar_chart" -> {
                val ser = (a?.get("series") as? JsonArray) ?: return "(bỏ trống)"
                val names = item.input.series ?: emptyList()
                return ser.mapIndexed { i, s -> (if (names.size > 1) names.getOrElse(i) { "" } + ": " else "Các cột: ") +
                    (s as JsonArray).joinToString(", ") { it.jsonPrimitive.content.ifEmpty { "?" } } }.joinToString("; ")
            }
            "pictogram" -> {
                if (a == null) return "(bỏ trống)"
                return "Mỗi biểu tượng = ${a["iconValue"]?.jsonPrimitive?.content ?: "?"}; số biểu tượng: " +
                    ((a["counts"] as? JsonArray)?.joinToString(", ") { it.jsonPrimitive.content } ?: "")
            }
            "experiment" -> {
                val d = (a?.get("draws") as? JsonArray)?.map { it.jsonPrimitive.content } ?: return "(bỏ trống)"
                return "Đã lấy ${d.size} lần: " + item.input.bag!!.keys.joinToString(", ") { c -> "$c ${d.count { it == c }}" }
            }
            "geo" -> {
                if (a == null) return "(bỏ trống)"
                val np = (a["points"] as? JsonObject)?.size ?: 0; val no = (a["objects"] as? JsonArray)?.size ?: 0
                return "Hình vẽ: $np điểm, $no đường"
            }
        }
        val parts = mutableListOf<String>()
        st.slots.toSortedMap().forEach { (_, v) -> if (v.isNotBlank()) parts += v.trim() }
        st.selected.forEach { parts += it.substringAfterLast('/') }
        var s = parts.joinToString("; ")
        if (st.unit != null && s.isNotEmpty()) s += " (${st.unit})"
        return s.ifEmpty { "(bỏ trống)" }
    }
}
