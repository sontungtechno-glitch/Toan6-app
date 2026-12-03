package vn.toan6.app.ui

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import vn.toan6.app.Toan6App
import vn.toan6.app.data.*
import vn.toan6.core.content.Exercise
import vn.toan6.core.grading.Grader

@Serializable
data class ItemResult(val itemId: String, val answerText: String, val state: ItemState, val answer: JsonObject,
                      val score: Double, val code: String, val feedback: String, val needsParent: Boolean,
                      val max: Double = 1.0)

@Serializable
data class SubmissionResults(val exerciseId: String, val items: List<ItemResult>)

val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

class ExerciseViewModel(private val app: Toan6App, val exerciseId: String) : ViewModel() {
    val exercise: Exercise = app.content.exercise(exerciseId)!!
    private val dao = app.db.dao()
    val states = mutableStateMapOf<String, ItemState>()
    val focus = mutableStateOf<Pair<String, String>?>(null)
    /** Thứ tự các ô nhập trên màn hình (theo thứ tự hiện ra), để phím "Ô tiếp" nhảy sang ô kế tiếp. */
    private val slotOrder = LinkedHashSet<Pair<String, String>>()
    fun registerSlot(itemId: String, slot: String) { slotOrder += itemId to slot }
    /** Ô nhập ngay sau ô đang chọn, null nếu đang ở ô cuối. */
    fun nextSlot(): Pair<String, String>? { val l = slotOrder.toList(); val i = l.indexOf(focus.value); return if (i >= 0) l.getOrNull(i + 1) else null }
    val loaded = mutableStateOf(false)
    var startedAt = System.currentTimeMillis(); private set
    private var editCount = 0

    init {
        viewModelScope.launch {
            val drafts = withContext(Dispatchers.IO) { dao.drafts(exerciseId) }
            drafts.forEach { d -> states[d.itemId] = runCatching { json.decodeFromString<ItemState>(d.stateJson) }.getOrDefault(ItemState()) }
            val s = withContext(Dispatchers.IO) { dao.session(exerciseId) }
            if (s != null) { startedAt = s.startedAt; editCount = s.editCount }
            else withContext(Dispatchers.IO) { dao.saveSession(SessionEntity(exerciseId, startedAt)) }
            loaded.value = true
        }
    }

    fun state(itemId: String) = states[itemId] ?: ItemState()

    fun update(itemId: String, f: (ItemState) -> ItemState) {
        val ns = f(state(itemId)); states[itemId] = ns; editCount++
        val snapshot = json.encodeToString(ns)
        viewModelScope.launch(Dispatchers.IO) {
            dao.saveDraft(DraftEntity(itemId, exerciseId, snapshot, System.currentTimeMillis()))
            dao.saveSession(SessionEntity(exerciseId, startedAt, editCount = editCount))
        }
    }

    fun setSlot(itemId: String, key: String, v: String) = update(itemId) { it.copy(slots = it.slots + (key to v)) }

    /** Phím của bàn phím toán. */
    fun key(k: String) {
        val (itemId, slot) = focus.value ?: return
        if (k == "done") { focus.value = nextSlot(); return }
        if (k == "hide") { focus.value = null; return }
        val cur = state(itemId).slots[slot] ?: ""
        val next = when (k) {
            "back" -> cur.dropLast(1)
            "neg" -> if (cur.contains('/')) { val (a, b) = cur.split('/', limit = 2); if (b.startsWith("-")) "$a/${b.drop(1)}" else if (cur.startsWith("-")) cur.drop(1) else "-$cur" } else if (cur.startsWith("-")) cur.drop(1) else "-$cur"
            "frac" -> if (cur.contains('/')) cur else "$cur/"
            "mixed" -> if (cur.isEmpty() || cur.contains(' ') || cur.contains('/')) cur else "$cur "
            "comma" -> if (cur.contains('/') || cur.contains(',')) cur else (if (cur.isEmpty()) "0," else "$cur,")
            else -> cur + k
        }
        setSlot(itemId, slot, next)
    }

    fun toggle(itemId: String, value: String, multi: Boolean, prefix: String = "") = update(itemId) { st ->
        val full = prefix + value
        val others = st.selected.filterNot { it.startsWith(prefix) }
        val mine = st.selected.filter { it.startsWith(prefix) }
        val newMine = if (multi) (if (full in mine) mine - full else mine + full) else listOf(full)
        st.copy(selected = others + newMine)
    }

    fun unanswered(): Int = exercise.items.count { !AnswerMapper.answered(it, state(it.id)) }
    fun gradedCount(): Int = exercise.items.count { !it.isNotebook() }

    suspend fun submit(): Long {
        focus.value = null
        val results = exercise.items.map { item ->
            val st = state(item.id)
            val ans = AnswerMapper.toJson(item, st)
            val g = runCatching { Grader.grade(item.rule, ans) }.getOrElse { vn.toan6.core.grading.GradeResult(0.0, "unreadable", "Chưa đọc được đáp án.") }
            val mx = item.maxScore()
            ItemResult(item.id, AnswerMapper.describe(item, st), st, ans, g.score * mx, g.code, g.feedback,
                mx > 0 && item.workArea && (st.work.isNotBlank() || st.ink.isNotEmpty()), mx)
        }
        val res = SubmissionResults(exerciseId, results)
        val now = System.currentTimeMillis()
        return withContext(Dispatchers.IO) {
            val id = dao.insertSubmission(SubmissionEntity(exerciseId = exerciseId, submittedAt = now, durationMillis = now - startedAt,
                score = results.sumOf { it.score }, maxScore = results.sumOf { it.max }, resultsJson = json.encodeToString(res)))
            dao.clearDrafts(exerciseId); dao.clearSession(exerciseId)
            id
        }
    }
}
