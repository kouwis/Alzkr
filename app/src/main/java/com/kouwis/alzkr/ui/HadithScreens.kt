package com.kouwis.alzkr.ui

import com.kouwis.alzkr.data.t
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kouwis.alzkr.data.AppFonts
import com.kouwis.alzkr.data.ArabicText
import com.kouwis.alzkr.data.ArabicText.num
import com.kouwis.alzkr.data.Hadith
import com.kouwis.alzkr.data.HadithBook
import com.kouwis.alzkr.data.HadithCat
import com.kouwis.alzkr.data.HadithItem
import java.time.LocalDate

/*
 * «الحديث الشريف»: the hadiths of موسوعة الأحاديث النبوية (HadeethEnc.com) under the encyclopedia's
 * own categories. Home → a main category → its sub-categories → their hadiths → the hadith with its
 * explanation; every page credits the encyclopedia.
 */

/** «حديث واحد», «حديثان», «٣ أحاديث», «١٢ حديثًا». */
private fun hadithCount(n: Int): String = when {
    n == 1 -> t("حديث واحد")
    n == 2 -> t("حديثان")
    n in 3..10 -> t("{0} أحاديث", num(n))
    else -> t("{0} حديثًا", num(n))
}

@Composable
private fun rememberBook(): Pair<HadithBook?, Boolean> {
    val context = LocalContext.current
    val state = produceState<Pair<HadithBook?, Boolean>>(Hadith.peek() to (Hadith.peek() != null)) {
        val b = Hadith.load(context)
        value = b to true
    }
    LaunchedEffect(Unit) { Hadith.readSaved(context) }
    return state.value
}

private val SOURCE get() = t("المصدر: موسوعة الأحاديث النبوية") + " · HadeethEnc.com"

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun HadithHomeScreen(nav: Nav, onSectionSwipe: (Int) -> Unit) {
    val c = LocalColors.current
    val view = LocalView.current
    val (book, ready) = rememberBook()

    // swipe the top part to change section: left → right goes back to الأذكار
    var sectionDrag by remember { mutableFloatStateOf(0f) }
    val swipeSection = Modifier.pointerInput(Unit) {
        detectHorizontalDragGestures(
            onDragEnd = {
                val limit = 70.dp.toPx()
                when {
                    sectionDrag < -limit -> { view.haptic(Haptic.Tick); onSectionSwipe(-1) }
                    sectionDrag > limit -> { view.haptic(Haptic.Tick); onSectionSwipe(1) }
                }
                sectionDrag = 0f
            },
            onDragCancel = { sectionDrag = 0f },
        ) { change, dx -> change.consume(); sectionDrag += if (com.kouwis.alzkr.data.I18n.lang.rtl) dx else -dx }
    }

    Column(
        Modifier.fillMaxSize().background(c.bg)
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility),
    ) {
        Row(Modifier.then(swipeSection).fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp).height(HomeHeaderHeight), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 6.dp)) {
                Text(t("الحديث الشريف"), color = c.text, fontSize = fixedSp(25f), fontFamily = AppFonts.title, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                Text(t("موسوعة الأحاديث النبوية"), color = c.muted, fontSize = fixedSp(11.5f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RoundIconButton(Ic.search, t("بحث"), { nav.go(Screen.HadithSearch) }, size = 40.dp)
                RoundIconButton(Ic.heart, t("المحفوظة"), { nav.go(Screen.HadithSaved) }, tint = c.heart, size = 40.dp)
                RoundIconButton(Ic.settings, t("الإعدادات"), { nav.go(Screen.Settings) }, size = 40.dp)
            }
        }
        if (book == null) {
            Box(Modifier.weight(1f).fillMaxWidth().then(swipeSection), contentAlignment = Alignment.Center) {
                if (!ready) CircularProgressIndicator(color = c.primary)
                else Text(t("الأحاديث غير متوفرة في هذه النسخة"), color = c.muted, fontSize = 15.sp, textAlign = TextAlign.Center)
            }
            return@Column
        }
        val today = remember { LocalDate.now() }
        val day = remember(book, today) { book.ofDay(today) }
        val roots = book.children[0].orEmpty()
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(top = 16.dp, bottom = SectionBarSpace)) {
            if (day != null) item {
                HadithDayCard(book, day, Modifier.then(swipeSection).padding(horizontal = 20.dp),
                    onOpen = { nav.go(Screen.Hadith(day.id)) },
                    onChapter = { nav.go(Screen.HadithCat(it.id)) })
            }
            item {
                Text(t("الأقسام"), color = c.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 10.dp))
            }
            item {
                CatList(book, roots, Modifier.padding(horizontal = 20.dp)) { nav.go(Screen.HadithCat(it.id)) }
            }
            item { SourceLine(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp)) }
        }
    }
}

