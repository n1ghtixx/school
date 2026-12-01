package dev.n1ghtixx.schedule

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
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
        val cardTop: String,
        val cardBottom: String,
        val cardStroke: String,
        val heroStart: String,
        val heroEnd: String,
        val heroStroke: String,
        val accent: String,
        val accentSoft: String,
        val textMain: String,
        val textSub: String
    )

    private val palettes = listOf(
        ThemePalette(
            "n1ghtixx • Midnight",
            "#090B12", "#141929", "#0F1320", "#232C47",
            "#252159", "#141A33", "#5652C9",
            "#818CF8", "#222647", "#F8FAFC", "#8B98B8"
        ),
        ThemePalette(
            "AMOLED Obsidian",
            "#000000", "#111115", "#0B0B0E", "#222229",
            "#0D2B24", "#091714", "#10B981",
            "#34D399", "#0E2922", "#FFFFFF", "#9CA3AF"
        ),
        ThemePalette(
            "Cyber Violet",
            "#0D091A", "#191230", "#120D24", "#31235C",
            "#3B1D6E", "#1B113B", "#8B5CF6",
            "#C084FC", "#2B1B54", "#FAF5FF", "#A799C7"
        ),
        ThemePalette(
            "Arctic Cyan",
            "#061017", "#0E1F2B", "#0A1721", "#1B384D",
            "#0E3A4D", "#0A2230", "#0EA5E9",
            "#38BDF8", "#103247", "#F0F9FF", "#8FB3CC"
        )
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

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun roundedBox(
        fillHex: String,
        radiusDp: Int = 20,
        strokeHex: String? = null,
        strokeWidthDp: Int = 1
    ): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(Color.parseColor(fillHex))
            if (strokeHex != null) {
                setStroke(dp(strokeWidthDp), Color.parseColor(strokeHex))
            }
        }
    }

    private fun gradientBox(
        startHex: String,
        endHex: String,
        radiusDp: Int = 22,
        strokeHex: String? = null
    ): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.parseColor(startHex), Color.parseColor(endHex))
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            if (strokeHex != null) {
                setStroke(dp(1), Color.parseColor(strokeHex))
            }
        }
    }

    private fun pillButton(
        label: String,
        bgHex: String,
        textHex: String,
        strokeHex: String? = null,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            textSize = 13f
            gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(textHex))
            background = roundedBox(bgHex, 16, strokeHex)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setOnClickListener { onClick() }
        }
    }

    private fun styledInput(hintText: String, initialValue: String = "", multiLine: Boolean = false): EditText {
        val p = pal()
        return EditText(this).apply {
            hint = hintText
            setText(initialValue)
            setTextColor(Color.parseColor(p.textMain))
            setHintTextColor(Color.parseColor(p.textSub))
            textSize = 14f
            background = roundedBox(p.cardTop, 14, p.cardStroke)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            if (multiLine) {
                minLines = 3
                gravity = Gravity.TOP or Gravity.START
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.setMargins(0, 0, 0, dp(10))
            layoutParams = lp
        }
    }

    private fun saveAndSync() {
        AppRepository.save(this, state)
        ScheduleWidgetProvider.updateAllWidgets(this)
    }

    private fun buildMainUi() {
        val p = pal()

        window.apply {
            addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            statusBarColor = Color.parseColor(p.bg)
            navigationBarColor = Color.parseColor(p.cardTop)
        }

        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(p.bg))
        }

        // Top App Bar with n1ghtixx branding
        val topHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(12))
        }

        val logoBadge = TextView(this).apply {
            text = "N1"
            textSize = 15f
            gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = gradientBox(p.heroStart, p.accent, 14, p.heroStroke)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
        }

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(this).apply {
            text = "n1ghtixx"
            textSize = 20f
            letterSpacing = 0.03f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(p.textMain))
        })
        titleCol.addView(TextView(this).apply {
            text = AppRepository.formatDateLabel(LocalDate.now())
            textSize = 12f
            setTextColor(Color.parseColor(p.textSub))
        })

        val helpBtn = pillButton("? Гайд", p.cardTop, p.accent, p.cardStroke) {
            showTutorialDialog()
        }

        topHeader.addView(logoBadge)
        topHeader.addView(titleCol)
        topHeader.addView(helpBtn)
        rootLayout.addView(topHeader)

        // Scrollable Content Area
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        contentContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(4), dp(18), dp(24))
        }
        scroll.addView(contentContainer)
        rootLayout.addView(scroll)

        // Floating Modern Bottom Nav Bar
        val navWrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(6), dp(14), dp(12))
        }
        val navBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundedBox(p.cardTop, 22, p.cardStroke)
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }

        val navItems = listOf(
            "📚" to "Уроки",
            "📅" to "События",
            "📝" to "Заметки",
            "⏰" to "Время",
            "🎨" to "Студия"
        )
        navItems.forEachIndexed { idx, (icon, label) ->
            val active = idx == currentSection
            val tabItem = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setPadding(dp(4), dp(8), dp(4), dp(8))
                if (active) {
                    background = roundedBox(p.accentSoft, 16, p.accent)
                }
                setOnClickListener {
                    currentSection = idx
                    buildMainUi()
                }
            }
            tabItem.addView(TextView(this).apply {
                text = icon
                textSize = 14f
                gravity = Gravity.CENTER
            })
            tabItem.addView(TextView(this).apply {
                text = label
                textSize = 11f
                gravity = Gravity.CENTER
                setTypeface(typeface, if (active) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(
                    if (active) Color.parseColor(p.textMain)
                    else Color.parseColor(p.textSub)
                )
            })
            navBar.addView(tabItem)
        }
        navWrapper.addView(navBar)
        rootLayout.addView(navWrapper)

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

    // ==================== 0. УРОКИ И ЗВОНКИ ====================
    private fun renderLessonsSection() {
        val p = pal()

        val (statusLine, badgeColor) = AppRepository.resolveBlockText(this, state, "DATE_STATUS")
        val (curLesson, _) = AppRepository.resolveBlockText(this, state, "CURRENT_LESSON")
        val (timeLeft, _) = AppRepository.resolveBlockText(this, state, "TIME_LEFT")

        // Gradient Hero Card
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = gradientBox(p.heroStart, p.heroEnd, 24, p.heroStroke)
            setPadding(dp(20), dp(18), dp(20), dp(18))
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.setMargins(0, 0, 0, dp(16))
            layoutParams = lp
        }

        val statusPill = TextView(this).apply {
            text = statusLine
            textSize = 11f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(badgeColor))
            background = roundedBox("#14000000", 12, badgeColor)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        hero.addView(statusPill)

        hero.addView(TextView(this).apply {
            text = curLesson
            textSize = 21f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, dp(10), 0, dp(4))
        })
        hero.addView(TextView(this).apply {
            text = timeLeft
            textSize = 13f
            setTextColor(Color.parseColor("#CBD5E1"))
        })
        contentContainer.addView(hero)

        // Custom Pill Day Selector
        val dayBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundedBox(p.cardTop, 18, p.cardStroke)
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        AppRepository.shortDayNames.forEachIndexed { idx, s ->
            val isSel = idx == selectedDay
            val dayBtn = TextView(this).apply {
                text = s
                textSize = 12f
                gravity = Gravity.CENTER
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(if (isSel) Color.WHITE else Color.parseColor(p.textSub))
                if (isSel) {
                    background = roundedBox(p.accent, 14)
                }
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setPadding(0, dp(10), 0, dp(10))
                setOnClickListener {
                    selectedDay = idx
                    renderCurrentSection()
                }
            }
            dayBar.addView(dayBtn)
        }
        contentContainer.addView(dayBar)

        val dateForDay = AppRepository.dateForDayIndex(selectedDay)
        val dayHeaderRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(16), dp(2), dp(10))
        }
        dayHeaderRow.addView(TextView(this).apply {
            text = "${AppRepository.dayNames[selectedDay]} • ${AppRepository.formatDateLabel(dateForDay)}"
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(p.textMain))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        contentContainer.addView(dayHeaderRow)

        val dayLessons = state.lessons[selectedDay].orEmpty().sortedBy { it.number }
        val bellMap = state.bells.associateBy { it.number }

        if (dayLessons.isEmpty()) {
            contentContainer.addView(TextView(this).apply {
                text = "Уроков на этот день нет — свободный день!"
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor(p.textSub))
                background = gradientBox(p.cardTop, p.cardBottom, 20, p.cardStroke)
                setPadding(dp(20), dp(28), dp(20), dp(28))
            })
        } else {
            dayLessons.forEach { lesson ->
                val bell = bellMap[lesson.number]
                val tStr = if (bell != null) "${bell.start} – ${bell.end}" else "время не задано"
                val rStr = if (lesson.room.isNotBlank()) "каб. ${lesson.room}" else ""

                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = gradientBox(p.cardTop, p.cardBottom, 20, p.cardStroke)
                    setPadding(dp(16), dp(14), dp(16), dp(14))
                    val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                    lp.setMargins(0, 0, 0, dp(10))
                    layoutParams = lp
                    setOnClickListener { showLessonDialog(lesson) }
                }

                val numPill = TextView(this).apply {
                    text = "${lesson.number}"
                    textSize = 15f
                    gravity = Gravity.CENTER
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(Color.parseColor(p.accent))
                    background = roundedBox(p.accentSoft, 14, p.accent)
                    layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
                }
                row.addView(numPill)

                val col = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(14), 0, dp(8), 0)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                col.addView(TextView(this).apply {
                    text = lesson.subject
                    textSize = 15f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(Color.parseColor(p.textMain))
                })
                col.addView(TextView(this).apply {
                    text = if (rStr.isNotEmpty()) "$tStr  •  $rStr" else tStr
                    textSize = 12f
                    setTextColor(Color.parseColor(p.textSub))
                    setPadding(0, dp(3), 0, 0)
                })
                row.addView(col)

                row.addView(TextView(this).apply {
                    text = "✎"
                    textSize = 14f
                    setTextColor(Color.parseColor(p.textSub))
                })
                contentContainer.addView(row)
            }
        }

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        val addLessonBtn = pillButton("+ Добавить урок", p.accent, "#FFFFFF") {
            showLessonDialog(null)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, dp(8), 0)
            }
        }
        val bellsBtn = pillButton("🔔 Звонки", p.cardTop, p.textMain, p.cardStroke) {
            showBellsDialog()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        actions.addView(addLessonBtn)
        actions.addView(bellsBtn)
        contentContainer.addView(actions)
    }

    private fun showLessonDialog(existing: LessonItem?) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(4))
        }
        val numIn = styledInput(
            "Номер урока (1..8)",
            existing?.number?.toString() ?: ((state.lessons[selectedDay]?.size ?: 0) + 1).toString()
        )
        val subIn = styledInput("Название предмета", existing?.subject ?: "")
        val roomIn = styledInput("Кабинет (необязательно)", existing?.room ?: "")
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
        val scroll = ScrollView(this)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(4))
        }
        val inputs = state.bells.map { slot ->
            styledInput("${slot.number} урок (ЧЧ:ММ-ЧЧ:ММ)", "${slot.start}-${slot.end}").also {
                box.addView(it)
            }
        }
        scroll.addView(box)
        AlertDialog.Builder(this)
            .setTitle("Расписание звонков")
            .setView(scroll)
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

    // ==================== 1. СВОИ СОБЫТИЯ ====================
    private fun renderEventsSection() {
        val p = pal()
        contentContainer.addView(
            pillButton("+ Новое событие", p.accent, "#FFFFFF") { showEventDialog(null) }
        )

        if (state.events.isEmpty()) {
            contentContainer.addView(TextView(this).apply {
                text = "Событий пока нет.
Добавь контрольную, тренировку, день рождения или встречу — ближайшее событие можно вывести прямо на виджет!"
                textSize = 14f
                setTextColor(Color.parseColor(p.textSub))
                background = gradientBox(p.cardTop, p.cardBottom, 20, p.cardStroke)
                setPadding(dp(20), dp(24), dp(20), dp(24))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(0, dp(14), 0, 0)
                }
            })
            return
        }

        state.events.sortedWith(compareBy({ it.dateIso }, { it.time })).forEach { ev ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = gradientBox(p.cardTop, p.cardBottom, 20, p.cardStroke)
                setPadding(dp(18), dp(16), dp(18), dp(16))
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.setMargins(0, dp(12), 0, 0)
                layoutParams = lp
                setOnClickListener { showEventDialog(ev) }
            }
            card.addView(TextView(this).apply {
                text = "📅 ${ev.dateIso}  •  ${ev.time}"
                textSize = 12f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor(p.accent))
            })
            card.addView(TextView(this).apply {
                text = ev.title
                textSize = 16f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor(p.textMain))
                setPadding(0, dp(6), 0, dp(2))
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
            setPadding(dp(20), dp(16), dp(20), dp(4))
        }
        val titleIn = styledInput("Название события", existing?.title ?: "")
        val dateIn = styledInput("Дата (ГГГГ-ММ-ДД)", existing?.dateIso ?: LocalDate.now().toString())
        val timeIn = styledInput("Время (ЧЧ:ММ)", existing?.time ?: "16:00")
        val noteIn = styledInput("Комментарий", existing?.note ?: "")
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

    // ==================== 2. ЗАМЕТКИ ====================
    private fun renderNotesSection() {
        val p = pal()
        contentContainer.addView(
            pillButton("+ Новая заметка", p.accent, "#FFFFFF") { showNoteDialog(null) }
        )

        state.notes.forEach { note ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = gradientBox(p.cardTop, p.cardBottom, 20, p.cardStroke)
                setPadding(dp(18), dp(16), dp(18), dp(16))
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.setMargins(0, dp(12), 0, 0)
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
                setPadding(0, dp(6), 0, dp(8))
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
            setPadding(dp(20), dp(16), dp(20), dp(4))
        }
        val titleIn = styledInput("Заголовок", existing?.title ?: "")
        val bodyIn = styledInput("Текст заметки", existing?.body ?: "", multiLine = true)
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

    // ==================== 3. БУДИЛЬНИК И ТАЙМЕР ====================
    private fun renderTimeToolsSection() {
        val p = pal()

        // Timer Card
        val timerCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = gradientBox(p.heroStart, p.heroEnd, 24, p.heroStroke)
            setPadding(dp(20), dp(20), dp(20), dp(20))
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.setMargins(0, 0, 0, dp(18))
            layoutParams = lp
        }
        timerCard.addView(TextView(this).apply {
            text = "ТАЙМЕР ФОКУСА И ОТДЫХА"
            textSize = 11f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(p.accent))
        })

        timerTextView = TextView(this).apply {
            text = formatSeconds(timerSecondsLeft)
            textSize = 42f
            gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, dp(10), 0, dp(14))
        }
        timerCard.addView(timerTextView)

        val presetRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(5 to "5м", 15 to "15м", 25 to "25м", 45 to "45м").forEachIndexed { i, (mins, label) ->
            val btn = pillButton(label, p.accentSoft, "#FFFFFF", p.accent) {
                startTimerMinutes(mins)
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (i < 3) setMargins(0, 0, dp(6), 0)
                }
            }
            presetRow.addView(btn)
        }
        timerCard.addView(presetRow)

        timerCard.addView(
            pillButton("Сбросить таймер", "#26FFFFFF", "#E2E8F0") {
                activeTimer?.cancel()
                timerSecondsLeft = 0
                timerTextView?.text = "00:00"
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(0, dp(10), 0, 0)
                }
            }
        )
        contentContainer.addView(timerCard)

        // Alarms Section
        contentContainer.addView(
            pillButton("+ Добавить будильник", p.accent, "#FFFFFF") { showAddAlarmDialog() }
        )

        state.alarms.forEach { alarm ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = gradientBox(p.cardTop, p.cardBottom, 20, p.cardStroke)
                setPadding(dp(18), dp(14), dp(18), dp(14))
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.setMargins(0, dp(12), 0, 0)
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
                textSize = 24f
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
            setPadding(dp(20), dp(16), dp(20), dp(4))
        }
        val timeIn = styledInput("Время (ЧЧ:ММ), например 07:30", "07:30")
        val labelIn = styledInput("Название", "Подъём")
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

    // ==================== 4. СТУДИЯ: ТЕМА И КОНСТРУКТОР ВИДЖЕТА ====================
    private fun renderStudioSection() {
        val p = pal()

        // Live Widget Preview Box
        contentContainer.addView(TextView(this).apply {
            text = "ПРЕДПРОСМОТР ВИДЖЕТА (LIVE)"
            textSize = 11f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(p.accent))
            setPadding(dp(2), 0, 0, dp(8))
        })

        val previewBg = when (state.settings.widgetBgStyle) {
            1 -> gradientBox("#08080A", "#000000", 24, "#27272A")
            2 -> gradientBox("#1E1B4B", "#0F172A", 24, "#6366F1")
            else -> gradientBox("#13182B", "#0B0E18", 24, "#2E3A5C")
        }
        val previewCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = previewBg
            setPadding(dp(18), dp(16), dp(18), dp(16))
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.setMargins(0, 0, 0, dp(18))
            layoutParams = lp
        }
        val baseSizes = listOf(11f, 17f, 12f, 12f, 11f)
        state.settings.widgetBlocks.forEachIndexed { idx, key ->
            val (txt, colHex) = AppRepository.resolveBlockText(this, state, key)
            previewCard.addView(TextView(this).apply {
                text = txt
                textSize = (baseSizes.getOrElse(idx) { 12f }) * state.settings.widgetFontScale
                if (idx == 1) setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor(colHex))
                setPadding(0, if (idx > 0) dp(4) else 0, 0, 0)
            })
        }
        contentContainer.addView(previewCard)

        // App Themes
        contentContainer.addView(TextView(this).apply {
            text = "ТЕМА ПРИЛОЖЕНИЯ"
            textSize = 11f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(p.accent))
            setPadding(dp(2), 0, 0, dp(8))
        })

        palettes.forEachIndexed { idx, palette ->
            val selected = state.settings.themeId == idx
            val themeBtn = pillButton(
                (if (selected) "✓  " else "") + palette.name,
                if (selected) p.accentSoft else p.cardTop,
                if (selected) "#FFFFFF" else p.textSub,
                if (selected) p.accent else p.cardStroke
            ) {
                state.settings = state.settings.copy(themeId = idx)
                saveAndSync()
                buildMainUi()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(0, 0, 0, dp(8))
                }
            }
            contentContainer.addView(themeBtn)
        }

        // Widget Constructor
        contentContainer.addView(TextView(this).apply {
            text = "СТИЛЬ И ЭЛЕМЕНТЫ ВИДЖЕТА"
            textSize = 11f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor(p.accent))
            setPadding(dp(2), dp(14), 0, dp(8))
        })

        val bgRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(0 to "Сапфир", 1 to "AMOLED", 2 to "Индиго").forEachIndexed { i, (styleIdx, label) ->
            val sel = state.settings.widgetBgStyle == styleIdx
            bgRow.addView(
                pillButton(label, if (sel) p.accent else p.cardTop, if (sel) "#FFFFFF" else p.textSub, p.cardStroke) {
                    state.settings = state.settings.copy(widgetBgStyle = styleIdx)
                    saveAndSync()
                    renderCurrentSection()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (i < 2) setMargins(0, 0, dp(6), 0)
                    }
                }
            )
        }
        contentContainer.addView(bgRow)

        val sizeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, dp(12))
        }
        listOf(0.85f to "Шрифт S", 1.0f to "Шрифт M", 1.2f to "Шрифт L").forEachIndexed { i, (scale, label) ->
            val sel = state.settings.widgetFontScale == scale
            sizeRow.addView(
                pillButton(label, if (sel) p.accent else p.cardTop, if (sel) "#FFFFFF" else p.textSub, p.cardStroke) {
                    state.settings = state.settings.copy(widgetFontScale = scale)
                    saveAndSync()
                    renderCurrentSection()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (i < 2) setMargins(0, 0, dp(6), 0)
                    }
                }
            )
        }
        contentContainer.addView(sizeRow)

        // Draggable/Reorderable Widget Blocks
        val blocks = state.settings.widgetBlocks.toMutableList()
        val labelMap = AppRepository.availableWidgetBlocks.toMap()

        blocks.forEachIndexed { idx, key ->
            val itemRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = gradientBox(p.cardTop, p.cardBottom, 16, p.cardStroke)
                setPadding(dp(14), dp(10), dp(10), dp(10))
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.setMargins(0, 0, 0, dp(8))
                layoutParams = lp
            }
            itemRow.addView(TextView(this).apply {
                text = "${idx + 1}. ${labelMap[key] ?: key}"
                textSize = 13f
                setTextColor(Color.parseColor(p.textMain))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })

            val upBtn = pillButton("↑", p.accentSoft, p.accent) {
                if (idx > 0) {
                    val tmp = blocks[idx - 1]
                    blocks[idx - 1] = blocks[idx]
                    blocks[idx] = tmp
                    state.settings = state.settings.copy(widgetBlocks = blocks)
                    saveAndSync()
                    renderCurrentSection()
                }
            }.apply { layoutParams = LinearLayout.LayoutParams(dp(38), dp(36)).apply { setMargins(0, 0, dp(4), 0) } }

            val downBtn = pillButton("↓", p.accentSoft, p.accent) {
                if (idx < blocks.lastIndex) {
                    val tmp = blocks[idx + 1]
                    blocks[idx + 1] = blocks[idx]
                    blocks[idx] = tmp
                    state.settings = state.settings.copy(widgetBlocks = blocks)
                    saveAndSync()
                    renderCurrentSection()
                }
            }.apply { layoutParams = LinearLayout.LayoutParams(dp(38), dp(36)).apply { setMargins(0, 0, dp(4), 0) } }

            val delBtn = pillButton("✕", "#3B1822", "#FB7185") {
                blocks.removeAt(idx)
                state.settings = state.settings.copy(widgetBlocks = blocks)
                saveAndSync()
                renderCurrentSection()
            }.apply { layoutParams = LinearLayout.LayoutParams(dp(38), dp(36)) }

            itemRow.addView(upBtn)
            itemRow.addView(downBtn)
            itemRow.addView(delBtn)
            contentContainer.addView(itemRow)
        }

        if (blocks.size < 5) {
            contentContainer.addView(
                pillButton("+ Добавить элемент на виджет", p.accent, "#FFFFFF") {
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
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        setMargins(0, dp(4), 0, dp(12))
                    }
                }
            )
        }

        contentContainer.addView(
            pillButton("Правила конфиденциальности", p.cardTop, p.textSub, p.cardStroke) {
                showPrivacyDialog(readOnly = true)
            }
        )
    }

    // ==================== КОНФИДЕНЦИАЛЬНОСТЬ И ОБУЧАЛКА ====================
    private fun showPrivacyDialog(readOnly: Boolean = false) {
        val text = "Правила конфиденциальности приложения «n1ghtixx»:\n\n" +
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
            "1/4 • Уроки и звонки\nНа вкладке «Уроки» уже загружено твоё расписание. Нажми на любую карточку урока, чтобы изменить предмет или кабинет.",
            "2/4 • Свои события и заметки\nВо вкладках «События» и «Заметки» можно записывать контрольные, встречи, домашние задания и идеи.",
            "3/4 • Будильник и таймер\nВо вкладке «Время» доступен быстрый таймер (5–45 мин) и будильники со звуком и вибрацией.",
            "4/4 • Студия виджета и темы\nВо вкладке «Студия» есть живое превью виджета: меняй тему, двигай блоки (↑ ↓) и добавляй новые элементы на рабочий стол!"
        )
        var step = 0

        fun showStep() {
            AlertDialog.Builder(this)
                .setTitle("n1ghtixx • Мини-обучение")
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
