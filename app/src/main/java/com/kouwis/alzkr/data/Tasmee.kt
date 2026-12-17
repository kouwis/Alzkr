package com.kouwis.alzkr.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * «التسميع»: reciting the mushaf from memory. While it is on, the page is written faintly and each
 * word the reader says fills in. What was recited is kept (per verse, the places of its words, as
 * in «المراجعة»), so a page recited before is full when the reader comes back to it.
 * Kept on the phone (SharedPreferences "tasmee").
 */
object Tasmee {
    var on by mutableStateOf(false)
        private set
    /** bumped on every change, so the pages redraw */
    var version by mutableIntStateOf(0)
        private set

    private var done: MutableMap<String, MutableSet<Int>> = HashMap()
    private var loaded = false

    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("tasmee", Context.MODE_PRIVATE)

    fun load(c: Context) {
        val p = sp(c)
        on = p.getBoolean("on", false)
        if (!loaded) {
            done = HashMap()
            p.getString("done", "").orEmpty().split(';').forEach { e ->
                val (k, v) = e.split('=').takeIf { it.size == 2 } ?: return@forEach
                done[k] = v.split(',').mapNotNull { it.toIntOrNull() }.toMutableSet()
            }
            loaded = true
        }
    }

    fun setOn(c: Context, v: Boolean) { sp(c).edit().putBoolean("on", v).apply(); on = v }

    /**
     * «اختبار الحفظ»: while a test runs, what is shown is its own (nothing of it is kept), and the
     * verse it asks about is lit.
     */
    private var test: MutableMap<String, MutableSet<Int>>? = null
    var lit by mutableStateOf<String?>(null)
        private set

    fun beginTest(shown: Map<String, Set<Int>>, litKey: String) {
        test = shown.mapValues { it.value.toMutableSet() }.toMutableMap()
        lit = litKey
        version++
    }

    fun endTest() { test = null; lit = null; version++ }

    fun words(key: String): Set<Int> = (test ?: done)[key].orEmpty()

    private fun save(c: Context) {
        sp(c).edit().putString("done", done.entries.filter { it.value.isNotEmpty() }
            .joinToString(";") { (k, v) -> "$k=" + v.sorted().joinToString(",") }).apply()
        version++
    }

    fun mark(c: Context, marks: List<Pair<String, Int>>) {
        if (marks.isEmpty()) return
        test?.let { t ->
            marks.forEach { (k, wi) -> t.getOrPut(k) { HashSet() }.add(wi) }
            version++
            return
        }
        var changed = false
        marks.forEach { (k, wi) -> if (done.getOrPut(k) { HashSet() }.add(wi)) changed = true }
        if (changed) save(c)
    }

    fun clearVerses(c: Context, keys: Collection<String>) { keys.forEach { done.remove(it) }; save(c) }
    fun clearAll(c: Context) { done.clear(); save(c) }

    // ---- matching what is heard to the words of the page ----

    private val marks = Regex("[ؐ-ًؚ-ٰٟۖ-ۭـ]")

    /** A word reduced to its bare letters, so that the speech service's spelling and the mushaf's meet. */
    /**
     * The word as it is said in full: the mushaf's small alif (ٰ) read as «ا» (قَٰتِلُوهُمۡ → قاتلوهم,
     * ٱلصَّلَوٰةَ → الصلاة), its small yaa and waw as letters. [norm] drops them instead (هَٰذَا → هذا);
     * a word may be heard either way, so both are tried.
     */
    fun normSaid(s: String): String = norm(
        s.replace("ىٰ", "ى").replace("وٰ", "ا").replace("\u0670", "ا")
            .replace('\u06E7', 'ي').replace('\u06E6', 'ي').replace('\u06E5', 'و')
    )

    /**
     * The other ways a word of the mushaf is written in ordinary spelling, all to be accepted:
     * its small alif dropped or read ([norm], [normSaid]); a hamza drawn on a stroke written on an
     * alif (يَسۡـَٔلُونَكَ, يسألونك); a plural's final alif the mushaf leaves out (جَآءُو, جاءوا).
     */
    fun spellings(w: String): List<String> {
        val forms = LinkedHashSet<String>()
        val onAlif = w.replace(Regex("\u0640[\u064B-\u0652]*\u0654"), "أ")
        for (x in listOf(w, onAlif)) { forms += norm(x); forms += normSaid(x) }
        forms.toList().forEach { f -> if (f.endsWith("و") && !w.trimEnd().endsWith("ا") && !w.contains("وا")) forms += f + "ا" }
        return forms.filter { it.isNotEmpty() }
    }

    fun norm(s: String): String = marks.replace(s, "")
        .replace('ٱ', 'ا').replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
        .replace('ى', 'ي').replace('ة', 'ه')
        // the hamza's seat differs between the mushaf and ordinary writing (شَيۡـًٔا, شيئا): it is left out on both sides
        .replace("ؤ", "").replace("ئ", "").replace("ء", "")
        .filter { it in 'ء'..'ي' }

