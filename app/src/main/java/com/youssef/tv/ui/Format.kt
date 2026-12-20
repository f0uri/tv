package com.youssef.tv.ui

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** A clock time for the "last updated" line: 21:40. */
fun formatClock(millis: Long, english: Boolean): String {
    val locale = if (english) Locale.ENGLISH else Locale.forLanguageTag("ar")
    return SimpleDateFormat("HH:mm", locale).format(Date(millis))
}

/**
 * "اليوم 21:40" / "أمس 21:40" / "20/12 21:40". Short on purpose: it sits under a row title.
 */
fun formatUpdated(millis: Long, english: Boolean): String {
    if (millis <= 0L) return ""
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = millis }
    val clock = formatClock(millis, english)
    val sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    if (sameDay) return if (english) "Today $clock" else "اليوم $clock"
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val wasYesterday = yesterday.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
        yesterday.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    if (wasYesterday) return if (english) "Yesterday $clock" else "أمس $clock"
    val date = SimpleDateFormat("d/M", if (english) Locale.ENGLISH else Locale.forLanguageTag("ar"))
        .format(Date(millis))
    return "$date $clock"
}

/** A playlist nobody refreshed for a day is worth a word: streams rot. */
fun isStale(millis: Long): Boolean =
    millis > 0L && System.currentTimeMillis() - millis > 24L * 60 * 60 * 1000

/** Left-to-right text inside an Arabic line (addresses, codes). */
fun ltr(text: String): String = "\u202A$text\u202C"
