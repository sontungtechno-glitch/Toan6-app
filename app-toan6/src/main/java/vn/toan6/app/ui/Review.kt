package vn.toan6.app.ui

import kotlinx.serialization.Serializable
import vn.toan6.app.data.SubmissionEntity

/** Điểm và nhận xét phụ huynh cho một câu. */
@Serializable
data class ItemReview(val score: Double, val comment: String = "")

/** Phần phụ huynh chấm cho một lần nộp bài. */
@Serializable
data class ParentReview(val items: Map<String, ItemReview> = emptyMap(), val overall: String = "")

fun SubmissionEntity.results(): SubmissionResults = json.decodeFromString(SubmissionResults.serializer(), resultsJson)
fun SubmissionEntity.review(): ParentReview? = reviewJson?.let { runCatching { json.decodeFromString(ParentReview.serializer(), it) }.getOrNull() }

/** Điểm cuối cùng của một câu: điểm phụ huynh chấm (nếu có), nếu không thì điểm chấm tự động. */
fun ItemResult.finalScore(rv: ParentReview?): Double = rv?.items?.get(itemId)?.score ?: score

/** Số câu cần phụ huynh xem mà chưa được chấm. */
fun SubmissionEntity.pendingReview(): Int {
    val rv = review(); val res = runCatching { results() }.getOrNull() ?: return 0
    return res.items.count { it.needsParent && rv?.items?.containsKey(it.itemId) != true }
}