    private fun similarity(a: String, b: String): Float {
        if (a.isEmpty() || b.isEmpty()) return 0f
        if (a == b) return 1f
        val d = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = d[0]; d[0] = i
            for (j in 1..b.length) {
                val tmp = d[j]
                d[j] = minOf(d[j] + 1, d[j - 1] + 1, prev + if (a[i - 1] == b[j - 1]) 0 else 1)
                prev = tmp
            }
        }
        return 1f - d[b.length].toFloat() / maxOf(a.length, b.length)
    }

    /** Whether a heard word is this word: the same letters, every one (after [norm]). */
    private fun sameOne(heard: String, word: String): Boolean =
        // every letter as written: «من» is not «فمن», «هدانا» is not «هداي»
        word.isNotEmpty() && heard == word

    private fun same(heard: String, w: Word) = sameOne(heard, w.bare) || w.alts.any { sameOne(heard, it) }

    /**
     * One word of the page to recite: its verse, its place in the verse, its bare letters, how many
     * words the verse has, and other ways it is said (the opening letters, spoken by their names).
     */
    class Word(val key: String, val wi: Int, val bare: String, val count: Int, val alts: List<String> = emptyList())

    // the disjoined letters that open some surahs, said by the letters' names (الم: ألف لام ميم)
    private val letterNames = mapOf(
        'ا' to "الف", 'ل' to "لام", 'م' to "ميم", 'ر' to "را", 'ص' to "صاد", 'ك' to "كاف", 'ه' to "ها",
        'ي' to "يا", 'ع' to "عين", 'ط' to "طا", 'س' to "سين", 'ح' to "حا", 'ق' to "قاف", 'ن' to "نون",
    )
    private val openingLetters = setOf(2, 3, 7, 10, 11, 12, 13, 14, 15, 19, 20, 26, 27, 28, 29, 30, 31, 32, 36, 38, 40, 41, 42, 43, 44, 45, 46, 50, 68)

    /** The other ways a word is said: for the opening letters, their names (with and without «ا» spelled «الف»). */
    fun altsOf(s: Int, a: Int, wi: Int, bare: String): List<String> {
        val opening = s in openingLetters && wi == 0 && (a == 1 || (s == 42 && a == 2))
        if (!opening) return emptyList()
        val names = bare.map { letterNames[it] ?: it.toString() }
        return listOf(names.joinToString(""), names.joinToString("").replace("الف", "ا"), names.joinToString("").replace("ميم", "مي"))
    }

    /**
     * Lines up what was heard with the page's words, from [from] on (a few words may be skipped,
     * and a word the service split in two is joined back). Returns the indices matched, in order.
     */
    /**
     * Word by word, in the mushaf's order: from [from], only the word whose turn it is can be heard;
     * anything else heard is passed over (a word said again, a slip, a word the service guessed wrong).
     * Words already recited are stepped over. Returns where the turn now is, and how many heard words
     * were used to get there.
     */
    /**
     * Whether a word passed over is only the reader saying again a word just recited (or the one
     * before it), which is no mistake.
     */
    fun repeated(heard: String, words: List<Word>, at: Int): Boolean =
        (maxOf(0, at - 3) until at).any { it in words.indices && same(heard, words[it]) }

    fun follow(heard: List<String>, words: List<Word>, from: Int, done: (Int) -> Boolean, passed: MutableList<Int>? = null): Pair<Int, Int> {
        var p = from
        while (p < words.size && done(p)) p++
        var t = 0
        var used = 0
        while (t < heard.size && p < words.size) {
            var n = 0
            // the word as heard, or split by the service into two or three (يا أيها, ألف لام ميم)
            for (k in 1..minOf(3, heard.size - t)) if (same(heard.subList(t, t + k).joinToString(""), words[p])) { n = k; break }
            if (n > 0) {
                t += n; used = t; p++
                while (p < words.size && done(p)) p++
            } else { passed?.add(t); t++ }
        }
        return p to used
    }

    fun align(heard: List<String>, words: List<Word>, from: Int): List<Int> {
        val out = ArrayList<Int>()
        var i = from
        var t = 0
        while (t < heard.size && i < words.size) {
            var hit = -1; var used = 1
            search@ for (j in i until minOf(words.size, i + 4)) {
                // the word as heard, or split by the service into two or three (ألف لام ميم)
                for (n in 1..minOf(3, heard.size - t)) {
                    val h = heard.subList(t, t + n).joinToString("")
                    if (same(h, words[j])) { hit = j; used = n; break@search }
                }
            }
            if (hit >= 0) { out += hit; i = hit + 1 }
            t += used
        }
        return out
    }

    /** Where on the page the heard words begin: the best place for their first two words, or -1. */
    fun anchor(heard: List<String>, words: List<Word>, prefer: Int, done: (Int) -> Boolean): Int {
        if (heard.isEmpty()) return -1
        // just where the reader stopped
        if (prefer in words.indices && align(heard.take(3), words, prefer).firstOrNull()?.let { it - prefer < 4 } == true) return prefer
        // else where on the page the first words are heard: a place not yet recited, nearest to where
        // the reader stopped (so «الرحيم» said again is the one still missing, not the basmala's)
        val starts = words.indices.filter { j -> align(heard.take(3), words, j).firstOrNull() == j }
        if (starts.isEmpty()) return -1
        val open = starts.filter { !done(it) }.ifEmpty { starts }
        val from = prefer.coerceIn(0, words.size - 1)
        return open.minByOrNull { j -> if (j >= from) j - from else (from - j) + words.size }!!
    }
}
