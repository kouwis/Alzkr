package com.kouwis.alzkr.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * «حجم خط المصحف»: four steps. Above «عادي» the pages reflow their own words larger (see ReflowPage),
 * and the verse-by-verse view grows too.
 */
object MushafSize {
    var level by androidx.compose.runtime.mutableIntStateOf(0)
        private set
    val labels get() = listOf(t("عادي"), t("كبير"), t("أكبر"), t("الأكبر"))
    private val verseFactor = floatArrayOf(1f, 1.15f, 1.3f, 1.5f)

    val verseScale get() = verseFactor[level.coerceIn(0, 3)]

    private fun sp(c: Context) = c.getSharedPreferences("display", Context.MODE_PRIVATE)
    /** «معاني الكلمات»: the meanings of the page's uncommon words under its text. */
    var meanings by androidx.compose.runtime.mutableStateOf(false)
        private set
    fun load(c: Context) { level = sp(c).getInt("mushafSize", 0).coerceIn(0, 3); meanings = sp(c).getBoolean("meanings2", false) }
    fun showMeanings(c: Context, on: Boolean) { sp(c).edit().putBoolean("meanings2", on).apply(); meanings = on }
    fun choose(c: Context, l: Int) { sp(c).edit().putInt("mushafSize", l).apply(); level = l.coerceIn(0, 3) }
}
