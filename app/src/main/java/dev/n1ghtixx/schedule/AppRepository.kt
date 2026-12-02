package dev.n1ghtixx.schedule

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

object AppRepository {
    private const val PREFS = "n1ghtixx_hub_prefs_v4"
    private const val KEY_DATA = "hub_state_json_v4"

    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
    private val ruLocale = Locale("ru", "RU")
    private val dateRuFmt = DateTimeFormatter.ofPattern("d MMMM", ruLocale)

    val dayNames = listOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота")
    val shortDayNames = listOf("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ")

    val availableWidgetBlocks = listOf(
        "DATE_STATUS" to "Дата и статус урока",
        "CURRENT_LESSON" to "Текущий / ближайший урок",
        "TIME_LEFT" to "Время звонка и обратный отсчёт",
        "NEXT_LESSONS" to "Следующие уроки дня",
        "NEXT_EVENT" to "Ближайшее личное событие",
        "PINNED_NOTE" to "Верхняя заметка",
        "NEXT_ALARM" to "Ближайший будильник"
    )

    fun formatDateLabel(date: LocalDate): String {
        val shortDay = when (date.dayOfWeek) {
            DayOfWeek.MONDAY -> "Пн"
            DayOfWeek.TUESDAY -> "Вт"
            DayOfWeek.WEDNESDAY -> "Ср"
            DayOfWeek.THURSDAY -> "Чт"
            DayOfWeek.FRIDAY -> "Пт"
            DayOfWeek.SATURDAY -> "Сб"
            DayOfWeek.SUNDAY -> "Вс"
        }
        return "$shortDay, ${date.format(dateRuFmt)}"
    }

    fun dateForDayIndex(dayIndex: Int): LocalDate {
        val today = LocalDate.now()
        val cur = when (today.dayOfWeek) {
            DayOfWeek.MONDAY -> 0
            DayOfWeek.TUESDAY -> 1
            DayOfWeek.WEDNESDAY -> 2
            DayOfWeek.THURSDAY -> 3
            DayOfWeek.FRIDAY -> 4
            DayOfWeek.SATURDAY -> 5
            DayOfWeek.SUNDAY -> 6
        }
        return today.plusDays((dayIndex - cur).toLong())
    }

    fun defaultBells(): MutableList<BellSlot> = mutableListOf(
        BellSlot(1, "08:30", "09:15"),
        BellSlot(2, "09:25", "10:10"),
        BellSlot(3, "10:20", "11:05"),
        BellSlot(4, "11:15", "12:00"),
        BellSlot(5, "12:20", "13:05"),
        BellSlot(6, "13:15", "14:00"),
        BellSlot(7, "14:10", "14:55"),
        BellSlot(8, "15:05", "15:50")
    )

