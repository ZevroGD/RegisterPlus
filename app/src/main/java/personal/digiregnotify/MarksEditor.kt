package personal.digiregnotify

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Hands what the Marks screen loaded over to the edit screen. */
object MarksEditData {
    var subjects: List<SubjectSummary> = emptyList() // every subject, grades or not
    var observations: Map<Int, List<Observation>> = emptyMap()
}

/** One mark on the edit screen: a copy that can be changed, removed or added. */
class EditableGrade(
    val id: Int,
    var value: Float,
    var weight: Int,
    val semester: Int,
    val type: String,
    val name: String,
    val description: String,
    val isoDate: String,
    val typeId: String,
    val created: String,
    val added: Boolean,
    val originalValue: Float?,
    val originalWeight: Int?
) {
    val title: String
        get() = listOf(type, name, description).map { it.trim() }.filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }.joinToString(" · ").ifBlank { "Grade" }

    val changed: Boolean get() = !added && (value != originalValue || weight != originalWeight)

    fun toGrade() = SubjectGrade(value, isoDate, type, weight, description, semester, name, typeId, created)
}

/**
 * The marks of every subject, as editable copies. Nothing here is sent to the school or saved;
 * [reset] goes back to the real marks.
 */
class MarksEditor(private val source: List<SubjectSummary>) {

    private var nextId = 0
    private val bySubject = LinkedHashMap<Int, MutableList<EditableGrade>>() // newest first
    private val isoDate = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    init { reset() }

    fun reset() {
        bySubject.clear()
        for (s in source) {
            bySubject[s.subjectId] = s.grades.asReversed().map { g ->
                EditableGrade(
                    id = nextId++, value = g.value, weight = g.weight, semester = g.semester,
                    type = g.type, name = g.name, description = g.description, isoDate = g.date,
                    typeId = g.typeId, created = g.created, added = false, originalValue = g.value, originalWeight = g.weight
                )
            }.toMutableList()
        }
    }

    fun grades(subjectId: Int): MutableList<EditableGrade> =
        bySubject.getOrPut(subjectId) { mutableListOf() }

    /** The subject's marks oldest to newest, for the charts. */
    fun chronological(subjectId: Int): List<SubjectGrade> =
        grades(subjectId).map { it.toGrade() }.sortedBy { it.date }

    fun isModified(s: SubjectSummary): Boolean {
        val list = grades(s.subjectId)
        return list.size != s.grades.size || list.any { it.added || it.changed }
    }

    /** The school's own average while the subject is untouched; calculated from the marks and
     *  weights once it has been changed. */
    fun average(s: SubjectSummary): Float? =
        if (!isModified(s)) s.averageYear ?: s.averageSemester
        else GradeCalc.totals(grades(s.subjectId).map { it.toGrade() }).average?.toFloat()

    /** Adds a mark at the top of the subject's list; returns its id. */
    fun add(subjectId: Int, value: Float, weight: Int): Int {
        val grade = EditableGrade(
            id = nextId++, value = value, weight = weight, semester = 0,
            type = "Added mark", name = "", description = "", isoDate = isoDate.format(Date()),
            typeId = "", created = "", added = true, originalValue = null, originalWeight = null
        )
        grades(subjectId).add(0, grade)
        return grade.id
    }

    fun remove(subjectId: Int, g: EditableGrade) {
        grades(subjectId).remove(g)
    }
}
