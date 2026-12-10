package com.kouwis.alzkr.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

/**
 * «صيام رمضان»: for each Hijri year, each day of Ramadan is fasted, missed (owed as qada), or not
 * yet marked; and the qada: days owed from years before the app (added by hand) and the days made up.
 * Kept on the phone (SharedPreferences "fasting").
 */
object Fasting {
    const val NONE = '0'; const val FASTED = 'f'; const val MISSED = 'm'

    /** bumped on every change, so the screens read the new state */
    var version by mutableIntStateOf(0)
        private set

    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("fasting", Context.MODE_PRIVATE)

    /** The Hijri year whose Ramadan is the current or the latest one. */
    fun currentYear(today: LocalDate = LocalDate.now()): Int {
        val h = Hijri.hijrah(today)
        val y = h.get(ChronoField.YEAR)
        return if (h.get(ChronoField.MONTH_OF_YEAR) >= 9) y else y - 1
    }

    fun ramadanStart(year: Int): LocalDate = Hijri.gregorianOf(HijrahDate.of(year, 9, 1))
    fun ramadanLength(year: Int): Int = HijrahDate.of(year, 9, 1).lengthOfMonth()

    fun days(c: Context, year: Int): CharArray {
        val raw = sp(c).getString("r$year", null) ?: ""
        return CharArray(30) { raw.getOrNull(it) ?: NONE }
    }

    fun setDay(c: Context, year: Int, day: Int, state: Char) {
        val d = days(c, year); d[day - 1] = state
        sp(c).edit().putString("r$year", String(d)).apply(); version++
    }

    /** every year marked, and its missed days */
    private fun missedAll(c: Context): Int = sp(c).all.keys.filter { it.startsWith("r") }.sumOf { k ->
        (sp(c).getString(k, "") ?: "").count { it == MISSED }
    }

    fun extraOwed(c: Context) = sp(c).getInt("extra", 0)
    fun setExtraOwed(c: Context, n: Int) { sp(c).edit().putInt("extra", n.coerceIn(0, 999)).apply(); version++ }

    /** the dates (epoch days) of the qada days made up */
    fun qadaDone(c: Context): List<LocalDate> =
        (sp(c).getString("done", "") ?: "").split(',').mapNotNull { it.toLongOrNull() }.sorted().map { LocalDate.ofEpochDay(it) }

    fun addQada(c: Context, day: LocalDate) {
        val list = qadaDone(c).map { it.toEpochDay() } + day.toEpochDay()
        sp(c).edit().putString("done", list.joinToString(",")).apply(); version++
    }

    fun removeQada(c: Context, day: LocalDate) {
        val list = qadaDone(c).map { it.toEpochDay() }.toMutableList(); list.remove(day.toEpochDay())
        sp(c).edit().putString("done", list.joinToString(",")).apply(); version++
    }

    fun owed(c: Context) = missedAll(c) + extraOwed(c)
}
