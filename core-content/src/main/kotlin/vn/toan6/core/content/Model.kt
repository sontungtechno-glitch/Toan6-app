package vn.toan6.core.content

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable data class ContentPackage(val packageId: String, val book: String, val chapter: String, val version: Int, val lessons: List<Lesson>)
@Serializable data class Lesson(val id: String, val title: String, val exercises: List<Exercise>)
@Serializable data class Exercise(val id: String, val no: String, val stem: String, val math: String? = null, val text: String? = null,
                                  val diagram: String? = null, val items: List<Item>)
@Serializable data class Item(val id: String, val label: String? = null, val prompt: String? = null, val promptIsMath: Boolean = false,
                              val rule: JsonObject, val input: InputSpec, val workArea: Boolean = false, val solution: Solution)
@Serializable data class Solution(val phanTich: String, val kienThuc: List<String>, val phuongPhap: String, val cacBuoc: List<Step>,
                                  val ketQua: String, val dapAn: String, val kiemTra: String, val loiSai: List<String>)
@Serializable data class Step(val buoc: String, val lyDo: String)

@Serializable data class Cell(val text: String? = null, val slot: String? = null)
@Serializable data class TableRow(val label: String, val cells: List<Cell>)
@Serializable data class EqLine(val key: String, val left: String)
@Serializable data class MultiPart(val key: String, val title: String, val input: InputSpec)

@Serializable data class Axis(val max: Double, val step: Double = 1.0, val snap: Double = 1.0)
@Serializable data class GeoCanvas(val cols: Int = 14, val rows: Int = 9, val unit: String = "cm", val snapToGrid: Boolean = true, val snapToIntersections: Boolean = true)
@Serializable data class GeoObject(val type: String, val name: String? = null, val p: List<Double>, val q: List<Double>)
@Serializable data class GeoGiven(val points: Map<String, List<Double>> = emptyMap(), val objects: List<GeoObject> = emptyList(), val locked: Boolean = true)

/** Gợi ý giao diện nhập cho một câu (do công cụ đóng gói nội dung sinh ra). */
@Serializable data class InputSpec(
    val type: String,                       // value | values | named | compare | choice | table | pyramid | equations | multi
    val unit: List<String>? = null,
    val hint: String? = null,
    val labels: JsonElement? = null,        // values: mảng nhãn; named: {key: nhãn}
    val count: Int = 1,
    val free: Boolean = false,
    val integer: Boolean = false,
    val left: String? = null, val right: String? = null,
    val options: List<String>? = null,
    val optionText: Map<String, String>? = null,
    val optionMath: List<String>? = null,
    val multi: Boolean = false,
    val rows: List<TableRow>? = null,
    val rowsBottomUp: List<List<Cell>>? = null,
    val lines: List<EqLine>? = null,
    val parts: List<MultiPart>? = null,
    // ---- Bài làm trực tiếp trên app (Chương VIII–IX) ----
    val categories: List<String>? = null,      // bar_chart, pictogram
    val series: List<String>? = null,          // bar_chart: tên chú giải (2 tên = cột kép)
    val axis: Axis? = null,
    val title: String? = null, val xLabel: String? = null, val yLabel: String? = null,
    val iconValueOptions: List<Int>? = null, val icon: String? = null,   // pictogram
    val bag: Map<String, Int>? = null, val draws: Int = 0, val replace: Boolean = true, val tasks: List<String>? = null, // experiment
    val canvas: GeoCanvas? = null, val tools: List<String>? = null, val given: GeoGiven? = null,                  // geo
    val note: String? = null,                  // notebook
) {
    fun labelList(): List<String>? = (labels as? kotlinx.serialization.json.JsonArray)?.map { it.jsonPrimitive.content }
    fun labelMap(): Map<String, String>? = (labels as? JsonObject)?.mapValues { it.value.jsonPrimitive.content }
}

object ContentLoader {
    val json = Json { ignoreUnknownKeys = true }
    fun parse(text: String): ContentPackage = json.decodeFromString(ContentPackage.serializer(), text)
}