/** «حديث اليوم»: the night-indigo card, with the hadith's chapter to open. */
@Composable
private fun HadithDayCard(book: HadithBook, item: HadithItem, modifier: Modifier, onOpen: () -> Unit, onChapter: (HadithCat) -> Unit) {
    val c = LocalColors.current
    val chapter = remember(item) { book.chapterOf(item) }
    val gold = Color(0xFFD4B47A)
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(heroBrush(c.dark))
            .springClick(label = t("حديث اليوم"), pressedScale = 0.98f, onClick = onOpen)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t("حديث اليوم"), color = Color(0xFFD9D2C0), fontSize = 13.sp, modifier = Modifier.weight(1f))
            if (chapter != null) {
                Row(
                    Modifier.clip(RoundedCornerShape(16.dp)).border(1.dp, gold, RoundedCornerShape(16.dp))
                        .springClick(label = t("باب {0}", chapter.t), pressedScale = 0.95f) { onChapter(chapter) }
                        .padding(start = 12.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(t("باب {0}", chapter.t), color = gold, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Icon(Ic.forward, null, tint = gold, modifier = Modifier.size(14.dp))
                }
            }
        }
        Text(item.t, color = Color.White, fontSize = 19.sp, lineHeight = 34.sp, fontFamily = AppFonts.naskhBold)
        val src = listOf(item.a, item.g).filter { it.isNotBlank() }.joinToString(" · ")
        if (src.isNotBlank()) Text(src, color = Color(0xFFE2C48F), fontSize = 12.5.sp)
    }
}