    fun defaultLessons(): MutableMap<Int, MutableList<LessonItem>> = mutableMapOf(
        0 to mutableListOf(
            LessonItem(UUID.randomUUID().toString(), 2, "История"),
            LessonItem(UUID.randomUUID().toString(), 3, "Алгебра"),
            LessonItem(UUID.randomUUID().toString(), 4, "Русский язык"),
            LessonItem(UUID.randomUUID().toString(), 5, "Биология"),
            LessonItem(UUID.randomUUID().toString(), 6, "Естественно-научная грамотность"),
            LessonItem(UUID.randomUUID().toString(), 7, "Физика"),
            LessonItem(UUID.randomUUID().toString(), 8, "Геометрия")
        ),
        1 to mutableListOf(
            LessonItem(UUID.randomUUID().toString(), 1, "Труд (технология)"),
            LessonItem(UUID.randomUUID().toString(), 2, "Иностранный (английский) язык"),
            LessonItem(UUID.randomUUID().toString(), 3, "Химия"),
            LessonItem(UUID.randomUUID().toString(), 4, "Литература"),
            LessonItem(UUID.randomUUID().toString(), 5, "География"),
            LessonItem(UUID.randomUUID().toString(), 6, "Геометрия"),
            LessonItem(UUID.randomUUID().toString(), 7, "Музыка")
        ),
        2 to mutableListOf(
            LessonItem(UUID.randomUUID().toString(), 1, "Вероятность и статистика"),
            LessonItem(UUID.randomUUID().toString(), 2, "Алгебра"),
            LessonItem(UUID.randomUUID().toString(), 3, "Русский язык"),
            LessonItem(UUID.randomUUID().toString(), 4, "Читательская грамотность"),
            LessonItem(UUID.randomUUID().toString(), 5, "История"),
            LessonItem(UUID.randomUUID().toString(), 6, "Биология"),
            LessonItem(UUID.randomUUID().toString(), 7, "Физическая культура")
        ),
        3 to mutableListOf(
            LessonItem(UUID.randomUUID().toString(), 2, "География"),
            LessonItem(UUID.randomUUID().toString(), 3, "Химия"),
            LessonItem(UUID.randomUUID().toString(), 4, "Информатика"),
            LessonItem(UUID.randomUUID().toString(), 5, "Физика"),
            LessonItem(UUID.randomUUID().toString(), 6, "Иностранный (английский) язык")
        ),
        4 to mutableListOf(
            LessonItem(UUID.randomUUID().toString(), 1, "Алгебра"),
            LessonItem(UUID.randomUUID().toString(), 2, "Литература"),
            LessonItem(UUID.randomUUID().toString(), 3, "Основы безопасности и защиты Родины"),
            LessonItem(UUID.randomUUID().toString(), 4, "История"),
            LessonItem(UUID.randomUUID().toString(), 5, "Иностранный (английский) язык"),
            LessonItem(UUID.randomUUID().toString(), 6, "Русский язык"),
            LessonItem(UUID.randomUUID().toString(), 7, "Физическая культура")
        ),
        5 to mutableListOf()
    )

    class HubState(
        var bells: MutableList<BellSlot>,
        var lessons: MutableMap<Int, MutableList<LessonItem>>,
        var events: MutableList<EventItem>,
        var notes: MutableList<NoteItem>,
        var alarms: MutableList<AlarmItem>,
        var settings: AppSettings
    )

