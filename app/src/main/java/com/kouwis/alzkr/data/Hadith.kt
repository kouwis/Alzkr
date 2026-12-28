package com.kouwis.alzkr.data

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

/*
 * «الحديث الشريف»: the hadiths of موسوعة الأحاديث النبوية (HadeethEnc.com), bundled at build time by
 * scripts/build_hadith.py, under the encyclopedia's own categories (its tree, titles and order).
 */

/** A category of the encyclopedia; [p] its parent (0 for the main ones). */
@Serializable
data class HadithCat(val id: Int, val t: String, val p: Int = 0)

/** A hadith as the lists show it: its short title, attribution, grade, own categories, and its detail file [k]. */
@Serializable
data class HadithItem(val id: Int, val t: String, val a: String = "", val g: String = "", val c: List<Int> = emptyList(), val k: Int = 0)

/** The rest of a hadith: the full text [h], its introduction [i], the explanation [e], the benefits [b], the word meanings [w], the references [r]. */
@Serializable
data class HadithDetail(
    val id: Int,
    val h: String = "",
    val i: String = "",
    val e: String = "",
    val b: List<String> = emptyList(),
    val w: List<List<String>> = emptyList(),
    val r: String = "",
)

@Serializable
private data class HadithIndexFile(val cats: List<HadithCat>, val items: List<HadithItem>)

class HadithBook internal constructor(allCats: List<HadithCat>, val items: List<HadithItem>) {
    val byId: Map<Int, HadithItem> = items.associateBy { it.id }
    private val catById: Map<Int, HadithCat> = allCats.associateBy { it.id }

    /** Every hadith of a category, its sub-categories' included, in the encyclopedia's order. */
    val inCat: Map<Int, List<Int>>

    /** The sub-categories of each category (0: the main ones) that hold hadiths, in the encyclopedia's order. */
    val children: Map<Int, List<HadithCat>>

    init {
        val acc = LinkedHashMap<Int, MutableList<Int>>()
        for (item in items) {
            val mine = LinkedHashSet<Int>()
            for (c in item.c) {
                var x = c
                var guard = 0
                while (x != 0 && guard++ < 16) {
                    val cat = catById[x] ?: break
                    mine += x
                    x = cat.p
                }
            }
            for (x in mine) acc.getOrPut(x) { mutableListOf() } += item.id
        }
        inCat = acc
        children = allCats.filter { (acc[it.id]?.size ?: 0) > 0 }.groupBy { it.p }
    }

    fun cat(id: Int): HadithCat? = catById[id]
    fun count(id: Int): Int = inCat[id]?.size ?: 0

    /** The category and its parents, the main one first. */
    fun path(id: Int): List<HadithCat> {
        val out = ArrayList<HadithCat>()
        var x = id
        var guard = 0
        while (x != 0 && guard++ < 16) {
            val cat = catById[x] ?: break
            out += cat
            x = cat.p
        }
        return out.asReversed()
    }

    /** The hadith's own chapter: the deepest of its categories (the first of them on a tie). */
    fun chapterOf(item: HadithItem): HadithCat? =
        item.c.filter { it in catById }.maxByOrNull { path(it).size }?.let { catById[it] }

    /** One hadith a day, the same all day, going through them all. */
    fun ofDay(day: LocalDate): HadithItem? {
        if (items.isEmpty()) return null
        val n = items.size
        val step = if (n % 7919 == 0) 1L else 7919L
        return items[Math.floorMod(day.toEpochDay() * step, n.toLong()).toInt()]
    }
}

object Hadith {
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    @Volatile private var book: HadithBook? = null
    @Volatile private var missing = false
    private val chunks = object : LinkedHashMap<Int, Map<Int, HadithDetail>>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Map<Int, HadithDetail>>?) = size > 4
    }

    fun peek(): HadithBook? = book

    /** The bundled hadiths; null when this build has none. */
    suspend fun load(context: Context): HadithBook? = book ?: if (missing) null else mutex.withLock {
        book ?: withContext(Dispatchers.IO) {
            runCatching {
                val text = context.applicationContext.assets.open("hadith/index.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
                val f = json.decodeFromString<HadithIndexFile>(text)
                HadithBook(f.cats, f.items).also { book = it }
            }.getOrElse { missing = true; null }
        }
    }

    fun peekDetail(item: HadithItem): HadithDetail? = synchronized(chunks) { chunks[item.k]?.get(item.id) }

    suspend fun detail(context: Context, item: HadithItem): HadithDetail? {
        peekDetail(item)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val text = context.applicationContext.assets.open("hadith/d/${item.k}.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
                val map = json.decodeFromString<List<HadithDetail>>(text).associateBy { it.id }
                synchronized(chunks) { chunks[item.k] = map }
                map[item.id]
            }.getOrNull()
        }
    }

    /** The text to copy or share: the hadith as the encyclopedia gives it, with its source. */
    fun shareText(item: HadithItem, d: HadithDetail?): String = buildString {
        append(d?.h?.ifBlank { null } ?: item.t)
        val src = listOf(item.a, item.g).filter { it.isNotBlank() }.joinToString(" · ")
        if (src.isNotBlank()) append("\n\n").append(src)
        append("\n\n").append(t("موسوعة الأحاديث النبوية")).append(" · HadeethEnc.com")
    }

    // «المحفوظة»: the hadiths the user saved, newest first
    private const val PREFS = "hadith"
    private const val KEY_SAVED = "saved"
    val saved = mutableStateListOf<Int>()
    @Volatile private var savedRead = false

    fun readSaved(context: Context) {
        if (savedRead) return
        savedRead = true
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_SAVED, "").orEmpty()
        saved.clear()
        saved.addAll(raw.split(',').mapNotNull { it.trim().toIntOrNull() }.distinct())
    }

    fun isSaved(id: Int) = id in saved

    fun toggleSaved(context: Context, id: Int) {
        readSaved(context)
        if (id in saved) saved.remove(id) else saved.add(0, id)
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_SAVED, saved.joinToString(",")).apply()
    }
}
