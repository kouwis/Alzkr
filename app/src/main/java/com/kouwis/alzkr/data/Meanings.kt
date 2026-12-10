package com.kouwis.alzkr.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Meanings of the uncommon words of each verse, from «السراج في بيان غريب القرآن» (محمد الخضيري):
 * word meanings, not tafsir (assets/data/meanings.json, built by scripts/build_meanings.py).
 */
object Meanings {
    @Volatile private var map: Map<String, List<Pair<String, String>>>? = null
    private val mutex = Mutex()

    fun peek() = map

    suspend fun load(context: Context): Map<String, List<Pair<String, String>>> = map ?: mutex.withLock {
        map ?: withContext(Dispatchers.IO) {
            runCatching {
                val text = context.applicationContext.assets.open("data/meanings.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
                val o = JSONObject(text)
                val m = HashMap<String, List<Pair<String, String>>>(o.length() * 2)
                o.keys().forEach { k ->
                    val arr = o.getJSONArray(k)
                    m[k] = List(arr.length()) { i -> arr.getJSONArray(i).let { it.getString(0) to it.getString(1) } }
                }
                m as Map<String, List<Pair<String, String>>>
            }.getOrDefault(emptyMap())
        }.also { map = it }
    }
}