    fun load(context: Context): HubState {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_DATA, null)
        if (raw.isNullOrBlank()) {
            return HubState(
                bells = defaultBells(),
                lessons = defaultLessons(),
                events = mutableListOf(),
                notes = mutableListOf(
                    NoteItem(
                        UUID.randomUUID().toString(),
                        "Добро пожаловать, n1ghtixx!",
                        "Здесь удобно хранить домашку, идеи и списки дел.",
                        formatDateLabel(LocalDate.now())
                    )
                ),
                alarms = mutableListOf(
                    AlarmItem(101, 7, 30, "Подъём в школу", false)
                ),
                settings = AppSettings()
            )
        }
        return try {
            val root = JSONObject(raw)
            val bells = mutableListOf<BellSlot>()
            val bArr = root.optJSONArray("bells") ?: JSONArray()
            for (i in 0 until bArr.length()) {
                val o = bArr.getJSONObject(i)
                bells.add(BellSlot(o.getInt("n"), o.getString("s"), o.getString("e")))
            }
            if (bells.isEmpty()) bells.addAll(defaultBells())

            val lessons = mutableMapOf<Int, MutableList<LessonItem>>()
            val dObj = root.optJSONObject("lessons") ?: JSONObject()
            for (d in 0..5) {
                val list = mutableListOf<LessonItem>()
                val arr = dObj.optJSONArray(d.toString()) ?: JSONArray()
                for (j in 0 until arr.length()) {
                    val o = arr.getJSONObject(j)
                    list.add(
                        LessonItem(
                            o.optString("id", UUID.randomUUID().toString()),
                            o.getInt("n"),
                            o.getString("sub"),
                            o.optString("room", "")
                        )
                    )
                }
                lessons[d] = list
            }

            val events = mutableListOf<EventItem>()
            val eArr = root.optJSONArray("events") ?: JSONArray()
            for (i in 0 until eArr.length()) {
                val o = eArr.getJSONObject(i)
                events.add(
                    EventItem(
                        o.getString("id"),
                        o.getString("title"),
                        o.getString("date"),
                        o.getString("time"),
                        o.optString("note", "")
                    )
                )
            }

            val notes = mutableListOf<NoteItem>()
            val nArr = root.optJSONArray("notes") ?: JSONArray()
            for (i in 0 until nArr.length()) {
                val o = nArr.getJSONObject(i)
                notes.add(
                    NoteItem(
                        o.getString("id"),
                        o.getString("title"),
                        o.getString("body"),
                        o.optString("updated", "")
                    )
                )
            }

            val alarms = mutableListOf<AlarmItem>()
            val aArr = root.optJSONArray("alarms") ?: JSONArray()
            for (i in 0 until aArr.length()) {
                val o = aArr.getJSONObject(i)
                alarms.add(
                    AlarmItem(
                        o.getInt("id"),
                        o.getInt("h"),
                        o.getInt("m"),
                        o.getString("label"),
                        o.getBoolean("enabled")
                    )
                )
            }

            val sObj = root.optJSONObject("settings") ?: JSONObject()
            val blocksArr = sObj.optJSONArray("widgetBlocks")
            val blocks = mutableListOf<String>()
            if (blocksArr != null && blocksArr.length() > 0) {
                for (i in 0 until blocksArr.length()) blocks.add(blocksArr.getString(i))
            } else {
                blocks.addAll(listOf("DATE_STATUS", "CURRENT_LESSON", "TIME_LEFT", "NEXT_LESSONS"))
            }

            val settings = AppSettings(
                themeId = sObj.optInt("themeId", 0),
                privacyAccepted = sObj.optBoolean("privacyAccepted", false),
                onboardingDone = sObj.optBoolean("onboardingDone", false),
                widgetBgStyle = sObj.optInt("widgetBgStyle", 0),
                widgetFontScale = sObj.optDouble("widgetFontScale", 1.0).toFloat(),
                widgetPaddingDp = sObj.optInt("widgetPaddingDp", 16),
                widgetBlocks = blocks
            )

            HubState(bells, lessons, events, notes, alarms, settings)
        } catch (_: Exception) {
            HubState(defaultBells(), defaultLessons(), mutableListOf(), mutableListOf(), mutableListOf(), AppSettings())
        }
    }

    fun save(context: Context, state: HubState) {
        val root = JSONObject()

        val bArr = JSONArray()
        state.bells.forEach {
            bArr.put(JSONObject().apply {
                put("n", it.number)
                put("s", it.start)
                put("e", it.end)
            })
        }
        root.put("bells", bArr)

        val dObj = JSONObject()
        for (d in 0..5) {
            val arr = JSONArray()
            (state.lessons[d] ?: emptyList()).forEach {
                arr.put(JSONObject().apply {
                    put("id", it.id)
                    put("n", it.number)
                    put("sub", it.subject)
                    put("room", it.room)
                })
            }
            dObj.put(d.toString(), arr)
        }
        root.put("lessons", dObj)

        val eArr = JSONArray()
        state.events.forEach {
            eArr.put(JSONObject().apply {
                put("id", it.id)
                put("title", it.title)
                put("date", it.dateIso)
                put("time", it.time)
                put("note", it.note)
            })
        }
        root.put("events", eArr)

        val nArr = JSONArray()
        state.notes.forEach {
            nArr.put(JSONObject().apply {
                put("id", it.id)
                put("title", it.title)
                put("body", it.body)
                put("updated", it.updatedAt)
            })
        }
        root.put("notes", nArr)

        val aArr = JSONArray()
        state.alarms.forEach {
            aArr.put(JSONObject().apply {
                put("id", it.id)
                put("h", it.hour)
                put("m", it.minute)
                put("label", it.label)
                put("enabled", it.enabled)
            })
        }
        root.put("alarms", aArr)

        val sObj = JSONObject().apply {
            put("themeId", state.settings.themeId)
            put("privacyAccepted", state.settings.privacyAccepted)
            put("onboardingDone", state.settings.onboardingDone)
            put("widgetBgStyle", state.settings.widgetBgStyle)
            put("widgetFontScale", state.settings.widgetFontScale.toDouble())
            put("widgetPaddingDp", state.settings.widgetPaddingDp)
            put("widgetBlocks", JSONArray(state.settings.widgetBlocks))
        }
        root.put("settings", sObj)

        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DATA, root.toString())
            .apply()
    }

    fun resolveBlockText(context: Context, state: HubState, blockKey: String): Pair<String, String> {
        val today = LocalDate.now()
        val now = LocalTime.now()
        val dateStr = formatDateLabel(today)

        val dayIndex = when (today.dayOfWeek) {
            DayOfWeek.MONDAY -> 0
            DayOfWeek.TUESDAY -> 1
            DayOfWeek.WEDNESDAY -> 2
            DayOfWeek.THURSDAY -> 3
            DayOfWeek.FRIDAY -> 4
            DayOfWeek.SATURDAY -> 5
            DayOfWeek.SUNDAY -> 6
        }

        val lessons = if (dayIndex in 0..5) state.lessons[dayIndex].orEmpty().sortedBy { it.number } else emptyList()
        val bellMap = state.bells.associateBy { it.number }

        var badge = "ВЫХОДНОЙ"
        var badgeColor = "#94A3B8"
        var currentTitle = "Уроков сегодня нет"
        var timeLeftLine = "Можно отдыхать"
        var nextLine = "Нет ближайших уроков"

        if (lessons.isNotEmpty()) {
            var found = false
            for (i in lessons.indices) {
                val l = lessons[i]
                val b = bellMap[l.number] ?: continue
                val start = LocalTime.parse(b.start, timeFmt)
                val end = LocalTime.parse(b.end, timeFmt)
                val room = if (l.room.isNotBlank()) " • каб. ${l.room}" else ""

                if (now < start) {
                    val mins = Duration.between(now, start).toMinutes()
                    badge = if (i == 0) "СКОРО УРОК" else "ПЕРЕМЕНА"
                    badgeColor = "#FBBF24"
                    currentTitle = "${l.subject}$room"
                    timeLeftLine = "${l.number} урок • ${b.start}–${b.end} • через $mins мин"
                    val nxt = lessons.drop(i + 1).take(2).joinToString(" • ") { it.subject }
                    nextLine = if (nxt.isBlank()) "Последний урок дня" else "Далее: $nxt"
                    found = true
                    break
                }
                if (!now.isBefore(start) && now.isBefore(end)) {
                    val mins = Duration.between(now, end).toMinutes() + 1
                    badge = "ИДЁТ УРОК"
                    badgeColor = "#34D399"
                    currentTitle = "${l.subject}$room"
                    timeLeftLine = "${l.number} урок • ${b.start}–${b.end} • осталось $mins мин"
                    val nxt = lessons.drop(i + 1).take(2).joinToString(" • ") { it.subject }
                    nextLine = if (nxt.isBlank()) "Завершающий урок" else "Далее: $nxt"
                    found = true
                    break
                }
            }
            if (!found) {
                badge = "ГОТОВО"
                badgeColor = "#818CF8"
                currentTitle = "Уроки закончились"
                timeLeftLine = "Все звонки позади"
                nextLine = "Отличного отдыха!"
            }
        }

        return when (blockKey) {
            "DATE_STATUS" -> "$dateStr • $badge" to badgeColor
            "CURRENT_LESSON" -> currentTitle to "#F8FAFC"
            "TIME_LEFT" -> timeLeftLine to "#818CF8"
            "NEXT_LESSONS" -> nextLine to "#CBD5E1"
            "NEXT_EVENT" -> {
                val upcoming = state.events
                    .filter { it.dateIso >= today.toString() }
                    .sortedWith(compareBy({ it.dateIso }, { it.time }))
                    .firstOrNull()
                if (upcoming != null) {
                    "Событие: ${upcoming.title} (${upcoming.dateIso} ${upcoming.time})" to "#38BDF8"
                } else {
                    "Событий пока нет" to "#94A3B8"
                }
            }
            "PINNED_NOTE" -> {
                val note = state.notes.firstOrNull()
                if (note != null) "Заметка: ${note.title}" to "#F472B6"
                else "Заметок нет" to "#94A3B8"
            }
            "NEXT_ALARM" -> {
                val alarm = state.alarms.firstOrNull { it.enabled }
                if (alarm != null) {
                    val hh = alarm.hour.toString().padStart(2, '0')
                    val mm = alarm.minute.toString().padStart(2, '0')
                    "Будильник: $hh:$mm (${alarm.label})" to "#FBBF24"
                } else {
                    "Будильники выключены" to "#94A3B8"
                }
            }
            else -> "" to "#CBD5E1"
        }
    }
}
