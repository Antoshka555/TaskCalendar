package ru.university.taskcalendar

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView

/**
 * Задания 26–27: адаптер сетки календаря (7 столбцов).
 * Рисует число дня, отметку «сегодня», выделение выбранного дня
 * и точку под числом, если на этот день есть задачи.
 */
class CalendarAdapter(
    private val onDayClick: (String) -> Unit
) : ListAdapter<CalendarDay, CalendarAdapter.DayViewHolder>(DIFF) {

    class DayViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val dayNumber: TextView = itemView.findViewById(R.id.dayNumber)
        val taskDot: View = itemView.findViewById(R.id.taskDot)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DayViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_calendar_day, parent, false)
        return DayViewHolder(view)
    }

    override fun onBindViewHolder(holder: DayViewHolder, position: Int) {
        val ctx = holder.itemView.context
        val cell = getItem(position)

        // Пустая ячейка для выравнивания первой недели месяца
        if (cell.date == null || cell.dayOfMonth == null) {
            holder.dayNumber.text = ""
            holder.dayNumber.background = null
            holder.dayNumber.setTextColor(ContextCompat.getColor(ctx, R.color.day_text))
            holder.taskDot.visibility = View.INVISIBLE
            holder.itemView.setOnClickListener(null)
            holder.itemView.isClickable = false
            return
        }

        holder.itemView.isClickable = true
        holder.dayNumber.text = cell.dayOfMonth.toString()
        holder.taskDot.visibility = if (cell.hasTasks) View.VISIBLE else View.INVISIBLE

        when {
            cell.isSelected -> {
                holder.dayNumber.setBackgroundResource(R.drawable.bg_day_selected)
                holder.dayNumber.setTextColor(
                    ContextCompat.getColor(ctx, R.color.day_selected_text)
                )
            }
            cell.isToday -> {
                holder.dayNumber.setBackgroundResource(R.drawable.bg_day_today)
                holder.dayNumber.setTextColor(
                    ContextCompat.getColor(ctx, R.color.day_today_text)
                )
            }
            else -> {
                holder.dayNumber.background = null
                holder.dayNumber.setTextColor(ContextCompat.getColor(ctx, R.color.day_text))
            }
        }

        holder.itemView.setOnClickListener {
            cell.date?.let(onDayClick)
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<CalendarDay>() {
            override fun areItemsTheSame(oldItem: CalendarDay, newItem: CalendarDay) =
                oldItem.date == newItem.date

            override fun areContentsTheSame(oldItem: CalendarDay, newItem: CalendarDay) =
                oldItem == newItem
        }
    }
}