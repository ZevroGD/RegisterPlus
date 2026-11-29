package personal.digiregnotify

import android.content.DialogInterface
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ScrollView
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.slider.Slider
import java.util.Locale

/**
 * The Marks screen with its marks editable: same average and subject list, but every subject
 * has an "Add mark" button at the top and each mark can be changed or removed. It works
 * on a copy; nothing is sent to the school or saved, and leaving the screen drops the changes.
 */
class MarksEditActivity : BaseActivity() {

    private lateinit var source: List<SubjectSummary>
    private lateinit var editor: MarksEditor
    private lateinit var adapter: SubjectOverviewAdapter
    private lateinit var averageCard: View
    private lateinit var overallAverage: TextView
    private lateinit var overallDiff: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val subjects = MarksEditData.subjects
        if (subjects.isEmpty()) { // e.g. the app was restarted while this screen was open
            finish()
            return
        }
        source = subjects
        editor = MarksEditor(source)
        setContentView(R.layout.activity_marks_edit)

        findViewById<ImageButton>(R.id.editBackButton).setOnClickListener { finish() }
        averageCard = findViewById(R.id.editAverageCard)
        overallAverage = findViewById(R.id.editOverallAverage)
        overallDiff = findViewById(R.id.editOverallDiff)
        findViewById<TextView>(R.id.editSubjectsTitle).text = "All subjects · ${source.size}"

        adapter = SubjectOverviewAdapter(
            emptyList(), editor,
            onAddMark = { summary -> showAddDialog(summary) },
            onTarget = { summary -> showTargetDialog(summary) },
            onEdited = { refreshSummary() }
        )
        val recycler = findViewById<RecyclerView>(R.id.editSubjectsRecycler)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter
        // A re-drawn subject must not cross-fade with its old picture (it would flicker).
        (recycler.itemAnimator as? androidx.recyclerview.widget.SimpleItemAnimator)?.supportsChangeAnimations = false
        adapter.updateRows(source.map { s ->
            SubjectOverviewRow(
                summary = s,
                displayName = SubjectNames.nameFor(this, s.name),
                color = SubjectColors.colorForCode(this, s.name),
                averageText = "",
                observations = MarksEditData.observations[s.subjectId].orEmpty()
            )
        })

