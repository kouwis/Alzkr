package com.kouwis.alzkr.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * «اختبار الحفظ», inside «التسميع»: a verse picked at random from the range chosen lights up, and the
 * reader recites what follows it from memory, word by word, as in «التسميع». What it shows is not
 * kept with the reader's «التسميع»; only the last setup and the last result are (SharedPreferences "exam").
 */
object Exam {
    enum class Scope { Surah, Surahs, Ayat, Pages }

    data class Setup(
        val scope: Scope = Scope.Surah,
        val surah: Int = 1,
        val toSurah: Int = 2,
        val fromAyah: Int = 1,
        val toAyah: Int = 7,
        val fromPage: Int = 1,
        val toPage: Int = 20,
        val count: Int = 10,
        val after: Int = 1,
    )

    /** one question: the verse that lights up, and the verses to recite after it */
    class Question(val s: Int, val a: Int, val targets: List<String>) {
        val key get() = "$s:$a"
        var mistakes by mutableIntStateOf(0)
        var hints by mutableIntStateOf(0)
        var finished by mutableStateOf(false)
        var skipped by mutableStateOf(false)
        /** recited to the end, with no help and no word out of place */
        val right get() = finished && !skipped && mistakes == 0 && hints == 0
    }

    class Session(val label: String, val questions: List<Question>) {
        val started = System.currentTimeMillis()
        var ended = 0L
        var index by mutableIntStateOf(0)
        val current get() = questions.getOrNull(index)
        val rightCount get() = questions.count { it.right }
        val seconds get() = (((if (ended > 0) ended else System.currentTimeMillis()) - started) / 1000).toInt()
    }

    /** the test going on (in the mushaf) */
    var session by mutableStateOf<Session?>(null)
        private set
    /** the test just ended, while its result is shown */
    var result by mutableStateOf<Session?>(null)

    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("exam", Context.MODE_PRIVATE)

    fun loadSetup(c: Context): Setup = sp(c).let { p ->
        Setup(
            Scope.entries.getOrElse(p.getInt("scope", 0)) { Scope.Surah },
            p.getInt("surah", 1), p.getInt("toSurah", 2), p.getInt("fromAyah", 1), p.getInt("toAyah", 7),
            p.getInt("fromPage", 1), p.getInt("toPage", 20), p.getInt("count", 10), p.getInt("after", 1),
        )
    }

    private fun saveSetup(c: Context, s: Setup) = sp(c).edit()
        .putInt("scope", s.scope.ordinal).putInt("surah", s.surah).putInt("toSurah", s.toSurah)
        .putInt("fromAyah", s.fromAyah).putInt("toAyah", s.toAyah).putInt("fromPage", s.fromPage)
        .putInt("toPage", s.toPage).putInt("count", s.count).putInt("after", s.after).apply()

    /** «٨ من ١٠ · البقرة – آل عمران», or empty before the first test */
    fun lastResult(c: Context): String = sp(c).getString("last", "").orEmpty()

    /** the verses of the range, in order */
    fun range(q: QuranData, s: Setup): List<Pair<Int, Int>> {
        fun all(n: Int) = (1..q.surahs[n - 1].ayahs).map { n to it }
        return when (s.scope) {
            Scope.Surah -> all(s.surah)
            Scope.Surahs -> (minOf(s.surah, s.toSurah)..maxOf(s.surah, s.toSurah)).flatMap { all(it) }
            Scope.Ayat -> {
                val n = q.surahs[s.surah - 1].ayahs
                val a = s.fromAyah.coerceIn(1, n); val b = s.toAyah.coerceIn(1, n)
                (minOf(a, b)..maxOf(a, b)).map { s.surah to it }
            }
            Scope.Pages -> {
                val a = s.fromPage.coerceIn(1, 604); val b = s.toPage.coerceIn(1, 604)
                (minOf(a, b)..maxOf(a, b)).flatMap { q.versesOnPage(it, false) }.distinct()
            }
        }
    }

    fun label(q: QuranData, s: Setup): String = when (s.scope) {
        Scope.Surah -> q.surahName(s.surah)
        Scope.Surahs -> "${q.surahName(minOf(s.surah, s.toSurah))} – ${q.surahName(maxOf(s.surah, s.toSurah))}"
        Scope.Ayat -> "${q.surahName(s.surah)} ${ArabicText.num(minOf(s.fromAyah, s.toAyah))}–${ArabicText.num(maxOf(s.fromAyah, s.toAyah))}"
        Scope.Pages -> t("صفحة {0}–{1}", ArabicText.num(minOf(s.fromPage, s.toPage)), ArabicText.num(maxOf(s.fromPage, s.toPage)))
    }

    /**
     * Starts a test: verses of the range that have [Setup.after] verses after them in the same surah
     * (inside the range when it is wide enough), in random order. False when the range is too small.
     */
    fun start(c: Context, q: QuranData, setup: Setup): Boolean {
        saveSetup(c, setup)
        val verses = range(q, setup)
        val inRange = verses.map { "${it.first}:${it.second}" }.toSet()
        fun followers(s: Int, a: Int): List<String>? {
            val n = q.surahs[s - 1].ayahs
            if (a + setup.after > n) return null
            return (1..setup.after).map { "$s:${a + it}" }
        }
        var pool = verses.mapNotNull { (s, a) -> followers(s, a)?.takeIf { f -> f.all { it in inRange } }?.let { Question(s, a, it) } }
        if (pool.isEmpty()) pool = verses.mapNotNull { (s, a) -> followers(s, a)?.let { Question(s, a, it) } }
        if (pool.isEmpty()) return false
        session = Session(label(q, setup), pool.shuffled().take(setup.count.coerceAtLeast(1)))
        result = null
        return true
    }

    /** the test over (all answered, or «إنهاء»): its result is shown and kept as the last one */
    fun finish(c: Context) {
        val s = session ?: return
        s.ended = System.currentTimeMillis()
        sp(c).edit().putString("last", t("{0} من {1} · {2}", ArabicText.num(s.rightCount), ArabicText.num(s.questions.size), s.label)).apply()
        session = null
        result = s
    }

    /** leaving the mushaf in the middle of a test: nothing is kept */
    fun cancel() { session = null }
}
