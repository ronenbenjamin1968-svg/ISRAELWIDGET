package com.hebwidget.calendar

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.graphics.Typeface
import android.view.View
import android.widget.RemoteViews
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

class HebrewCalendarWidget : AppWidgetProvider() {

    companion object {
        const val ACTION_PREV = "com.hebwidget.calendar.PREV"
        const val ACTION_NEXT = "com.hebwidget.calendar.NEXT"
        const val ACTION_TODAY = "com.hebwidget.calendar.TODAY"
        private const val PREFS = "hebwidget"

        private val DAY_NAMES = mapOf(
            DayOfWeek.SUNDAY to "יום ראשון",
            DayOfWeek.MONDAY to "יום שני",
            DayOfWeek.TUESDAY to "יום שלישי",
            DayOfWeek.WEDNESDAY to "יום רביעי",
            DayOfWeek.THURSDAY to "יום חמישי",
            DayOfWeek.FRIDAY to "יום שישי",
            DayOfWeek.SATURDAY to "שבת קודש"
        )

        private val GREG_MONTHS = arrayOf(
            "ינואר", "פברואר", "מרץ", "אפריל", "מאי", "יוני",
            "יולי", "אוגוסט", "ספטמבר", "אוקטובר", "נובמבר", "דצמבר"
        )

        private fun kindColor(k: Kind): Int = when (k) {
            Kind.YOM_TOV -> Color.parseColor("#FF8787")
            Kind.CHOL_HAMOED -> Color.parseColor("#FFC078")
            Kind.FAST -> Color.parseColor("#B197FC")
            Kind.MINOR -> Color.parseColor("#63E6BE")
            Kind.MODERN -> Color.parseColor("#74C0FC")
            Kind.ROSH_CHODESH -> Color.parseColor("#8CE99A")
            Kind.EREV -> Color.parseColor("#CED4DA")
        }
    }

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(ctx, mgr, it) }
    }

    override fun onAppWidgetOptionsChanged(
        ctx: Context, mgr: AppWidgetManager, id: Int, newOptions: Bundle
    ) {
        update(ctx, mgr, id)
    }

    override fun onDeleted(ctx: Context, ids: IntArray) {
        val e = prefs(ctx).edit()
        ids.forEach { e.remove("off_$it") }
        e.apply()
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            ACTION_PREV, ACTION_NEXT, ACTION_TODAY -> {
                val id = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID
                )
                if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
                val p = prefs(ctx)
                val off = p.getInt("off_$id", 0)
                val newOff = when (intent.action) {
                    ACTION_PREV -> off - 1
                    ACTION_NEXT -> off + 1
                    else -> 0
                }
                p.edit().putInt("off_$id", newOff).apply()
                update(ctx, AppWidgetManager.getInstance(ctx), id)
            }

            Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                val mgr = AppWidgetManager.getInstance(ctx)
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, HebrewCalendarWidget::class.java))
                val e = prefs(ctx).edit()
                ids.forEach { e.putInt("off_$it", 0) }
                e.apply()
                ids.forEach { update(ctx, mgr, it) }
            }

            else -> super.onReceive(ctx, intent)
        }
    }

    // ---------------------------------------------------------------------------------------

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun rid(ctx: Context, name: String): Int =
        ctx.resources.getIdentifier(name, "id", ctx.packageName)

    private fun pending(ctx: Context, id: Int, action: String): PendingIntent {
        val i = Intent(ctx, HebrewCalendarWidget::class.java)
            .setAction(action)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        return PendingIntent.getBroadcast(
            ctx, id * 10 + action.hashCode().and(7), i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun bgFor(kind: Kind?, shabbat: Boolean, rc: Boolean, today: Boolean): Int {
        val name = when {
            kind == Kind.YOM_TOV -> "yomtov"
            kind == Kind.CHOL_HAMOED -> "chol"
            kind == Kind.FAST -> "fast"
            kind == Kind.MINOR -> "minor"
            kind == Kind.MODERN -> "modern"
            shabbat -> "shabbat"
            rc -> "rc"
            else -> "none"
        }
        return when (name) {
            "yomtov" -> if (today) R.drawable.bg_yomtov_today else R.drawable.bg_yomtov
            "chol" -> if (today) R.drawable.bg_chol_today else R.drawable.bg_chol
            "fast" -> if (today) R.drawable.bg_fast_today else R.drawable.bg_fast
            "minor" -> if (today) R.drawable.bg_minor_today else R.drawable.bg_minor
            "modern" -> if (today) R.drawable.bg_modern_today else R.drawable.bg_modern
            "shabbat" -> if (today) R.drawable.bg_shabbat_today else R.drawable.bg_shabbat
            "rc" -> if (today) R.drawable.bg_rc_today else R.drawable.bg_rc
            else -> if (today) R.drawable.bg_none_today else R.drawable.bg_none
        }
    }

    private fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
        val off = prefs(ctx).getInt("off_$id", 0)
        val today = LocalDate.now()
        val shown = YearMonth.from(today).plusMonths(off.toLong())
        val rv = RemoteViews(ctx.packageName, R.layout.widget_calendar)

        // גובה הווידג'ט — מסתירים חלקים כשהוא קטן
        val opts = mgr.getAppWidgetOptions(id)
        val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val showToday = minH == 0 || minH >= 220
        val showEvents = minH == 0 || minH >= 320

        // ---- כותרת ----
        val firstDay = shown.atDay(1)
        val lastDay = shown.atEndOfMonth()
        val hFirst = HebrewDates.toHebrew(firstDay)
        val hLast = HebrewDates.toHebrew(lastDay)
        rv.setTextViewText(R.id.tv_title, hebrewRangeTitle(hFirst, hLast))
        rv.setTextViewText(R.id.tv_subtitle, "${GREG_MONTHS[shown.monthValue - 1]} ${shown.year}")

        rv.setOnClickPendingIntent(R.id.btn_prev, pending(ctx, id, ACTION_PREV))
        rv.setOnClickPendingIntent(R.id.btn_next, pending(ctx, id, ACTION_NEXT))
        rv.setOnClickPendingIntent(R.id.title_box, pending(ctx, id, ACTION_TODAY))

        // ---- פס "היום" ----
        if (showToday) {
            rv.setViewVisibility(R.id.tv_today, View.VISIBLE)
            val hToday = HebrewDates.toHebrew(today)
            val titles = Holidays.eventsFor(hToday, today.dayOfWeek)
                .map { it.title }
                .distinct()
            var line = "${DAY_NAMES[today.dayOfWeek]} · ${HebrewDates.full(hToday)}"
            if (titles.isNotEmpty()) line += "\n" + titles.joinToString(" · ")
            rv.setTextViewText(R.id.tv_today, line)
        } else {
            rv.setViewVisibility(R.id.tv_today, View.GONE)
        }

        // ---- גריד החודש ----
        val lead = firstDay.dayOfWeek.value % 7 // ראשון=0 ... שבת=6
        val weeks = (lead + shown.lengthOfMonth() + 6) / 7
        val gridStart = firstDay.minusDays(lead.toLong())

        for (r in 0 until 6) {
            rv.setViewVisibility(rid(ctx, "row_$r"), if (r < weeks) View.VISIBLE else View.GONE)
        }

        for (r in 0 until weeks) for (c in 0 until 7) {
            val date = gridStart.plusDays((r * 7 + c).toLong())
            val inMonth = YearMonth.from(date) == shown
            val h = HebrewDates.toHebrew(date)
            val evs = Holidays.eventsFor(h, date.dayOfWeek)

            val kind = evs.map { it.kind }
                .filter { it != Kind.ROSH_CHODESH && it != Kind.EREV }
                .minByOrNull { it.ordinal }
            val shabbat = date.dayOfWeek == DayOfWeek.SATURDAY
            val rc = evs.any { it.kind == Kind.ROSH_CHODESH }
            val isToday = date == today

            val cell = rid(ctx, "cell_${r}_$c")
            val tvH = rid(ctx, "tv_h_${r}_$c")
            val tvG = rid(ctx, "tv_g_${r}_$c")

            rv.setInt(cell, "setBackgroundResource", bgFor(kind, shabbat, rc, isToday))

            // יום עברי; ביום א׳ של חודש מציגים את שם החודש
            val hebText = if (h.day == 1) {
                SpannableStringBuilder(HebrewDates.monthName(h.month, h.leap)).apply {
                    setSpan(RelativeSizeSpan(0.72f), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            } else {
                SpannableStringBuilder(HebrewDates.dayString(h))
            }
            rv.setTextViewText(tvH, hebText)
            rv.setTextViewText(
                tvG,
                if (date.dayOfMonth == 1) "1/${date.monthValue}" else date.dayOfMonth.toString()
            )

            val hebColor = if (inMonth) Color.WHITE else Color.parseColor("#66FFFFFF")
            val gColor = if (inMonth) Color.parseColor("#99FFFFFF") else Color.parseColor("#44FFFFFF")
            rv.setTextColor(tvH, hebColor)
            rv.setTextColor(tvG, gColor)
        }

        // ---- רשימת אירועים ----
        if (showEvents) {
            rv.setViewVisibility(R.id.tv_events, View.VISIBLE)
            rv.setTextViewText(R.id.tv_events, buildEventList(today, shown, off == 0))
        } else {
            rv.setViewVisibility(R.id.tv_events, View.GONE)
        }

        mgr.updateAppWidget(id, rv)
    }

    private fun hebrewRangeTitle(a: HDate, b: HDate): String {
        val nameA = HebrewDates.monthName(a.month, a.leap)
        val nameB = HebrewDates.monthName(b.month, b.leap)
        return when {
            a.year == b.year && a.month == b.month -> "$nameA ${HebrewDates.yearString(a.year)}"
            a.year == b.year -> "$nameA – $nameB ${HebrewDates.yearString(a.year)}"
            else -> "$nameA ${HebrewDates.yearString(a.year)} – $nameB ${HebrewDates.yearString(b.year)}"
        }
    }

    // ---------------------------------------------------------------------------------------

    private class Span(
        val title: String,
        val kind: Kind,
        val start: LocalDate,
        var end: LocalDate,
        val hStart: HDate,
        var hEnd: HDate
    )

    private fun buildEventList(today: LocalDate, shown: YearMonth, current: Boolean): CharSequence {
        val base = if (current) today else shown.atDay(1)
        val scanFrom = base.minusDays(10)
        val scanTo = if (current) today.plusDays(75) else shown.atEndOfMonth()

        val open = HashMap<String, Span>()
        val spans = ArrayList<Span>()
        var d = scanFrom
        while (!d.isAfter(scanTo)) {
            val h = HebrewDates.toHebrew(d)
            for (e in Holidays.eventsFor(h, d.dayOfWeek)) {
                if (e.kind == Kind.EREV) continue
                val cur = open[e.group]
                if (cur != null && cur.end == d.minusDays(1)) {
                    cur.end = d
                    cur.hEnd = h
                } else {
                    val s = Span(e.group, e.kind, d, d, h, h)
                    open[e.group] = s
                    spans.add(s)
                }
            }
            d = d.plusDays(1)
        }

        val lines = spans
            .filter { !it.end.isBefore(base) && !it.start.isAfter(scanTo) }
            .filter { current || !it.start.isAfter(shown.atEndOfMonth()) }
            .take(5)

        val sb = SpannableStringBuilder()
        if (lines.isEmpty()) {
            sb.append("אין חגים או מועדים בתקופה זו")
            return sb
        }
        for ((i, s) in lines.withIndex()) {
            if (i > 0) sb.append('\n')
            val t0 = sb.length
            sb.append(s.title)
            sb.setSpan(ForegroundColorSpan(kindColor(s.kind)), t0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(StyleSpan(Typeface.BOLD), t0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

            val d0 = sb.length
            sb.append("  ").append(dateRange(s))
            sb.setSpan(ForegroundColorSpan(Color.parseColor("#B3FFFFFF")), d0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(RelativeSizeSpan(0.9f), d0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

            if (current) {
                val rel = relative(today, s.start, s.end)
                if (rel != null) {
                    val r0 = sb.length
                    sb.append("  ·  ").append(rel)
                    sb.setSpan(ForegroundColorSpan(Color.parseColor("#FFD43B")), r0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(RelativeSizeSpan(0.9f), r0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
        return sb
    }

    private fun dateRange(s: Span): String {
        val a = s.hStart
        val b = s.hEnd
        if (s.start == s.end) return HebrewDates.dayMonth(a)
        return if (a.month == b.month && a.year == b.year) {
            "${HebrewDates.gematria(a.day)}–${HebrewDates.gematria(b.day)} ${HebrewDates.monthName(a.month, a.leap)}"
        } else {
            "${HebrewDates.dayMonth(a)} – ${HebrewDates.dayMonth(b)}"
        }
    }

    private fun relative(today: LocalDate, start: LocalDate, end: LocalDate): String? {
        if (!today.isBefore(start) && !today.isAfter(end)) return "היום"
        return when (val n = ChronoUnit.DAYS.between(today, start)) {
            1L -> "מחר"
            2L -> "מחרתיים"
            else -> if (n > 2) "בעוד $n ימים" else null
        }
    }
}
