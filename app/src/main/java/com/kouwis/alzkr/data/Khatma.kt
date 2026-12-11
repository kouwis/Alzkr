package com.kouwis.alzkr.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * «الخاتمة»: a reading of the whole Quran kept apart from «متابعة». Its pages move only while the
 * mushaf is opened from its button; reading anywhere else leaves it where it stopped.
 */
object Khatma {
    /** the page it stopped at; 0 until it is first opened */
    var page by mutableIntStateOf(0)
        private set

    private fun sp(c: Context) = c.getSharedPreferences("khatma", Context.MODE_PRIVATE)
    fun load(c: Context) { page = sp(c).getInt("page", 0).coerceIn(0, 604) }

    /** where opening it goes: its page, or the Fatiha the first time and after a completed khatma */
    fun openPage(c: Context): Int {
        val done = sp(c).getBoolean("done", false)
        if (done) { sp(c).edit().putBoolean("done", false).putInt("page", 1).apply(); page = 1 }
        return if (page in 1..604) page else 1
    }

    /** a page read in it; true when this is its last page (the khatma is complete) */
    fun read(c: Context, p: Int): Boolean {
        page = p
        val last = p == 604
        sp(c).edit().putInt("page", p).putBoolean("done", last).apply()
        return last
    }

    /** «ابدأ خاتمة جديدة» */
    fun restart(c: Context) { sp(c).edit().clear().apply(); page = 0 }
}
