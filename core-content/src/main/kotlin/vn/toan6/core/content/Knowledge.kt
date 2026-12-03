package vn.toan6.core.content

import kotlinx.serialization.Serializable

/*
 * "Kiến thức cần nhớ" ở đầu mỗi bài học (assets/kien_thuc/Cxx.json).
 * Cấu trúc theo trình tự học: Ý chính → Mục tiêu → Khái niệm → Quy tắc, công thức → Ví dụ mẫu
 * → Lỗi hay gặp → Mẹo nhớ → Tự kiểm tra. Bài ôn tập có thêm Sơ đồ chương.
 */
@Serializable data class KnowledgePackage(val chapter: String, val lessons: List<LessonKnowledge>)

@Serializable data class LessonKnowledge(
    val id: String,
    val tomTat: String,                                   // ý chính của bài, 1–2 câu
    val mucTieu: List<String> = emptyList(),              // học xong em sẽ biết
    val soDo: List<ChapterNode> = emptyList(),            // chỉ bài ôn tập: sơ đồ các bài trong chương
    val khaiNiem: List<Concept> = emptyList(),            // định nghĩa
    val quyTac: List<Rule> = emptyList(),                 // tính chất, quy tắc, công thức
    val viDuMau: List<WorkedExample> = emptyList(),       // ví dụ mẫu ngắn
    val loiSai: List<Mistake> = emptyList(),              // lỗi hay gặp
    val meoNho: List<String> = emptyList(),               // mẹo ghi nhớ
    val tuKiemTra: List<QuickCheck> = emptyList(),        // câu hỏi nhanh, chạm để xem đáp án
)
@Serializable data class Concept(val ten: String, val noiDung: String, val viDu: String? = null)
@Serializable data class Rule(val ten: String, val noiDung: String, val congThuc: String? = null)
@Serializable data class WorkedExample(val de: String, val cacBuoc: List<String>, val ketQua: String)
@Serializable data class Mistake(val sai: String, val dung: String, val viSao: String)
@Serializable data class QuickCheck(val hoi: String, val dap: String)
@Serializable data class ChapterNode(val ten: String, val y: List<String>)

object KnowledgeLoader {
    fun parse(text: String): KnowledgePackage = ContentLoader.json.decodeFromString(KnowledgePackage.serializer(), text)
}
