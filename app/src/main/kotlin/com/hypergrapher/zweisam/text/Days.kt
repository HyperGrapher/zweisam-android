package com.hypergrapher.zweisam.text

import com.hypergrapher.zweisam.asr.Lang
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val turkish = Locale.forLanguageTag("tr")

/** The day of a time from the backend, in the phone's time zone. */
fun dayOf(
    millis: Double,
    zone: ZoneId = ZoneId.systemDefault(),
): LocalDate = Instant.ofEpochMilli(millis.toLong()).atZone(zone).toLocalDate()

/** "Bugün", "Dün" or "Pazartesi, 28 Aralık", with the year if it isn't this one. */
fun dayLabel(
    day: LocalDate,
    today: LocalDate,
    lang: Lang,
): String {
    val t = copyFor(lang)
    if (day == today) return t.today
    if (day == today.minusDays(1)) return t.yesterday
    val date = if (lang == Lang.German) "EEEE, d. MMMM" else "EEEE, d MMMM"
    val year = if (day.year == today.year) "" else " yyyy"
    val locale = if (lang == Lang.German) Locale.GERMAN else turkish
    return DateTimeFormatter.ofPattern(date + year, locale).format(day)
}

private val clock = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

/** 24 hours in both languages. */
fun timeLabel(
    millis: Double,
    zone: ZoneId = ZoneId.systemDefault(),
): String = clock.format(Instant.ofEpochMilli(millis.toLong()).atZone(zone))
