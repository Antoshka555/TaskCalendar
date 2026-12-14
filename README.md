Календарь задач

Учебное Android-приложение для планирования задач: календарь, список задач,
напоминания, поиск, сортировка, светлая и тёмная темы.
Все данные хранятся локально.

- **Пакет:** ru.university.taskcalendar
- **minSdk / targetSdk:** 26 / 35
- **Технологии:** Kotlin, XML + Material 3, Room, MVVM, корутины, Flow/LiveData,
  AlarmManager, SharedPreferences

---

Возможности

- Календарь на месяц: переключение месяцев, выбор дня, точки на днях с задачами
- Список задач выбранного дня
- Создание, редактирование, удаление (свайп + кнопка в форме)
- Выбор даты и времени через диалоги, валидация
- Отметка «выполнено» — в форме и тапом по статусу в списке
- Напоминания (уведомления) в заданное время, отмена при удалении/изменении
- Поиск, сортировка (дата / алфавит / сначала невыполненные)
- Тёмная тема, сохранение выбора между запусками
- Пустые состояния для дня без задач и пустого поиска

---

Архитектура


Activity → ViewModel → Repository → TaskDao → Room (SQLite)


- Activity ничего не знает о БД — только `observe(LiveData)` и вызовы ViewModel
- Room Flow → LiveData → observe() → RecyclerView: список обновляется сам
- Запросы к БД — suspend в viewModelScope + Dispatchers.IO
- Дата в БД — ISO yyyy-MM-dd (для сортировки и BETWEEN), на экране — dd.MM.yyyy

---

Структура


app/src/main/java/ru/university/taskcalendar/
├── Task.kt, TaskDao.kt, AppDatabase.kt       — Room
├── TaskRepository.kt                         — слой данных
├── TaskViewModel.kt                          — логика экранов
├── CalendarActivity.kt                       — главный экран (календарь)
├── MainActivity.kt                           — все задачи, поиск, сортировка
├── AddEditTaskActivity.kt                    — форма создания/редактирования
├── SettingsActivity.kt, SettingsManager.kt   — настройки (тема, сортировка)
├── NotificationHelper.kt, ReminderScheduler.kt,
│   ReminderReceiver.kt, BootReceiver.kt      — напоминания
├── TaskAdapter.kt, CalendarAdapter.kt        — адаптеры
├── DateFormats.kt, CalendarDay.kt            — утилиты
└── TaskApplication.kt                        — настройки, тема, канал уведомлений


---

Сборка и запуск

**Требования:** Android Studio, Gradle JDK 17–25, Gradle 9.5.0, AGP 8.13.0,
Kotlin 2.2.20, KSP 2.2.20-2.0.4.

> ⚠️ Gradle 9.6.0 с AGP 8.x несовместим — использовать 9.5.0.
> KSP должен точно совпадать с версией Kotlin.

1. Открыть проект в Android Studio
2. File → Sync Project with Gradle Files
3. Build → Clean Project → Build → Rebuild Project
4. Run на эмуляторе или устройстве (API 26+)

Из терминала: ./gradlew assembleDebug (Windows: gradlew.bat assembleDebug).

При первом запуске создаётся БД с 5 демо-задачами (1–5 мая 2026),
на Android 13+ запрашивается разрешение на уведомления.

---

Проверка

- **Календарь:** стрелки меняют месяц; дни с задачами отмечены точкой;
  клик по дню выводит список задач этого дня
- **Форма:** FAB открывает создание с датой выбранного дня; клик по задаче —
  редактирование; пустой заголовок → ошибка
- **Удаление:** свайп в списке или кнопка в форме, с подтверждением
- **Поиск/сортировка:** «Все задачи» → SearchView фильтрует на лету;
  меню → «Сортировка»
- **Тема:** Настройки → «Тёмная»; после перезапуска сохраняется
- **Напоминание:** задача на +2 минуты → уведомление приходит при свёрнутом
  приложении; удаление задачи отменяет напоминание
- **Поворот экрана:** выбранный день, месяц и поля формы сохраняются

Логи: tag:TaskViewModel, tag:CalendarActivity, tag:ReminderScheduler.
