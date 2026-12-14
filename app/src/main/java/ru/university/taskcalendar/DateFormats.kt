package ru.university.taskcalendar

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * Единое место для форматов даты и времени.
 *
 * В БД дата хранится в ISO-формате "yyyy-MM-dd":
 *   - так работает корректная сортировка ORDER BY date ASC;
 *   - так проще миграции и совместимость.
 *
 * На экране показываем привычный "dd.MM.yyyy".
 */
object DateFormats {

    private val DB_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val DISPLAY_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val TIME = DateTimeFormatter.ofPattern("HH:mm")

    // --- дата ---

    /** Разбор строки из БД ("2026-05-01"). */
    fun parseDbDate(value: String?): LocalDate? = try {
        value?.let { LocalDate.parse(it.trim(), DB_DATE) }
    } catch (e: DateTimeParseException) {
        null
    }

    /** Разбор строки с экрана ("01.05.2026"). */
    fun parseDisplayDate(value: String?): LocalDate? = try {
        value?.let { LocalDate.parse(it.trim(), DISPLAY_DATE) }
    } catch (e: DateTimeParseException) {
        null
    }

    /** LocalDate → строка для БД ("2026-05-01"). */
    fun toDbDate(date: LocalDate): String = date.format(DB_DATE)

    /** LocalDate → строка для экрана ("01.05.2026"). */
    fun toDisplayDate(date: LocalDate): String = date.format(DISPLAY_DATE)

    /** Строка из БД ("2026-05-01") → строка для экрана ("01.05.2026"). */
    fun dbToDisplay(value: String): String =
        parseDbDate(value)?.format(DISPLAY_DATE) ?: value

    // --- время ---

    /** Разбор строки времени ("09:00"). */
    fun parseTime(value: String?): LocalTime? = try {
        value?.let { LocalTime.parse(it.trim(), TIME) }
    } catch (e: DateTimeParseException) {
        null
    }

    /** LocalTime → строка для БД и экрана ("09:00"). */
    fun formatTime(time: LocalTime): String = time.format(TIME)
}