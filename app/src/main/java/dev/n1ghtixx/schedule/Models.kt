package dev.n1ghtixx.schedule

data class BellSlot(
    val number: Int,
    val start: String,
    val end: String
)

data class LessonItem(
    val id: String,
    val number: Int,
    val subject: String,
    val room: String = ""
)

data class EventItem(
    val id: String,
    val title: String,
    val dateIso: String,
    val time: String,
    val note: String = ""
)

data class NoteItem(
    val id: String,
    val title: String,
    val body: String,
    val updatedAt: String
)

data class AlarmItem(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val label: String,
    val enabled: Boolean
)

data class AppSettings(
    val themeId: Int = 0,
    val privacyAccepted: Boolean = false,
    val onboardingDone: Boolean = false,
    val widgetBgStyle: Int = 0,
    val widgetFontScale: Float = 1.0f,
    val widgetPaddingDp: Int = 16,
    val widgetBlocks: List<String> = listOf("DATE_STATUS", "CURRENT_LESSON", "TIME_LEFT", "NEXT_LESSONS")
)
