package dev.alaev.rezkatv.rezka

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import dev.alaev.rezkatv.R

class LiveScheduleAdapter(private val onClick: (LiveProgram) -> Unit) :
    RecyclerView.Adapter<LiveScheduleAdapter.Holder>() {

    private var items: List<LiveProgram> = emptyList()
    private var nowMs = 0L

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val time: TextView = view.findViewById(R.id.program_time)
        val title: TextView = view.findViewById(R.id.program_title)
        val state: TextView = view.findViewById(R.id.program_state)
        val progress: ProgressBar = view.findViewById(R.id.program_progress)
    }

    fun submit(list: List<LiveProgram>, timeMs: Long) {
        val diff = DiffUtil.calculateDiff(Diff(items, list))
        items = list
        diff.dispatchUpdatesTo(this)
        updateTime(timeMs)
    }

    fun updateTime(timeMs: Long) {
        nowMs = timeMs
        if (items.isNotEmpty()) notifyItemRangeChanged(0, items.size, Unit)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_live_program, parent, false)
        val holder = Holder(view)
        view.setOnClickListener { items.getOrNull(holder.bindingAdapterPosition)?.let(onClick) }
        return holder
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val p = items[position]
        holder.time.text = LiveSchedule.formatTimeRange(p)
        holder.title.text = p.title
        bindState(holder, p)
    }

    override fun onBindViewHolder(holder: Holder, position: Int, payloads: MutableList<Any>) {
        if (payloads.isEmpty()) onBindViewHolder(holder, position) else bindState(holder, items[position])
    }

    private fun bindState(holder: Holder, p: LiveProgram) {
        val kind = LiveSchedule.kind(p, nowMs)
        val action = LiveSchedule.action(p, nowMs)
        holder.itemView.isActivated = kind == LiveSchedule.Kind.NOW
        val alpha = if (action == LiveSchedule.Action.NONE) DIM_ALPHA else 1f
        holder.time.alpha = alpha
        holder.title.alpha = alpha
        holder.state.alpha = alpha
        val badge = when {
            kind == LiveSchedule.Kind.NOW -> R.string.now_playing
            kind == LiveSchedule.Kind.PAST && action == LiveSchedule.Action.NONE -> R.string.live_unavailable
            else -> 0
        }
        holder.state.visibility = if (badge != 0) View.VISIBLE else View.GONE
        if (badge != 0) holder.state.setText(badge)
        holder.progress.visibility = if (kind == LiveSchedule.Kind.NOW) View.VISIBLE else View.GONE
        if (kind == LiveSchedule.Kind.NOW) {
            holder.progress.progress = (LiveSchedule.progress(p, nowMs) * PROGRESS_MAX).toInt()
        }
    }

    override fun getItemCount() = items.size

    private class Diff(private val old: List<LiveProgram>, private val new: List<LiveProgram>) : DiffUtil.Callback() {
        override fun getOldListSize() = old.size
        override fun getNewListSize() = new.size
        override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int) =
            old[oldItemPosition].id == new[newItemPosition].id
        override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int) =
            old[oldItemPosition] == new[newItemPosition]
    }

    private companion object {
        const val PROGRESS_MAX = 1000
        const val DIM_ALPHA = 0.45f
    }
}
