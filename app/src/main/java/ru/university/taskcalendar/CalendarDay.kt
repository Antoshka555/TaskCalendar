package ru.university.taskcalendar

/**
 * Одна ячейка сетки календаря (7 столбцов × N строк).
 *
 * date == null → пустая ячейка для выравнивания первой недели месяца.
 */
data class CalendarDay(
    val date: String?,        // ISO "yyyy-MM-dd" или null
    val dayOfMonth: Int?,     // 1..31 или null
    val isToday: Boolean,
    val isSelected: Boolean,
    val hasTasks: Boolean
)