/** Categories in one card, each with its number of hadiths. */
@Composable
private fun CatList(book: HadithBook, cats: List<HadithCat>, modifier: Modifier, onPick: (HadithCat) -> Unit) {
    val c = LocalColors.current
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.card).border(1.dp, c.border, RoundedCornerShape(20.dp))) {
        cats.forEachIndexed { i, cat ->
            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 1.dp, color = c.chip)
            Row(
                Modifier.fillMaxWidth().springClick(label = cat.t, pressedScale = 0.98f) { onPick(cat) }
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(cat.t, color = c.text, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(num(book.count(cat.id)), color = c.muted, fontSize = 12.5.sp)
                Icon(Ic.forward, null, tint = c.muted, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun SourceLine(modifier: Modifier = Modifier) {
    val c = LocalColors.current
    Text(SOURCE, color = c.muted, fontSize = 11.5.sp, textAlign = TextAlign.Center, modifier = modifier.fillMaxWidth())
}

@Composable
private fun GradeChip(grade: String) {
    if (grade.isBlank()) return
    val c = LocalColors.current
    val bg = if (c.dark) Color(0xFF1E2E25) else Color(0xFFE7F1EA)
    val fg = if (c.dark) Color(0xFF8FCBA3) else Color(0xFF2E7D4F)
    Text(grade, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(bg).padding(horizontal = 10.dp, vertical = 3.dp))
}

/** A hadith in a list: its words, who reported it, its grade. */
@Composable
private fun HadithCard(item: HadithItem, onClick: () -> Unit) {
    val c = LocalColors.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).border(1.dp, c.border, RoundedCornerShape(18.dp))
            .springClick(label = item.t, pressedScale = 0.98f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(item.t, color = c.text, fontSize = 18.sp, lineHeight = 32.sp, fontFamily = AppFonts.naskhBold, maxLines = 6, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(item.a, color = c.muted, fontSize = 12.5.sp, maxLines = 2, modifier = Modifier.weight(1f))
            GradeChip(item.g)
        }
    }
}

@Composable
private fun HadithHeader(nav: Nav, title: String, sub: String, above: String = "", trailing: @Composable () -> Unit = {}) {
    val c = LocalColors.current
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RoundIconButton(Ic.back, t("رجوع"), { nav.back() })
        Column(Modifier.weight(1f)) {
            if (above.isNotBlank()) Text(above, color = c.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(title, color = c.text, fontSize = 22.sp, fontFamily = AppFonts.title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 30.sp)
            if (sub.isNotBlank()) Text(sub, color = c.muted, fontSize = 13.sp)
        }
        trailing()
    }
}

/** A category: its sub-categories when it has some (and «all its hadiths»), otherwise its hadiths. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun HadithCategoryScreen(nav: Nav, id: Int, all: Boolean) {
    val c = LocalColors.current
    val (book, _) = rememberBook()
    Column(
        Modifier.fillMaxSize().background(c.bg)
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility),
    ) {
        val cat = book?.cat(id)
        if (book == null || cat == null) {
            HadithHeader(nav, t("الحديث الشريف"), "")
            return@Column
        }
        val path = remember(book, id) { book.path(id) }
        val kids = book.children[id].orEmpty()
        HadithHeader(nav, cat.t, hadithCount(book.count(id)), above = path.dropLast(1).joinToString(" › ") { it.t })
        if (kids.isNotEmpty() && !all) {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.primarySoft)
                            .springClick(label = t("كل أحاديث {0}", cat.t), pressedScale = 0.98f) { nav.go(Screen.HadithCat(id, all = true)) }
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(t("كل أحاديث {0}", cat.t), color = c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Icon(Ic.forward, null, tint = c.muted, modifier = Modifier.size(16.dp))
                    }
                }
                item { CatList(book, kids, Modifier) { nav.go(Screen.HadithCat(it.id)) } }
                item { SourceLine(Modifier.padding(top = 6.dp)) }
            }
        } else {
            val ids = book.inCat[id].orEmpty()
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(ids, key = { it }) { hid ->
                    val item = book.byId[hid] ?: return@items
                    HadithCard(item) { nav.go(Screen.Hadith(hid, cat = id)) }
                }
                item { SourceLine(Modifier.padding(top = 8.dp)) }
            }
        }
    }
}

/** The hadith itself; opened from a category, the next and previous ones are a swipe away. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun HadithReaderScreen(nav: Nav, id: Int, cat: Int) {
    val c = LocalColors.current
    val context = LocalContext.current
    val (book, _) = rememberBook()
    Column(
        Modifier.fillMaxSize().background(c.bg)
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility),
    ) {
        if (book == null || book.byId[id] == null) {
            HadithHeader(nav, t("الحديث الشريف"), "")
            return@Column
        }
        val ids = remember(book, id, cat) { book.inCat[cat]?.takeIf { cat != 0 && id in it } ?: listOf(id) }
        val pager = rememberPagerState(initialPage = ids.indexOf(id).coerceAtLeast(0)) { ids.size }
        val current = book.byId[ids[pager.currentPage.coerceIn(0, ids.size - 1)]] ?: return@Column
        val title = book.cat(cat)?.t ?: book.chapterOf(current)?.t ?: t("الحديث الشريف")
        val saved = Hadith.isSaved(current.id)
        HadithHeader(nav, title, if (ids.size > 1) t("{0} من {1}", num(pager.currentPage + 1), num(ids.size)) else "") {
            RoundIconButton(if (saved) Ic.heart else Ic.heartOutline, if (saved) t("إزالة من المحفوظة") else t("حفظ"), {
                Hadith.toggleSaved(context, current.id)
            }, tint = c.heart, haptic = Haptic.Toggle)
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1, key = { ids[it] }) { i ->
            val item = book.byId[ids[i]]
            if (item != null) HadithPage(book, item)
        }
    }
}

@Composable
private fun HadithPage(book: HadithBook, item: HadithItem) {
    val c = LocalColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val d by produceState(Hadith.peekDetail(item), item.id) { value = Hadith.detail(context, item) }
    val path = remember(item) { book.chapterOf(item)?.let { ch -> book.path(ch.id).joinToString(" › ") { it.t } }.orEmpty() }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (path.isNotBlank()) Text(path, color = c.muted, fontSize = 12.5.sp, lineHeight = 20.sp)
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.card).border(1.dp, c.border, RoundedCornerShape(22.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val intro = d?.i.orEmpty()
            if (intro.isNotBlank()) Text(intro, color = c.muted, fontSize = 14.sp, lineHeight = 25.sp)
            Text(d?.h?.ifBlank { null } ?: item.t, color = c.text, fontSize = 21.sp, lineHeight = 38.sp, fontFamily = AppFonts.naskhBold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(item.a, color = c.muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                GradeChip(item.g)
            }
        }
        val saved = Hadith.isSaved(item.id)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionPill(Ic.copy, t("نسخ"), Modifier.weight(1f)) {
                clipboard.setText(AnnotatedString(Hadith.shareText(item, d)))
                Toast.makeText(context, t("تم النسخ"), Toast.LENGTH_SHORT).show()
            }
            ActionPill(Ic.share, t("مشاركة"), Modifier.weight(1f)) {
                val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, Hadith.shareText(item, d)) }
                context.startActivity(Intent.createChooser(send, t("مشاركة الحديث")))
            }
            ActionPill(if (saved) Ic.heart else Ic.heartOutline, if (saved) t("محفوظ") else t("حفظ"), Modifier.weight(1f), tint = c.heart) {
                Hadith.toggleSaved(context, item.id)
            }
        }
        val det = d
        if (det == null) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.primary) }
        } else {
            if (det.w.isNotEmpty()) HadithSection(t("معاني الكلمات")) {
                det.w.forEach { w ->
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = c.text)) { append(w.getOrElse(0) { "" }) }
                            val m = w.getOrElse(1) { "" }
                            if (m.isNotBlank()) { append(": "); append(m) }
                        },
                        color = c.text, fontSize = 14.5.sp, lineHeight = 26.sp,
                    )
                }
            }
            if (det.e.isNotBlank()) HadithSection(t("الشرح")) {
                Text(det.e, color = c.text, fontSize = 15.sp, lineHeight = 28.sp)
            }
            if (det.b.isNotEmpty()) HadithSection(t("من فوائد الحديث")) {
                det.b.forEach { b ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.padding(top = 11.dp).size(6.dp).clip(CircleShape).background(c.gold))
                        Text(b, color = c.text, fontSize = 14.5.sp, lineHeight = 26.sp, modifier = Modifier.weight(1f))
                    }
                }
            }
            if (det.r.isNotBlank()) HadithSection(t("المراجع")) {
                Text(det.r, color = c.muted, fontSize = 13.sp, lineHeight = 23.sp)
            }
        }
        SourceLine(Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun HadithSection(title: String, content: @Composable () -> Unit) {
    val c = LocalColors.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.card).border(1.dp, c.border, RoundedCornerShape(22.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
private fun ActionPill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier, tint: Color = LocalColors.current.primary, onClick: () -> Unit) {
    val c = LocalColors.current
    Row(
        modifier.height(42.dp).clip(RoundedCornerShape(21.dp)).background(c.card).border(1.dp, c.border, RoundedCornerShape(21.dp))
            .springClick(label = label, pressedScale = 0.95f, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(17.dp))
        Spacer(Modifier.size(6.dp))
        Text(label, color = c.text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Search the hadiths' words and the categories' names. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun HadithSearchScreen(nav: Nav) {
    val c = LocalColors.current
    val (book, _) = rememberBook()
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val index = remember(book) { book?.items?.map { it to ArabicText.normalize("${it.t} ${it.a}") }.orEmpty() }
    val catIndex = remember(book) { book?.children?.values?.flatten()?.map { it to ArabicText.normalize(it.t) }.orEmpty() }
    val tokens = remember(query) { searchTokens(ArabicText.normalize(query)) }
    fun matches(text: String) = tokens.isNotEmpty() && tokens.all { alts -> alts.any { text.contains(it) } }
    val catHits = remember(tokens, catIndex) { if (tokens.isEmpty()) emptyList() else catIndex.filter { matches(it.second) }.map { it.first }.take(12) }
    val hits = remember(tokens, index) { if (tokens.isEmpty()) emptyList() else index.filter { matches(it.second) }.map { it.first }.take(120) }

    Column(
        Modifier.fillMaxSize().background(c.bg)
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility).imePadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RoundIconButton(Ic.back, t("رجوع"), { nav.back() })
            Row(
                Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(24.dp)).background(c.card)
                    .border(1.5.dp, c.primary, RoundedCornerShape(24.dp)).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Ic.search, null, tint = c.muted, modifier = Modifier.size(18.dp))
                BasicTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    textStyle = TextStyle(color = c.text, fontSize = 16.sp),
                    cursorBrush = SolidColor(c.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    decorationBox = { inner ->
                        if (query.isEmpty()) Text(t("ابحث في الأحاديث والأبواب"), color = c.muted, fontSize = 16.sp)
                        inner()
                    },
                )
                if (query.isNotEmpty()) Icon(Ic.close, t("مسح"), tint = c.muted, modifier = Modifier.size(18.dp).clickable { query = "" })
            }
        }
        when {
            book == null -> Spacer(Modifier.weight(1f))
            tokens.isEmpty() -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text(t("اكتب ما تبحث عنه، مثل «الصبر» أو «الجار» أو «الصدقة»"), color = c.muted, fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 26.sp)
            }
            hits.isEmpty() && catHits.isEmpty() -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text(t("لا يوجد حديث فيه «{0}»", query), color = c.muted, fontSize = 15.sp, textAlign = TextAlign.Center)
            }
            else -> LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                val b = book
                if (catHits.isNotEmpty() && b != null) {
                    item { Text(t("الأبواب"), color = c.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                    item { CatList(b, catHits, Modifier) { nav.go(Screen.HadithCat(it.id)) } }
                }
                if (hits.isNotEmpty()) item {
                    Text(t("الأحاديث · {0}", num(hits.size)), color = c.muted, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                }
                items(hits, key = { it.id }) { item -> HadithCard(item) { nav.go(Screen.Hadith(item.id)) } }
            }
        }
    }
}

/** «الأحاديث المحفوظة»: newest first; swipe one aside to remove it. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun HadithSavedScreen(nav: Nav) {
    val c = LocalColors.current
    val context = LocalContext.current
    val (book, _) = rememberBook()
    val ids = Hadith.saved.toList().filter { book?.byId?.containsKey(it) == true }
    Column(
        Modifier.fillMaxSize().background(c.bg)
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility),
    ) {
        HadithHeader(nav, t("الأحاديث المحفوظة"), if (ids.isEmpty()) "" else hadithCount(ids.size))
        if (book == null) return@Column
        if (ids.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 32.dp), contentAlignment = Alignment.Center) {
                Text(t("لم تحفظ أي حديث بعد. اضغط «حفظ» في صفحة الحديث ليظهر هنا"), color = c.muted, fontSize = 15.sp, lineHeight = 26.sp, textAlign = TextAlign.Center)
            }
            return@Column
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(ids, key = { it }) { hid ->
                val item = book.byId[hid] ?: return@items
                SwipeToDelete(onDelete = { Hadith.toggleSaved(context, hid) }) {
                    HadithCard(item) { nav.go(Screen.Hadith(hid)) }
                }
            }
        }
    }
}
