package com.example.skupsie.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.example.skupsie.data.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val LocalAccountData = staticCompositionLocalOf { AccountData() }
val LocalSelectedTask = staticCompositionLocalOf<String?> { null }
val LocalSelectedSession = staticCompositionLocalOf<String?> { null }
val LocalSessionDraft = staticCompositionLocalOf { SessionDraft() }
data class SessionDraft(val taskId: String? = null, val studyMinutes: Int = 25,
    val breakMinutes: Int = 5, val strict: Boolean = false)
fun dayLabel(iso: String): String = (if (iso.length == 10) LocalDate.parse(iso) else FocusDates.day(iso))
    .format(DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("pl")))
fun timeLabel(iso: String): String = FocusDates.dateTime(iso).format(DateTimeFormatter.ofPattern("HH:mm"))
