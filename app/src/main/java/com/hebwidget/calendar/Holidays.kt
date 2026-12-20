package com.hebwidget.calendar

import com.hebwidget.calendar.HebrewDates.ADAR
import com.hebwidget.calendar.HebrewDates.ADAR_1
import com.hebwidget.calendar.HebrewDates.AV
import com.hebwidget.calendar.HebrewDates.ELUL
import com.hebwidget.calendar.HebrewDates.IYAR
import com.hebwidget.calendar.HebrewDates.KISLEV
import com.hebwidget.calendar.HebrewDates.NISAN
import com.hebwidget.calendar.HebrewDates.SHEVAT
import com.hebwidget.calendar.HebrewDates.SIVAN
import com.hebwidget.calendar.HebrewDates.TAMUZ
import com.hebwidget.calendar.HebrewDates.TEVET
import com.hebwidget.calendar.HebrewDates.TISHRI
import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY

enum class Kind { YOM_TOV, CHOL_HAMOED, FAST, MINOR, MODERN, ROSH_CHODESH, EREV }

/** group משמש לאיחוד ימים רצופים (למשל פסח ט״ו–כ״א) ברשימת האירועים. */
data class Event(val title: String, val kind: Kind, val group: String = title)

/** חגים ומועדים לפי מנהג ישראל (יום טוב אחד, שמיני עצרת = שמחת תורה). */
object Holidays {

    private fun isHaatzmaut(d: Int, dow: DayOfWeek): Boolean =
        (d == 5 && dow in listOf(SUNDAY, TUESDAY, WEDNESDAY, THURSDAY)) ||
            ((d == 4 || d == 3) && dow == THURSDAY) ||
            (d == 6 && dow == TUESDAY)

    fun eventsFor(h: HDate, dow: DayOfWeek): List<Event> {
        val out = ArrayList<Event>(2)
        val m = h.month
        val d = h.day
        val sat = dow == SATURDAY

        when (m) {
            TISHRI -> when {
                d == 1 || d == 2 -> out += Event("ראש השנה", Kind.YOM_TOV)
                d == 3 && !sat -> out += Event("צום גדליה", Kind.FAST)
                d == 4 && dow == SUNDAY -> out += Event("צום גדליה", Kind.FAST)
                d == 9 -> out += Event("ערב יום כיפור", Kind.EREV)
                d == 10 -> out += Event("יום כיפור", Kind.YOM_TOV)
                d == 14 -> out += Event("ערב סוכות", Kind.EREV)
                d == 15 -> out += Event("סוכות", Kind.YOM_TOV)
                d in 16..20 -> out += Event("חול המועד סוכות", Kind.CHOL_HAMOED, "סוכות")
                d == 21 -> out += Event("הושענא רבה", Kind.CHOL_HAMOED, "סוכות")
                d == 22 -> out += Event("שמיני עצרת ושמחת תורה", Kind.YOM_TOV)
            }

            KISLEV -> if (d >= 25) out += Event("חנוכה", Kind.MINOR)

            TEVET -> {
                val kislevLen = HebrewDates.monthLength(h.year, KISLEV)
                if (d <= 32 - kislevLen) out += Event("חנוכה", Kind.MINOR)
                if (d == 10) out += Event("עשרה בטבת", Kind.FAST)
            }

            SHEVAT -> if (d == 15) out += Event("ט״ו בשבט", Kind.MINOR)

            ADAR_1 -> {
                if (d == 14) out += Event("פורים קטן", Kind.MINOR)
                if (d == 15) out += Event("שושן פורים קטן", Kind.MINOR)
            }

            ADAR -> {
                if ((d == 13 && !sat) || (d == 11 && dow == THURSDAY))
                    out += Event("תענית אסתר", Kind.FAST)
                if (d == 14) out += Event("פורים", Kind.MINOR)
                if (d == 15) out += Event("שושן פורים", Kind.MINOR)
            }

            NISAN -> when {
                d == 14 -> out += Event("ערב פסח", Kind.EREV)
                d == 15 -> out += Event("פסח", Kind.YOM_TOV)
                d in 16..20 -> out += Event("חול המועד פסח", Kind.CHOL_HAMOED, "פסח")
                d == 21 -> out += Event("שביעי של פסח", Kind.YOM_TOV, "פסח")
                (d == 27 && dow != FRIDAY && dow != SUNDAY) ||
                    (d == 26 && dow == THURSDAY) ||
                    (d == 28 && dow == MONDAY) ->
                    out += Event("יום השואה", Kind.MODERN)
            }

            IYAR -> {
                if (d <= 5 && isHaatzmaut(d + 1, dow.plus(1)))
                    out += Event("יום הזיכרון", Kind.MODERN)
                if (isHaatzmaut(d, dow)) out += Event("יום העצמאות", Kind.MODERN)
                if (d == 18) out += Event("ל״ג בעומר", Kind.MINOR)
                if (d == 28) out += Event("יום ירושלים", Kind.MODERN)
            }

            SIVAN -> {
                if (d == 5) out += Event("ערב שבועות", Kind.EREV)
                if (d == 6) out += Event("שבועות", Kind.YOM_TOV)
            }

            TAMUZ -> if ((d == 17 && !sat) || (d == 18 && dow == SUNDAY))
                out += Event("שבעה עשר בתמוז", Kind.FAST)

            AV -> {
                if ((d == 9 && !sat) || (d == 10 && dow == SUNDAY))
                    out += Event("תשעה באב", Kind.FAST)
                if (d == 15) out += Event("ט״ו באב", Kind.MINOR)
            }

            ELUL -> if (d == 29) out += Event("ערב ראש השנה", Kind.EREV)
        }

        // ראש חודש: יום 30 של החודש הקודם ויום 1 (חוץ מתשרי)
        if (d == 30) {
            val next = HebrewDates.nextMonth(m, h.leap)
            val name = "ראש חודש " + HebrewDates.monthName(next, h.leap)
            out += Event(name, Kind.ROSH_CHODESH)
        } else if (d == 1 && m != TISHRI) {
            val name = "ראש חודש " + HebrewDates.monthName(m, h.leap)
            out += Event(name, Kind.ROSH_CHODESH)
        }
        return out
    }
}
