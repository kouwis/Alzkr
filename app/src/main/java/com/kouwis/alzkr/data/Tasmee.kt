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

    fun words(key: String): Set<Int> = done[key].orEmpty()

    private fun save(c: Context) {
        sp(c).edit().putString("done", done.entries.filter { it.value.isNotEmpty() }
            .joinToString(";") { (k, v) -> "$k=" + v.sorted().joinToString(",") }).apply()
        version++
    }

    fun mark(c: Context, marks: List<Pair<String, Int>>) {
        if (marks.isEmpty()) return
        var changed = false
        marks.forEach { (k, wi) -> if (done.getOrPut(k) { HashSet() }.add(wi)) changed = true }
        if (changed) save(c)
    }

    fun clearVerses(c: Context, keys: Collection<String>) { keys.forEach { done.remove(it) }; save(c) }
    fun clearAll(c: Context) { done.clear(); save(c) }

    // ---- matching what is heard to the words of the page ----

    private val marks = Regex("[ؐ-ًؚ-ٰٟۖ-ۭـ]")

    /** A word reduced to its bare letters, so that the speech service's spelling and the mushaf's meet. */
    fun norm(s: String): String = marks.replace(s, "")
        .replace('ٱ', 'ا').replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
        .replace('ى', 'ي').replace('ة', 'ه').replace('ؤ', 'و').replace('ئ', 'ي').replace("ء", "")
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

    private fun same(heard: String, word: String) = word.isNotEmpty() && similarity(heard, word) >= (if (word.length <= 3) 0.66f else 0.6f)

    /** One word of the page to recite: its verse, its place in the verse, its bare letters, and how many words the verse has. */
    class Word(val key: String, val wi: Int, val bare: String, val count: Int)

    /**
     * Lines up what was heard with the page's words, from [from] on (a few words may be skipped,
     * and a word the service split in two is joined back). Returns the indices matched, in order.
     */
    fun align(heard: List<String>, words: List<Word>, from: Int): List<Int> {
        val out = ArrayList<Int>()
        var i = from
        var t = 0
        while (t < heard.size && i < words.size) {
            val h = heard[t]
            val joined = if (t + 1 < heard.size) h + heard[t + 1] else null
            var hit = -1; var used = 1
            for (j in i until minOf(words.size, i + 4)) {
                if (same(h, words[j].bare)) { hit = j; break }
                if (joined != null && same(joined, words[j].bare)) { hit = j; used = 2; break }
            }
            if (hit >= 0) { out += hit; i = hit + 1 }
            t += used
        }
        return out
    }

    /** Where on the page the heard words begin: the best place for their first two words, or -1. */
    fun anchor(heard: List<String>, words: List<Word>, prefer: Int): Int {
        if (heard.isEmpty()) return -1
        // just where the reader stopped, or anywhere on the page they start from
        if (prefer in words.indices && align(heard.take(2), words, prefer).firstOrNull()?.let { it - prefer < 4 } == true) return prefer
        var best = -1
        for (j in words.indices) {
            if (!same(heard[0], words[j].bare)) continue
            if (heard.size < 2 || (j + 1 < words.size && same(heard[1], words[j + 1].bare))) { best = j; break }
            if (best < 0) best = j
        }
        return best
    }
}
