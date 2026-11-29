package personal.digiregnotify

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.checkbox.MaterialCheckBox
import java.text.SimpleDateFormat
import java.util.Locale

private const val VIEW_TYPE_HEADER = 0
private const val VIEW_TYPE_ITEM = 1
private const val VIEW_TYPE_EMPTY = 2
private const val VIEW_TYPE_MESSAGE = 3
private const val VIEW_TYPE_MARK = 4

/**
 * [onToggle] is called when the user ticks/unticks an item. The owner talks to the server and
 * then re-renders the list, which resets every checkbox to the authoritative state, so a
 * failed request simply snaps the box back. [onLoadMessage]/[onMarkMessageRead] do the same
 * job for the unread-message rows at the top of the list.
 */
class HomeworkAdapter(
    private var rows: List<HomeworkRow>,
    private val onToggle: (DashboardItem, Boolean) -> Unit,
    private val onLoadMessage: (MessageSummary, (MessageSummary?) -> Unit) -> Unit,
    private val onMarkMessageRead: (MessageSummary) -> Unit,
    private val onMarkNoticeRead: (UnreadNotification) -> Unit = {},
    private val onOpenNotice: (UnreadNotification) -> Unit = {},
    private val onOpenSubmission: (Submission) -> Unit = {}
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    class HeaderViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val label: TextView = view.findViewById(R.id.headerLabel)
        val info: TextView = view.findViewById(R.id.headerInfo)
        val panel: LinearLayout = view.findViewById(R.id.headerDeletedPanel)
    }

    class ItemViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val checkbox: MaterialCheckBox = view.findViewById(R.id.itemCheckbox)
        val subjectBadge: TextView = view.findViewById(R.id.itemSubjectBadge)
        val category: TextView = view.findViewById(R.id.itemCategory)
        val subject: TextView = view.findViewById(R.id.itemSubject)
        val gradeValue: TextView = view.findViewById(R.id.itemGradeValue)
        val info: TextView = view.findViewById(R.id.itemInfoButton)
        val attachButton: TextView = view.findViewById(R.id.itemAttachButton)
        val attachPanel: LinearLayout = view.findViewById(R.id.itemAttachPanel)
        val historyPanel: LinearLayout = view.findViewById(R.id.itemHistoryPanel)
        // The card's normal outline, to go back to when it isn't coloured by urgency.
        val card: MaterialCardView? = view as? MaterialCardView
        val defaultStroke = card?.strokeColorStateList
        val defaultStrokeWidth = card?.strokeWidth ?: 0
    }

    class EmptyViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val text: TextView = view as TextView
    }

    class MessageViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val from: TextView = view.findViewById(R.id.unreadRowFrom)
        val subject: TextView = view.findViewById(R.id.unreadRowSubject)
        val openButton: MaterialButton = view.findViewById(R.id.unreadRowOpenButton)
        val markReadButton: MaterialButton = view.findViewById(R.id.unreadRowMarkReadButton)
        val panel: LinearLayout = view.findViewById(R.id.unreadRowPanel)
    }

    class MarkViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val kind: TextView = view.findViewById(R.id.unreadMarkKind)
        val text: TextView = view.findViewById(R.id.unreadMarkText)
        val openButton: MaterialButton = view.findViewById(R.id.unreadMarkOpenButton)
        val markReadButton: MaterialButton = view.findViewById(R.id.unreadMarkReadButton)
    }

    // Full text of unread messages already fetched, and which of them are open.
    private val fullMessages = mutableMapOf<Long, MessageSummary>()
    private val openMessages = mutableSetOf<Long>()

    // Which info panels are open, so they stay open when the list is re-rendered.
    private val openPanels = mutableSetOf<String>()
    private val timeFormat = SimpleDateFormat("dd.MM.yy HH:mm", Locale.getDefault())

    private fun addLine(panel: LinearLayout, time: String, text: String) {
        val line = LayoutInflater.from(panel.context).inflate(R.layout.item_history_line, panel, false)
        line.findViewById<TextView>(R.id.historyLineTime).text = time
        line.findViewById<TextView>(R.id.historyLineText).text = text
        panel.addView(line)
    }

    private fun versionText(title: String, subtitle: String, deadline: String): String {
        val due = DueDateFormat.parse(deadline)?.let { " (due ${DueDateFormat.dayLabel(it)})" } ?: ""
        val body = listOf(title, subtitle).filter { it.isNotBlank() }.joinToString(": ")
        return body.ifBlank { "(empty)" } + due
    }

    /** Sets a panel open/closed without animation (used when a row is (re)bound). */
    private fun restorePanel(panel: View, open: Boolean) {
        panel.visibility = if (open) View.VISIBLE else View.GONE
        panel.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
        panel.alpha = 1f
    }

    private fun togglePanel(id: String, panel: View) {
        if (id in openPanels) {
            openPanels.remove(id)
            Expand.collapse(panel)
        } else {
            openPanels.add(id)
            Expand.expand(panel)
        }
    }

    /** Inflates a few rows ahead of time, one small step at a time, and parks them in the
     *  recycler's pool. Without it the first list has to inflate every visible row in a single
     *  frame, which is the stutter right after loading. */
    fun prewarm(rv: RecyclerView) {
        val pool = rv.recycledViewPool
        pool.setMaxRecycledViews(VIEW_TYPE_ITEM, 20)
        pool.setMaxRecycledViews(VIEW_TYPE_HEADER, 10)
        pool.setMaxRecycledViews(VIEW_TYPE_EMPTY, 6)
        val plan = ArrayDeque<Int>()
        repeat(10) { plan.add(VIEW_TYPE_ITEM) }
        repeat(4) { plan.add(VIEW_TYPE_HEADER) }
        repeat(2) { plan.add(VIEW_TYPE_EMPTY) }
        fun step() {
            val type = plan.removeFirstOrNull() ?: return
            pool.putRecycledView(createViewHolder(rv, type))
            rv.postDelayed({ step() }, 40)
        }
        rv.postDelayed({ step() }, 300)
    }

    fun updateRows(newRows: List<HomeworkRow>) {
        rows = newRows
        notifyDataSetChanged()
    }

    private var attachedList: RecyclerView? = null

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        attachedList = recyclerView
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        attachedList = null
    }

    /**
     * With "Colour homework by time left" on (Settings → Extras), the outline of a card turns red,
     * orange or yellow as its deadline gets close. Ticked-off items keep the normal outline.
     */
    private fun applyUrgency(h: ItemViewHolder, item: DashboardItem) {
        val card = h.card ?: return
        var color: Int? = null
        if (ExtraPrefs.isUrgencyColors(card.context) && item.type == "gradeGroup" && !item.checked) {
            val due = DueDateFormat.parse(item.deadline)?.time
            if (due != null) {
                val hoursLeft = (due - System.currentTimeMillis()) / 3_600_000.0
                color = when {
                    hoursLeft < 24 -> Color.rgb(229, 72, 77) // overdue, or within a day
                    hoursLeft < 48 -> Color.rgb(245, 140, 36)
                    hoursLeft < 96 -> Color.rgb(232, 190, 50)
                    else -> null
                }
            }
        }
        if (color != null) {
            card.strokeColor = color
            card.strokeWidth = (2 * card.resources.displayMetrics.density).toInt()
        } else {
            h.defaultStroke?.let { card.setStrokeColor(it) }
            card.strokeWidth = h.defaultStrokeWidth
        }
    }

    /**
     * An unread message was marked as read: its row slides off to the right, then is removed so
     * the rows below glide up into the gap.
     */
    fun dismissMessage(id: Long) = dismissRow { it is HomeworkRow.UnreadMessage && it.message.id == id }

    fun dismissNotice(notificationId: String) =
        dismissRow { it is HomeworkRow.UnreadMark && it.notice.notificationId == notificationId }

    private fun dismissRow(match: (HomeworkRow) -> Boolean) {
        fun indexNow() = rows.indexOfFirst(match)
        fun remove() {
            val index = indexNow()
            if (index < 0) return
            rows = rows.toMutableList().also { it.removeAt(index) }
            notifyItemRemoved(index)
        }
        val index = indexNow()
        if (index < 0) return
        val view = attachedList?.findViewHolderForAdapterPosition(index)?.itemView
        if (view == null) { // not on screen: nothing to animate
            remove()
            return
        }
        view.animate()
            .translationX(view.width.toFloat())
            .alpha(0f)
            .setDuration(260)
            .setInterpolator(android.view.animation.AccelerateInterpolator(1.4f))
            .withEndAction { remove() }
            .start()
    }

    override fun getItemViewType(position: Int): Int =
        when (rows[position]) {
            is HomeworkRow.DateHeader -> VIEW_TYPE_HEADER
            is HomeworkRow.Item -> VIEW_TYPE_ITEM
            is HomeworkRow.EmptyNote -> VIEW_TYPE_EMPTY
            is HomeworkRow.UnreadMessage -> VIEW_TYPE_MESSAGE
            is HomeworkRow.UnreadMark -> VIEW_TYPE_MARK
        }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            VIEW_TYPE_HEADER -> HeaderViewHolder(inflater.inflate(R.layout.item_homework_header, parent, false))
            VIEW_TYPE_EMPTY -> EmptyViewHolder(inflater.inflate(R.layout.item_homework_empty, parent, false))
            VIEW_TYPE_MESSAGE -> MessageViewHolder(inflater.inflate(R.layout.item_unread_message_row, parent, false))
            VIEW_TYPE_MARK -> MarkViewHolder(inflater.inflate(R.layout.item_unread_mark_row, parent, false))
            else -> ItemViewHolder(inflater.inflate(R.layout.item_homework, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = rows[position]) {
            is HomeworkRow.DateHeader -> {
                val h = holder as HeaderViewHolder
                h.label.text = row.label
                if (row.deleted.isEmpty()) {
                    h.info.visibility = View.GONE
                    h.panel.visibility = View.GONE
                } else {
                    val id = "deleted:${row.label}"
                    h.info.visibility = View.VISIBLE
                    h.info.text = "ⓘ ${row.deleted.size} deleted"
                    h.panel.removeAllViews()
                    for (d in row.deleted.sortedBy { it.ts }) {
                        val subject = d.label.takeIf { it.isNotBlank() }
                            ?.let { SubjectNames.nameFor(h.itemView.context, it) + " — " } ?: ""
                        addLine(
                            h.panel, "Deleted ${timeFormat.format(java.util.Date(d.ts))}",
                            subject + versionText(d.title, d.subtitle, "")
                        )
                    }
                    restorePanel(h.panel, id in openPanels)
                    h.info.setOnClickListener { togglePanel(id, h.panel) }
                }
            }
            is HomeworkRow.EmptyNote -> {
                (holder as EmptyViewHolder).text.text = row.text
            }
            is HomeworkRow.UnreadMark -> {
                val h = holder as MarkViewHolder
                val notice = row.notice
                h.itemView.translationX = 0f // a row that slid out may be reused
                h.itemView.alpha = 1f
                val (mark, what) = UnreadNotification.splitMark(notice.gradeText)
                h.kind.text = when {
                    notice.type != "grade" -> "New observation"
                    mark.isEmpty() -> "New entry"
                    else -> "New grade"
                }
                h.text.text = if (mark.isNotEmpty()) "$mark — $what" else what
                h.markReadButton.isEnabled = true
                h.openButton.setOnClickListener { onOpenNotice(notice) }
                h.markReadButton.setOnClickListener {
                    h.markReadButton.isEnabled = false
                    onMarkNoticeRead(notice)
                }
            }
            is HomeworkRow.UnreadMessage -> {
                val h = holder as MessageViewHolder
                val message = row.message
                h.itemView.translationX = 0f // a row that slid out may be reused
                h.itemView.alpha = 1f
                h.from.text = message.fromName.ifBlank { "Unknown sender" }
                h.subject.text = message.subject.ifBlank { "(no subject)" }
                h.itemView.tag = message.id
                val isOpen = message.id in openMessages
                h.openButton.text = if (isOpen) "Hide" else "Open"
                h.panel.visibility = if (isOpen) View.VISIBLE else View.GONE
                h.panel.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
                h.panel.alpha = 1f
                fullMessages[message.id]?.let { Attachments.fillMessagePanel(h.panel, it) }
                h.openButton.setOnClickListener {
                    if (message.id in openMessages) {
                        openMessages.remove(message.id)
                        h.openButton.text = "Open"
                        Expand.collapse(h.panel)
                    } else {
                        openMessages.add(message.id)
                        h.openButton.text = "Hide"
                        val known = fullMessages[message.id]
                        if (known != null) {
                            Attachments.fillMessagePanel(h.panel, known)
                        } else {
                            // The unread list only knows sender and subject; fetch the text now.
                            h.panel.removeAllViews()
                            h.panel.addView(TextView(h.itemView.context).apply {
                                text = "Loading…"
                                alpha = 0.6f
                                setPadding(0, 10, 0, 0)
                            })
                            onLoadMessage(message) { full ->
                                if (full != null) fullMessages[message.id] = full
                                if (h.itemView.tag == message.id) { // still showing this message
                                    if (full != null) Attachments.fillMessagePanel(h.panel, full)
                                    else (h.panel.getChildAt(0) as? TextView)?.text = "Could not load the message"
                                }
                            }
                        }
                        Expand.expand(h.panel)
                    }
                }
                h.markReadButton.setOnClickListener {
                    h.markReadButton.isEnabled = false
                    onMarkMessageRead(message)
                }
            }
            is HomeworkRow.Item -> {
                val h = holder as ItemViewHolder
                val item = row.item
                val context = h.itemView.context
                applyUrgency(h, item)

                // "label" is the school's own subject code (verified against the marks
                // endpoint). Shown as its custom name/color if set in Settings, else the
                // raw code with the default palette color.
                val code = item.label.ifBlank { null }
                if (code != null) {
                    h.subjectBadge.text = SubjectNames.nameFor(context, code)
                    h.subjectBadge.visibility = View.VISIBLE
                    val color = SubjectColors.colorForCode(context, code)
                    (h.subjectBadge.background.mutate() as GradientDrawable).setColor(color)
                    h.subjectBadge.setTextColor(SubjectColors.readableTextColor(color))
                } else {
                    h.subjectBadge.visibility = View.GONE
                }

                h.category.text = item.title.ifBlank { "Item" }
                h.subject.text = item.subtitle.ifBlank { "(no description)" }

                // Attachments ("Anhang"): a paperclip appears when the homework has a written
                // description, links or files; tapping it slides them open.
                if (item.submissions.isEmpty()) {
                    h.attachButton.visibility = View.GONE
                    h.attachPanel.visibility = View.GONE
                } else {
                    val id = "attach:${item.type}:${item.id}"
                    h.attachButton.visibility = View.VISIBLE
                    h.attachButton.text = if (item.submissions.size > 1) "📎 ${item.submissions.size}" else "📎"
                    Attachments.addViews(h.attachPanel, item.submissions, onOpenSubmission)
                    restorePanel(h.attachPanel, id in openPanels)
                    h.attachButton.setOnClickListener { togglePanel(id, h.attachPanel) }
                }

                // Edit history: an info button appears only on homework that was edited; it
                // slides open the earlier versions (newest edit first).
                if (row.versions.isEmpty()) {
                    h.info.visibility = View.GONE
                    h.historyPanel.visibility = View.GONE
                } else {
                    val id = "edited:${item.type}:${item.id}"
                    h.info.visibility = View.VISIBLE
                    h.historyPanel.removeAllViews()
                    if (row.versions.size > 1) {
                        addLine(h.historyPanel, "Edited ${row.versions.size} times", "")
                        (h.historyPanel.getChildAt(0)
                            .findViewById<TextView>(R.id.historyLineText)).visibility = View.GONE
                    }
                    // Newest edit first. Each shows what it said before that edit; what it said
                    // after is the next entry up, or the card itself.
                    for (i in row.versions.indices.reversed()) {
                        val v = row.versions[i]
                        addLine(
                            h.historyPanel, "Edited ${timeFormat.format(java.util.Date(v.ts))}",
                            "Before: ${versionText(v.title, v.subtitle, v.deadline)}"
                        )
                    }
                    restorePanel(h.historyPanel, id in openPanels)
                    h.info.setOnClickListener { togglePanel(id, h.historyPanel) }
                }

                // Marks and observations (history screen) have nothing to tick; marks show the
                // mark itself on the right.
                val tickable = item.type != "grade" && item.type != "observation"
                h.checkbox.visibility = if (tickable) View.VISIBLE else View.GONE
                if (item.type == "grade" && item.grade != null) {
                    h.gradeValue.visibility = View.VISIBLE
                    h.gradeValue.text = formatGrade(item.grade)
                } else {
                    h.gradeValue.visibility = View.GONE
                }

                h.checkbox.setOnCheckedChangeListener(null)
                h.checkbox.isChecked = item.checked
                h.checkbox.isEnabled = item.checkable
                h.checkbox.setOnCheckedChangeListener { box, isChecked ->
                    box.isEnabled = false // until the server answers and the list re-renders
                    onToggle(item, isChecked)
                }
            }
        }
    }

    /** "9.00" -> "9", "8.25" -> "8+", "6.50" -> "6/7". */
    private fun formatGrade(raw: String): String = GradeFormat.format(raw)

    override fun getItemCount(): Int = rows.size
}