        refreshSummary()
    }

    /** The overall average, after any change. */
    private fun refreshSummary() {
        val editedAverages = source.mapNotNull { editor.average(it) }
        val realAverages = source.mapNotNull { it.averageYear ?: it.averageSemester }
        if (editedAverages.isEmpty() && realAverages.isEmpty()) {
            averageCard.visibility = View.GONE
        } else {
            averageCard.visibility = View.VISIBLE
            val now = if (editedAverages.isEmpty()) null else editedAverages.sum() / editedAverages.size
            val real = if (realAverages.isEmpty()) null else realAverages.sum() / realAverages.size
            AnimatedNumber.set(overallAverage, 0, now) { num(it) }
            if (now != null && real != null && Math.abs(now - real) >= 0.005f) {
                val d = now - real
                overallDiff.text = (if (d > 0) "+" else "−") + num(Math.abs(d)) +
                    " from the real average (${num(real)})"
                overallDiff.setTextColor(if (d > 0) GREEN else RED)
                overallDiff.visibility = View.VISIBLE
            } else {
                overallDiff.visibility = View.GONE
            }
        }

    }

    private fun num(v: Float): String = String.format(Locale.getDefault(), "%.2f", v)

    /** Asks for everything about the new mark first; it is only added on "Add". */
    private fun showAddDialog(summary: SubjectSummary) {
        val view = layoutInflater.inflate(R.layout.dialog_add_mark, null)
        val markLabel = view.findViewById<TextView>(R.id.addMarkLabel)
        val slider = view.findViewById<Slider>(R.id.addMarkSlider)
        val weightEdit = view.findViewById<EditText>(R.id.addMarkWeight)

        val currentAvg = editor.average(summary)
        slider.valueFrom = GradeCalc.MIN_MARK.toFloat()
        slider.valueTo = GradeCalc.MAX_MARK.toFloat()
        slider.stepSize = 0.25f
        slider.value = if (currentAvg == null) 8f
        else (Math.round(currentAvg * 4) / 4f)
            .coerceIn(GradeCalc.MIN_MARK.toFloat(), GradeCalc.MAX_MARK.toFloat())
        slider.setLabelFormatter { v -> GradeFormat.format(v) }
        fun showMark() { markLabel.text = "Mark: ${GradeFormat.format(slider.value)}" }
        slider.addOnChangeListener { _, _, _ -> showMark() }
        showMark()


        val dialog = SlideDialogBuilder(this)
            .setTitle("Add a mark")
            .setView(ScrollView(this).apply { addView(view) })
            .setPositiveButton("Add", null) // set below, so a bad weight keeps the dialog open
            .setNegativeButton("Cancel", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val weight = weightEdit.text?.toString()?.trim()?.toIntOrNull()
                if (weight == null || weight < 1 || weight > 999) {
                    weightEdit.error = "Enter a number from 1 to 999"
                    return@setOnClickListener
                }
                val id = editor.add(summary.subjectId, slider.value, weight)
                adapter.markAdded(id)
                dialog.dismiss()
                adapter.notifySubject(summary.subjectId)
                refreshSummary()
            }
        }
        dialog.show()
    }

    /**
     * "What mark do I need?": asks for the average wanted and the weight of the next mark, and
     * works out the mark that gets there from the marks as they are now on this screen. It is
     * live, and the mark can be added to the list with one tap.
     */
    private fun showTargetDialog(summary: SubjectSummary) {
        val view = layoutInflater.inflate(R.layout.dialog_target_average, null)
        val currentText = view.findViewById<TextView>(R.id.targetCurrent)
        val targetEdit = view.findViewById<EditText>(R.id.targetValue)
        val targetSlider = view.findViewById<com.google.android.material.slider.Slider>(R.id.targetSlider)
        val weightEdit = view.findViewById<EditText>(R.id.targetWeight)
        val result = view.findViewById<TextView>(R.id.targetResult)

        val totals = GradeCalc.totals(editor.grades(summary.subjectId).map { it.toGrade() })
        val current = totals.average
        currentText.text = if (current == null) "No marks yet" else "Now: ${num(current.toFloat())} (calculated from the marks and weights listed)"

        // Start at the next half mark above the current average.
        val start = if (current == null) 8.0 else {
            var t = Math.ceil(current * 2.0) / 2.0
            if (t <= current + 0.001) t += 0.5
            t.coerceIn(GradeCalc.MIN_MARK, GradeCalc.MAX_MARK)
        }
        targetEdit.setText(String.format(Locale.US, "%.1f", start))
        // The slider and the box show the same number, in tenths: moving one moves the other.
        targetSlider.valueFrom = GradeCalc.MIN_MARK.toFloat()
        targetSlider.valueTo = GradeCalc.MAX_MARK.toFloat()
        targetSlider.stepSize = 0.1f
        fun slideTo(v: Double) {
            targetSlider.value = (Math.round(v * 10.0) / 10.0).toFloat()
                .coerceIn(GradeCalc.MIN_MARK.toFloat(), GradeCalc.MAX_MARK.toFloat())
        }
        slideTo(start)

        var needed: Float? = null // the mark that can be added, when there is one
        var addButton: View? = null

        fun refresh() {
            needed = null
            val target = targetEdit.text.toString().trim().replace(',', '.').toDoubleOrNull()
            val weight = weightEdit.text.toString().trim().toIntOrNull()
            if (target != null && target >= GradeCalc.MIN_MARK && target <= GradeCalc.MAX_MARK) slideTo(target)
            if (target == null || target < GradeCalc.MIN_MARK || target > GradeCalc.MAX_MARK ||
                weight == null || weight < 1
            ) {
                result.text = "Enter an average from 4 to 10 and a weight of 1 or more"
            } else {
                val x = GradeCalc.neededMark(totals, target, weight)!!
                if (x <= GradeCalc.MIN_MARK) {
                    result.text = "Any mark keeps you at ${String.format(Locale.getDefault(), "%.2f", target)} or above"
                } else if (x > GradeCalc.MAX_MARK + 1e-9) {
                    val best = (totals.weightedSum + GradeCalc.MAX_MARK * weight) / (totals.weight + weight)
                    result.text = "Not reachable: even a 10 gives only ${String.format(Locale.getDefault(), "%.2f", best)}"
                } else {
                    // Marks come in quarter steps: the smallest one that is enough.
                    val mark = (Math.ceil(x * 4.0 - 1e-6) / 4.0).toFloat()
                        .coerceIn(GradeCalc.MIN_MARK.toFloat(), GradeCalc.MAX_MARK.toFloat())
                    needed = mark
                    result.text = "You need at least ${GradeFormat.format(mark)}  (${String.format(Locale.getDefault(), "%.2f", x)} exactly)"
                }
            }
            addButton?.isEnabled = needed != null
        }
        val watcher = object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) = refresh()
        }
        targetEdit.addTextChangedListener(watcher)
        weightEdit.addTextChangedListener(watcher)
        targetSlider.addOnChangeListener { _, v, fromUser ->
            if (fromUser) targetEdit.setText(String.format(Locale.US, "%.1f", v)) // the watcher then refreshes
        }

        val dialog = SlideDialogBuilder(this)
            .setTitle("Target average")
            .setView(ScrollView(this).apply { addView(view) })
            .setPositiveButton("Add this mark", null) // set below: it stays open when it can't add
            .setNegativeButton("Close", null)
            .create()
        dialog.setOnShowListener {
            val add = dialog.getButton(DialogInterface.BUTTON_POSITIVE)
            addButton = add
            add.setOnClickListener {
                val mark = needed ?: return@setOnClickListener
                val weight = weightEdit.text.toString().trim().toIntOrNull() ?: return@setOnClickListener
                val id = editor.add(summary.subjectId, mark, weight)
                adapter.markAdded(id)
                dialog.dismiss()
                adapter.notifySubject(summary.subjectId)
                refreshSummary()
            }
            refresh()
        }
        dialog.show()
    }

    companion object {
        private val GREEN = Color.parseColor("#43A047")
        private val RED = Color.parseColor("#EF5350")
    }
}
