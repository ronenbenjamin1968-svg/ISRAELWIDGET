package com.hebwidget.calendar

import android.icu.util.Calendar
import android.icu.util.HebrewCalendar
import java.time.LocalDate
import java.time.ZoneId

/** תאריך עברי. month לפי ICU: תשרי=0 ... אלול=12 (אדר א׳=5, אדר/אדר ב׳=6). */
data class HDate(val year: Int, val month: Int, val day: Int) {
    val leap: Boolean get() = HebrewDates.isLeap(year)
}

object HebrewDates {
    const val TISHRI = 0
    const val HESHVAN = 1
    const val KISLEV = 2
    const val TEVET = 3
    const val SHEVAT = 4
    const val ADAR_1 = 5
    const val ADAR = 6
    const val NISAN = 7
    const val IYAR = 8
    const val SIVAN = 9
    const val TAMUZ = 10
    const val AV = 11
    const val ELUL = 12

    private val cal = HebrewCalendar()

    private val MONTHS = arrayOf(
        "תשרי", "חשוון", "כסלו", "טבת", "שבט", "אדר א׳", "אדר",
        "ניסן", "אייר", "סיוון", "תמוז", "אב", "אלול"
    )

    fun isLeap(year: Int): Boolean = (7 * year + 1) % 19 < 7

    @Synchronized
    fun toHebrew(d: LocalDate): HDate {
        val ms = d.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        cal.timeInMillis = ms
        return HDate(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DATE))
    }

    /** מספר הימים בחודש עברי (29 או 30). */
    @Synchronized
    fun monthLength(year: Int, month: Int): Int =
        HebrewCalendar(year, month, 1).getActualMaximum(Calendar.DATE)

    fun monthName(month: Int, leap: Boolean): String =
        if (month == ADAR) (if (leap) "אדר ב׳" else "אדר") else MONTHS[month]

    /** החודש העברי שאחרי month (מדלג על אדר א׳ בשנה פשוטה). */
    fun nextMonth(month: Int, leap: Boolean): Int = when {
        month == SHEVAT && !leap -> ADAR
        else -> month + 1
    }

    /** גימטריה: 10 -> י׳, 15 -> ט״ו, 787 -> תשפ״ז */
    fun gematria(n: Int): String {
        var x = n
        val sb = StringBuilder()
        while (x >= 400) { sb.append('ת'); x -= 400 }
        if (x >= 100) { sb.append("קרש"[x / 100 - 1]); x %= 100 }
        when (x) {
            15 -> { sb.append("טו"); x = 0 }
            16 -> { sb.append("טז"); x = 0 }
        }
        if (x >= 10) { sb.append("יכלמנסעפצ"[x / 10 - 1]); x %= 10 }
        if (x > 0) sb.append("אבגדהוזחט"[x - 1])
        val s = sb.toString()
        return if (s.length == 1) "$s׳" else s.substring(0, s.length - 1) + "״" + s.last()
    }

    fun yearString(year: Int): String = gematria(year % 1000)

    fun dayString(h: HDate): String = gematria(h.day)

    /** "י׳ טבת" */
    fun dayMonth(h: HDate): String = "${gematria(h.day)} ${monthName(h.month, h.leap)}"

    /** "י׳ טבת תשפ״ז" */
    fun full(h: HDate): String = "${dayMonth(h)} ${yearString(h.year)}"
}
