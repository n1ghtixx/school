package dev.n1ghtixx.schedule

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.tabs.TabLayout
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Calendar
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private lateinit var state: AppRepository.HubState
    private var currentSection = 0
    private var selectedDay = 0

    private lateinit var rootLayout: LinearLayout
    private lateinit var contentContainer: LinearLayout
    private var activeTimer: CountDownTimer? = null
    private var timerSecondsLeft = 0L
    private var timerTextView: TextView? = null

    data class ThemePalette(
        val name: String,
        val bg: String,
        val card: String,
        val accent: String,
        val textMain: String,
        val textSub: String
    )

    private val palettes = listOf(
        ThemePalette("Ночной сапфир", "#0B0E17", "#171D2E", "#818CF8", "#F8FAFC", "#94A3B8"),
        ThemePalette("AMOLED Чёрный", "#000000", "#121212", "#34D399", "#FFFFFF", "#A1A1AA"),
        ThemePalette("Индиго неон", "#0F0D26", "#1C1942", "#A78BFA", "#F5F3FF", "#C4B5FD"),
        ThemePalette("Изумрудный лес", "#071412", "#102622", "#2DD4BF", "#F0FDFA", "#99F6E4")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        state = AppRepository.load(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 10)
            }
        }

        selectedDay = when (LocalDate.now().dayOfWeek) {
            DayOfWeek.MONDAY -> 0
            DayOfWeek.TUESDAY -> 1
            DayOfWeek.WEDNESDAY -> 2
            DayOfWeek.THURSDAY -> 3
            DayOfWeek.FRIDAY -> 4
            DayOfWeek.SATURDAY -> 5
            else -> 0
        }

        buildMainUi()

        if (!state.settings.privacyAccepted) {
            showPrivacyDialog()
        } else if (!state.settings.onboardingDone) {
            showTutorialDialog()
        }
    }

    private fun pal(): ThemePalette = palettes[state.settings.themeId.coerceIn(0, palettes.lastIndex)]

    private fun saveAndSync() {
        AppRepository.save(this, state)
        ScheduleWidgetProvider.updateAllWidgets(this)
    }

    private fun buildMainUi() {
        val p = pal()
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(p.bg))
            setPadding(32, 46, 32, 24)
        }

        val topHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 16)
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(this).apply {
            text = "Расписание & Хаб"
            textSize = 23f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(p.textMain))
        })
        titleCol.addView(TextView(this).apply {
            text = AppRepository.formatDateLabel(LocalDate.now())
            textSize = 13f
            setTextColor(Color.parseColor(p.textSub))
        })

        val helpBtn = TextView(this).apply {
            text = "? Гайд"
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(p.accent))
            setBackgroundColor(Color.parseColor(p.card))
            setPadding(22, 12, 22, 12)
            setOnClickListener { showTutorialDialog() }
        }
        topHeader.addView(titleCol)
        topHeader.addView(helpBtn)
        rootLayout.addView(topHeader)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        contentContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 8, 0, 24)
        }
        scroll.addView(contentContainer)
        rootLayout.addView(scroll)

        val navBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor(p.card))
            setPadding(8, 12, 8, 12)
        }
        val navItems = listOf("Уроки", "События", "Заметки", "Время", "Виджет")
        navItems.forEachIndexed { idx, label ->
            val btn = TextView(this).apply {
                text = label
                textSize = 12f
                gravity = Gravity.CENTER
                setTypeface(typeface, if (idx == currentSection) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(
                    if (idx == currentSection) Color.parseColor(p.accent)
                    else Color.parseColor(p.textSub)
                )
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setPadding(4, 12, 4, 12)
                setOnClickListener {
                    currentSection = idx
                    buildMainUi()
                }
            }
            navBar.addView(btn)
        }
        rootLayout.addView(navBar)

        setContentView(rootLayout)
        renderCurrentSection()
    }

    private fun renderCurrentSection() {
        contentContainer.removeAllViews()
        when (currentSection) {
            0 -> renderLessonsSection()
            1 -> renderEventsSection()
            2 -> renderNotesSection()
            3 -> renderTimeToolsSection()
            4 -> renderStudioSection()
        }
    }

    private fun renderLessonsSection() {
        val p = pal()

        val (statusLine, badgeColor) = AppRepository.resolveBlockText(this, state, "DATE_STATUS")
        val (curLesson, _) = AppRepository.resolveBlockText(this, state, "CURRENT_LESSON")
        val (timeLeft, _) = AppRepository.resolveBlockText(this, state, "TIME_LEFT")

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(p.card))
            setPadding(28, 22, 28, 22)
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.setMargins(0, 0, 0, 16)
            layoutParams = lp
        }
        hero.addView(TextView(this).apply {
            text = statusLine
            textSize = 11f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(badgeColor))
        })
        hero.addView(TextView(this).apply {
            text = curLesson
            textSize = 19f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(p.textMain))
            setPadding(0, 6, 0, 4)
        })
        hero.addView(TextView(this).apply {
            text = timeLeft
            textSize = 13f
            setTextColor(Color.parseColor(p.textSub))
        })
        contentContainer.addView(hero)

        val tabs = TabLayout(this).apply {
            setBackgroundColor(Color.parseColor(p.bg))
            setTabTextColors(Color.parseColor(p.textSub), Color.parseColor(p.textMain))
            setSelectedTabIndicatorColor(Color.parseColor(p.accent))
            tabMode = TabLayout.MODE_SCROLLABLE
        }
        AppRepository.shortDayNames.forEachIndexed { idx, s ->
            tabs.addTab(tabs.newTab().setText(s), idx == selectedDay)
        }
        tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                selectedDay = tab.position
                renderCurrentSection()
            }
            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) {}
        })
        contentContainer.addView(tabs)

        val dateForDay = AppRepository.dateForDayIndex(selectedDay)
        contentContainer.addView(TextView(this).apply {
            text = "${AppRepository.dayNames[selectedDay]} • ${AppRepository.formatDateLabel(dateForDay)}"
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(p.accent))
            setPadding(4, 16, 4, 10)
        })

        val dayLessons = state.lessons[selectedDay].orEmpty().sortedBy { it.number }
        val bellMap = state.bells.associateBy { it.number }

        if (dayLessons.isEmpty()) {
            contentContainer.addView(TextView(this).apply {
                text = "Уроков на этот день нет"
                setTextColor(Color.parseColor(p.textSub))
                setBackgroundColor(Color.parseColor(p.card))
                setPadding(24, 28, 24, 28)
            })
        } else {
            dayLessons.forEach { lesson ->
                val bell = bellMap[lesson.number]
                val tStr = if (bell != null) "${bell.start} – ${bell.end}" else "время не задано"
                val rStr = if (lesson.room.isNotBlank()) " • каб. ${lesson.room}" else ""

                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setBackgroundColor(Color.parseColor(p.card))
                    setPadding(24, 18, 24, 18)
                    val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                    lp.setMargins(0, 0, 0, 10)
                    layoutParams = lp
                    setOnClickListener { showLessonDialog(lesson) }
                }
                row.addView(TextView(this).apply {
                    text = "${lesson.number}"
                    textSize = 16f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(Color.parseColor(p.accent))
                    setPadding(0, 0, 22, 0)
                })
                val col = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                col.addView(TextView(this).apply {
                    text = "${lesson.subject}$rStr"
                    textSize = 15f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(Color.parseColor(p.textMain))
                })
                col.addView(TextView(this).apply {
                    text = tStr
                    textSize = 12f
                    setTextColor(Color.parseColor(p.textSub))
                })
                row.addView(col)
                contentContainer.addView(row)
            }
        }

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 12, 0, 0)
        }
        actions.addView(Button(this).apply {
            text = "+ Добавить урок"
            setOnClickListener { showLessonDialog(null) }
        })
        actions.addView(Button(this).apply {
            text = "Звонки"
            setOnClickListener { showBellsDialog() }
        })
        contentContainer.addView(actions)
    }

    private fun showLessonDialog(existing: LessonItem?) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 8)
        }
        val numIn = EditText(this).apply {
            hint = "Номер урока (1..8)"
            setText(existing?.number?.toString() ?: ((state.lessons[selectedDay]?.size ?: 0) + 1).toString())
        }
        val subIn = EditText(this).apply {
            hint = "Название предмета"
            setText(existing?.subject ?: "")
        }
        val roomIn = EditText(this).apply {
            hint = "Кабинет (необязательно)"
            setText(existing?.room ?: "")
        }
        box.addView(numIn)
        box.addView(subIn)
        box.addView(roomIn)

        val b = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Новый урок" else "Редактировать урок")
            .setView(box)
            .setPositiveButton("Сохранить") { _, _ ->
                val num = numIn.text.toString().toIntOrNull() ?: 1
                val sub = subIn.text.toString().trim()
                val room = roomIn.text.toString().trim()
                if (sub.isNotEmpty()) {
                    val list = state.lessons.getOrPut(selectedDay) { mutableListOf() }
                    if (existing != null) list.removeAll { it.id == existing.id }
                    list.add(LessonItem(existing?.id ?: UUID.randomUUID().toString(), num, sub, room))
                    saveAndSync()
                    renderCurrentSection()
                }
            }
            .setNegativeButton("Отмена", null)

        if (existing != null) {
            b.setNeutralButton("Удалить") { _, _ ->
                state.lessons[selectedDay]?.removeAll { it.id == existing.id }
                saveAndSync()
                renderCurrentSection()
            }
        }
        b.show()
    }

    private fun showBellsDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 8)
        }
        val inputs = state.bells.map { slot ->
            EditText(this).apply {
                hint = "${slot.number} урок (ЧЧ:ММ-ЧЧ:ММ)"
                setText("${slot.start}-${slot.end}")
            }.also { box.addView(it) }
        }
        AlertDialog.Builder(this)
            .setTitle("Расписание звонков")
            .setView(box)
            .setPositiveButton("Сохранить") { _, _ ->
                inputs.forEachIndexed { i, ed ->
                    val parts = ed.text.toString().split("-")
                    if (parts.size == 2) state.bells[i] = BellSlot(i + 1, parts[0].trim(), parts[1].trim())
                }
                saveAndSync()
                renderCurrentSection()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun renderEventsSection() {
        val p = pal()
        contentContainer.addView(Button(this).apply {
            text = "+ Добавить своё событие"
            setOnClickListener { showEventDialog(null) }
        })

        if (state.events.isEmpty()) {
            contentContainer.addView(TextView(this).apply {
                text = "Событий пока нет. Добавь контрольную, тренировку, день рождения или встречу — ближайшее событие можно вывести прямо в виджет!"
                setTextColor(Color.parseColor(p.textSub))
                setPadding(8, 24, 8, 24)
            })
            return
        }

        state.events.sortedWith(compareBy({ it.dateIso }, { it.time })).forEach { ev ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.parseColor(p.card))
                setPadding(24, 20, 24, 20)
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.setMargins(0, 12, 0, 0)
                layoutParams = lp
                setOnClickListener { showEventDialog(ev) }
            }
            card.addView(TextView(this).apply {
                text = "${ev.dateIso} в ${ev.time}"
                textSize = 12f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor(p.accent))
            })
            card.addView(TextView(this).apply {
                text = ev.title
                textSize = 16f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor(p.textMain))
                setPadding(0, 4, 0, 2)
            })
            if (ev.note.isNotBlank()) {
                card.addView(TextView(this).apply {
                    text = ev.note
                    textSize = 13f
                    setTextColor(Color.parseColor(p.textSub))
                })
            }
            contentContainer.addView(card)
        }
    }

    private fun showEventDialog(existing: EventItem?) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 8)
        }
        val titleIn = EditText(this).apply {
            hint = "Название события"
            setText(existing?.title ?: "")
        }
        val dateIn = EditText(this).apply {
            hint = "Дата (ГГГГ-ММ-ДД)"
            setText(existing?.dateIso ?: LocalDate.now().toString())
        }
        val timeIn = EditText(this).apply {
            hint = "Время (ЧЧ:ММ)"
            setText(existing?.time ?: "16:00")
        }
        val noteIn = EditText(this).apply {
            hint = "Комментарий"
            setText(existing?.note ?: "")
        }
        box.addView(titleIn)
        box.addView(dateIn)
        box.addView(timeIn)
        box.addView(noteIn)

        val b = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Новое событие" else "Редактировать событие")
            .setView(box)
            .setPositiveButton("Сохранить") { _, _ ->
                val t = titleIn.text.toString().trim()
                if (t.isNotEmpty()) {
                    if (existing != null) state.events.removeAll { it.id == existing.id }
                    state.events.add(
                        EventItem(
                            existing?.id ?: UUID.randomUUID().toString(),
                            t,
                            dateIn.text.toString().trim(),
                            timeIn.text.toString().trim(),
                            noteIn.text.toString().trim()
                        )
                    )
                    saveAndSync()
                    renderCurrentSection()
                }
            }
            .setNegativeButton("Отмена", null)

        if (existing != null) {
            b.setNeutralButton("Удалить") { _, _ ->
                state.events.removeAll { it.id == existing.id }
                saveAndSync()
                renderCurrentSection()
            }
        }
        b.show()
    }

    private fun renderNotesSection() {
        val p = pal()
        contentContainer.addView(Button(this).apply {
            text = "+ Новая заметка"
            setOnClickListener { showNoteDialog(null) }
        })

        state.notes.forEach { note ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.parseColor(p.card))
                setPadding(24, 20, 24, 20)
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.setMargins(0, 12, 0, 0)
                layoutParams = lp
                setOnClickListener { showNoteDialog(note) }
            }
            card.addView(TextView(this).apply {
                text = note.title
                textSize = 16f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor(p.textMain))
            })
            card.addView(TextView(this).apply {
                text = note.body
                textSize = 14f
                setTextColor(Color.parseColor(p.textSub))
                setPadding(0, 6, 0, 6)
            })
            card.addView(TextView(this).apply {
                text = "Обновлено: ${note.updatedAt}"
                textSize = 11f
                setTextColor(Color.parseColor(p.accent))
            })
            contentContainer.addView(card)
        }
    }

    private fun showNoteDialog(existing: NoteItem?) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 8)
        }
        val titleIn = EditText(this).apply {
            hint = "Заголовок"
            setText(existing?.title ?: "")
        }
        val bodyIn = EditText(this).apply {
            hint = "Текст заметки"
            minLines = 3
            setText(existing?.body ?: "")
        }
        box.addView(titleIn)
        box.addView(bodyIn)

        val b = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Новая заметка" else "Редактировать заметку")
            .setView(box)
            .setPositiveButton("Сохранить") { _, _ ->
                val t = titleIn.text.toString().trim()
                val body = bodyIn.text.toString().trim()
                if (t.isNotEmpty() || body.isNotEmpty()) {
                    if (existing != null) state.notes.removeAll { it.id == existing.id }
                    state.notes.add(
                        0,
                        NoteItem(
                            existing?.id ?: UUID.randomUUID().toString(),
                            t.ifEmpty { "Без названия" },
                            body,
                            AppRepository.formatDateLabel(LocalDate.now())
                        )
                    )
                    saveAndSync()
                    renderCurrentSection()
                }
            }
            .setNegativeButton("Отмена", null)

        if (existing != null) {
            b.setNeutralButton("Удалить") { _, _ ->
                state.notes.removeAll { it.id == existing.id }
                saveAndSync()
                renderCurrentSection()
            }
        }
        b.show()
    }

    private fun renderTimeToolsSection() {
        val p = pal()

        val timerCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(p.card))
            setPadding(24, 22, 24, 22)
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.setMargins(0, 0, 0, 18)
            layoutParams = lp
        }
        timerCard.addView(TextView(this).apply {
            text = "ТАЙМЕР (УРОК / ОТДЫХ / ПОМОДОРО)"
            textSize = 11f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(p.accent))
        })

        timerTextView = TextView(this).apply {
            text = formatSeconds(timerSecondsLeft)
            textSize = 36f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(p.textMain))
            setPadding(0, 8, 0, 12)
        }
        timerCard.addView(timerTextView)

        val presetRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(5 to "5 мин", 15 to "15 мин", 25 to "25 мин", 45 to "45 мин").forEach { (mins, label) ->
            presetRow.addView(Button(this).apply {
                text = label
                textSize = 11f
                setOnClickListener { startTimerMinutes(mins) }
            })
        }
        timerCard.addView(presetRow)

        timerCard.addView(Button(this).apply {
            text = "Остановить / Сбросить таймер"
            setOnClickListener {
                activeTimer?.cancel()
                timerSecondsLeft = 0
                timerTextView?.text = "00:00"
            }
        })
        contentContainer.addView(timerCard)

        contentContainer.addView(TextView(this).apply {
            text = "БУДИЛЬНИКИ"
            textSize = 12f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(p.accent))
            setPadding(4, 4, 4, 8)
        })

        contentContainer.addView(Button(this).apply {
            text = "+ Добавить будильник"
            setOnClickListener { showAddAlarmDialog() }
        })

        state.alarms.forEach { alarm ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(Color.parseColor(p.card))
                setPadding(24, 18, 24, 18)
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.setMargins(0, 10, 0, 0)
                layoutParams = lp
            }
            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val hh = alarm.hour.toString().padStart(2, '0')
            val mm = alarm.minute.toString().padStart(2, '0')
            infoCol.addView(TextView(this).apply {
                text = "$hh:$mm"
                textSize = 22f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor(p.textMain))
            })
            infoCol.addView(TextView(this).apply {
                text = alarm.label
                textSize = 13f
                setTextColor(Color.parseColor(p.textSub))
            })

            val sw = Switch(this).apply {
                isChecked = alarm.enabled
                setOnCheckedChangeListener { _, isChecked ->
                    val idx = state.alarms.indexOfFirst { it.id == alarm.id }
                    if (idx >= 0) {
                        val updated = alarm.copy(enabled = isChecked)
                        state.alarms[idx] = updated
                        if (isChecked) scheduleSystemAlarm(updated) else cancelSystemAlarm(updated)
                        saveAndSync()
                    }
                }
            }

            row.addView(infoCol)
            row.addView(sw)
            row.setOnLongClickListener {
                cancelSystemAlarm(alarm)
                state.alarms.removeAll { it.id == alarm.id }
                saveAndSync()
                renderCurrentSection()
                true
            }
            contentContainer.addView(row)
        }
    }

    private fun startTimerMinutes(mins: Int) {
        activeTimer?.cancel()
        val totalMs = mins * 60_000L
        activeTimer = object : CountDownTimer(totalMs, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                timerSecondsLeft = millisUntilFinished / 1000L
                timerTextView?.text = formatSeconds(timerSecondsLeft)
            }

            override fun onFinish() {
                timerSecondsLeft = 0
                timerTextView?.text = "00:00"
                val intent = Intent(this@MainActivity, AlarmReceiver::class.java).apply {
                    putExtra("label", "Таймер ($mins мин) завершён!")
                }
                sendBroadcast(intent)
                Toast.makeText(this@MainActivity, "Таймер завершён!", Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    private fun formatSeconds(sec: Long): String {
        val m = sec / 60
        val s = sec % 60
        return "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    }

    private fun showAddAlarmDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 8)
        }
        val timeIn = EditText(this).apply {
            hint = "Время (ЧЧ:ММ), например 07:30"
            setText("07:30")
        }
        val labelIn = EditText(this).apply {
            hint = "Название"
            setText("Подъём")
        }
        box.addView(timeIn)
        box.addView(labelIn)

        AlertDialog.Builder(this)
            .setTitle("Новый будильник")
            .setView(box)
            .setPositiveButton("Сохранить") { _, _ ->
                val parts = timeIn.text.toString().split(":")
                if (parts.size == 2) {
                    val h = parts[0].trim().toIntOrNull()?.coerceIn(0, 23) ?: 7
                    val m = parts[1].trim().toIntOrNull()?.coerceIn(0, 59) ?: 30
                    val item = AlarmItem((System.currentTimeMillis() % 100000).toInt(), h, m, labelIn.text.toString().trim(), true)
                    state.alarms.add(item)
                    scheduleSystemAlarm(item)
                    saveAndSync()
                    renderCurrentSection()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun scheduleSystemAlarm(alarm: AlarmItem) {
        val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, AlarmReceiver::class.java).apply {
            putExtra("label", alarm.label)
        }
        val pi = PendingIntent.getBroadcast(
            this, alarm.id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, alarm.hour)
            set(Calendar.MINUTE, alarm.minute)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        } catch (_: Exception) {
            am.set(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        }
    }

    private fun cancelSystemAlarm(alarm: AlarmItem) {
        val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, AlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            this, alarm.id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
    }

    private fun renderStudioSection() {
        val p = pal()

        contentContainer.addView(TextView(this).apply {
            text = "ТЕМА ПРИЛОЖЕНИЯ"
            textSize = 12f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(p.accent))
            setPadding(4, 0, 4, 8)
        })

        val themeRow = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        palettes.forEachIndexed { idx, palette ->
            themeRow.addView(Button(this).apply {
                text = (if (state.settings.themeId == idx) "✓ " else "") + palette.name
                setOnClickListener {
                    state.settings = state.settings.copy(themeId = idx)
                    saveAndSync()
                    buildMainUi()
                }
            })
        }
        contentContainer.addView(themeRow)

        contentContainer.addView(TextView(this).apply {
            text = "КОНСТРУКТОР ВИДЖЕТА (ПОРЯДОК И ЭЛЕМЕНТЫ)"
            textSize = 12f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(p.accent))
            setPadding(4, 22, 4, 6)
        })

        contentContainer.addView(TextView(this).apply {
            text = "Двигай блоки вверх/вниз, удаляй лишнее или добавляй новые элементы (макс. 5 строк на виджете):"
            textSize = 12f
            setTextColor(Color.parseColor(p.textSub))
            setPadding(4, 0, 4, 12)
        })

        val bgRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(0 to "Фон: Сапфир", 1 to "Фон: AMOLED", 2 to "Фон: Индиго").forEach { (styleIdx, label) ->
            bgRow.addView(Button(this).apply {
                text = (if (state.settings.widgetBgStyle == styleIdx) "✓ " else "") + label
                textSize = 11f
                setOnClickListener {
                    state.settings = state.settings.copy(widgetBgStyle = styleIdx)
                    saveAndSync()
                    renderCurrentSection()
                }
            })
        }
        contentContainer.addView(bgRow)

        val sizeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(0.85f to "Шрифт S", 1.0f to "Шрифт M", 1.2f to "Шрифт L").forEach { (scale, label) ->
            sizeRow.addView(Button(this).apply {
                text = (if (state.settings.widgetFontScale == scale) "✓ " else "") + label
                textSize = 11f
                setOnClickListener {
                    state.settings = state.settings.copy(widgetFontScale = scale)
                    saveAndSync()
                    renderCurrentSection()
                }
            })
        }
        contentContainer.addView(sizeRow)

        val blocks = state.settings.widgetBlocks.toMutableList()
        val labelMap = AppRepository.availableWidgetBlocks.toMap()

        blocks.forEachIndexed { idx, key ->
            val itemRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(Color.parseColor(p.card))
                setPadding(20, 14, 20, 14)
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.setMargins(0, 8, 0, 0)
                layoutParams = lp
            }
            itemRow.addView(TextView(this).apply {
                text = "${idx + 1}. ${labelMap[key] ?: key}"
                textSize = 13f
                setTextColor(Color.parseColor(p.textMain))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })

            itemRow.addView(Button(this).apply {
                text = "↑"
                setOnClickListener {
                    if (idx > 0) {
                        val tmp = blocks[idx - 1]
                        blocks[idx - 1] = blocks[idx]
                        blocks[idx] = tmp
                        state.settings = state.settings.copy(widgetBlocks = blocks)
                        saveAndSync()
                        renderCurrentSection()
                    }
                }
            })
            itemRow.addView(Button(this).apply {
                text = "↓"
                setOnClickListener {
                    if (idx < blocks.lastIndex) {
                        val tmp = blocks[idx + 1]
                        blocks[idx + 1] = blocks[idx]
                        blocks[idx] = tmp
                        state.settings = state.settings.copy(widgetBlocks = blocks)
                        saveAndSync()
                        renderCurrentSection()
                    }
                }
            })
            itemRow.addView(Button(this).apply {
                text = "✕"
                setOnClickListener {
                    blocks.removeAt(idx)
                    state.settings = state.settings.copy(widgetBlocks = blocks)
                    saveAndSync()
                    renderCurrentSection()
                }
            })
            contentContainer.addView(itemRow)
        }

        if (blocks.size < 5) {
            contentContainer.addView(Button(this).apply {
                text = "+ Добавить элемент на виджет"
                setOnClickListener {
                    val options = AppRepository.availableWidgetBlocks.map { it.second }.toTypedArray()
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Выбери блок для виджета")
                        .setItems(options) { _, which ->
                            val chosenKey = AppRepository.availableWidgetBlocks[which].first
                            blocks.add(chosenKey)
                            state.settings = state.settings.copy(widgetBlocks = blocks)
                            saveAndSync()
                            renderCurrentSection()
                        }
                        .show()
                }
            })
        }

        contentContainer.addView(Button(this).apply {
            text = "Политика конфиденциальности"
            setOnClickListener { showPrivacyDialog(readOnly = true) }
        })
    }

    private fun showPrivacyDialog(readOnly: Boolean = false) {
        val text = "Правила конфиденциальности приложения «Расписание & Хаб»:\n\n" +
            "1. Локальное хранение данных: все ваши уроки, звонки, личные события, заметки, будильники и настройки виджета хранятся исключительно в памяти вашего устройства.\n" +
            "2. Отсутствие сбора и передачи данных: приложение не отправляет личную информацию на внешние серверы, не использует скрытую аналитику и не передаёт данные третьим лицам.\n" +
            "3. Разрешения системы: доступ к уведомлениям и будильникам используется только для локального срабатывания установленных вами сигналов и таймеров.\n" +
            "4. Контроль пользователя: вы можете в любой момент изменить или удалить любые записи в приложении."

        val builder = AlertDialog.Builder(this)
            .setTitle("Правила конфиденциальности")
            .setMessage(text)
            .setCancelable(readOnly)

        if (readOnly) {
            builder.setPositiveButton("Закрыть", null)
        } else {
            builder.setPositiveButton("Принимаю") { _, _ ->
                state.settings = state.settings.copy(privacyAccepted = true)
                saveAndSync()
                if (!state.settings.onboardingDone) showTutorialDialog()
            }
            builder.setNegativeButton("Выйти") { _, _ -> finish() }
        }
        builder.show()
    }

    private fun showTutorialDialog() {
        val steps = listOf(
            "1/4 • Уроки и звонки\nНа вкладке «Уроки» уже загружено твоё расписание. Нажми на любой предмет, чтобы изменить его или указать кабинет, а кнопкой «+ Добавить урок» — добавь новый.",
            "2/4 • Свои события и заметки\nВо вкладках «События» и «Заметки» можно записывать контрольные, встречи, домашние задания и идеи.",
            "3/4 • Будильник и таймер\nВо вкладке «Время» доступен быстрый таймер (5–45 мин) и будильники со звуком и вибрацией.",
            "4/4 • Конструктор виджета и темы\nВо вкладке «Виджет» можно менять тему приложения, фон и шрифт виджета, а также двигать (↑ ↓) и добавлять любые блоки на рабочий стол!"
        )
        var step = 0

        fun showStep() {
            AlertDialog.Builder(this)
                .setTitle("Мини-обучение")
                .setMessage(steps[step])
                .setCancelable(false)
                .setPositiveButton(if (step < steps.lastIndex) "Дальше →" else "Начать работу!") { _, _ ->
                    if (step < steps.lastIndex) {
                        step++
                        showStep()
                    } else {
                        state.settings = state.settings.copy(onboardingDone = true)
                        saveAndSync()
                    }
                }
                .show()
        }
        showStep()
    }
}
