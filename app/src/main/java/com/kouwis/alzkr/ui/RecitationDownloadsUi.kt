package com.kouwis.alzkr.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kouwis.alzkr.audio.DownloadJob
import com.kouwis.alzkr.audio.QuranAudio
import com.kouwis.alzkr.audio.RecitationDownloads
import com.kouwis.alzkr.audio.Reciter
import com.kouwis.alzkr.data.ArabicText.num
import com.kouwis.alzkr.data.QuranData
import com.kouwis.alzkr.data.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val DlGold = Color(0xFFD4B47A)
private val DlDark = Color(0xFF1A1508)
private val DlGreen = Color(0xFF2E7D4F)

/** «تحميل للاستماع بدون إنترنت» in «الاستماع»: what of this reciter is kept already. */
@Composable
fun DownloadRow(q: QuranData, reciter: Reciter, onClick: () -> Unit) {
    val c = LocalColors.current
    val ctx = LocalContext.current
    val changes by RecitationDownloads.changes.collectAsState()
    val running by RecitationDownloads.progress.collectAsState()
    var note by remember(reciter.id) { mutableStateOf("") }
    LaunchedEffect(reciter.id, changes) {
        note = withContext(Dispatchers.IO) { keptNote(ctx, q, reciter) }
    }
    val p = running?.takeIf { it.reciterId == reciter.id && !it.finished }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.card)
            .springClick(label = t("تحميل للاستماع بدون إنترنت"), pressedScale = 0.99f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Ic.download, null, tint = c.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(t("تحميل للاستماع بدون إنترنت"), color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(
                if (p != null) t("جارٍ تحميل {0} · {1}٪", p.label, num((p.fraction * 100).toInt())) else note,
                color = c.muted, fontSize = 11.sp, maxLines = 1,
            )
        }
        Icon(Ic.forward, null, tint = c.muted, modifier = Modifier.size(16.dp))
    }
}

/** «محمّل منه: البقرة · الجزء ٣٠», or how much of the Quran, or nothing yet */
private fun keptNote(ctx: android.content.Context, q: QuranData, r: Reciter): String {
    val all = RecitationDownloads.all().filter { com.kouwis.alzkr.audio.Reciters.has(r, it.first) }
    val kept = RecitationDownloads.keptOf(ctx, r, all)
    if (kept == 0) return t("لم يُحمّل منه شيء بعد")
    if (kept >= all.size) return t("محمّل منه: القرآن كاملًا")
    val parts = ArrayList<String>()
    for (j in 1..30) {
        val v = RecitationDownloads.juz(q, j)
        if (RecitationDownloads.keptOf(ctx, r, v) == v.size) parts += t("الجزء {0}", num(j))
        if (parts.size >= 2) break
    }
    if (parts.size < 2) for (n in 1..114) {
        val v = RecitationDownloads.surah(n)
        if (v.size >= 10 && RecitationDownloads.keptOf(ctx, r, v) == v.size) parts += q.surahName(n)
        if (parts.size >= 2) break
    }
    return if (parts.isNotEmpty()) t("محمّل منه: {0}", parts.joinToString(" · "))
    else t("محمّل منه {0}٪ من القرآن", num((kept * 100 / all.size).coerceAtLeast(1)))
}

private enum class DlScope { Page, Juz, Surah, All }

/**
 * «تحميل التلاوة»: the page on screen, its juz, its surah or the whole Quran, in the chosen reciter's
 * voice, kept to listen with no internet. Each choice shows about how big it is and how much is kept.
 */
@Composable
fun DownloadSheet(q: QuranData, page: Int, onReciter: () -> Unit, onDismiss: () -> Unit) {
    val c = LocalColors.current
    val ctx = LocalContext.current
    QuranAudio.reciter.collectAsState().value
    val reciter = QuranAudio.current(ctx)
    val running by RecitationDownloads.progress.collectAsState()
    val changes by RecitationDownloads.changes.collectAsState()
    val juz = q.juzOfPage(page)
    val surah = q.surahOfPage(page)
    val scopes = remember(page) {
        listOf(
            Triple(DlScope.Page, t("الصفحة {0}", num(page)), RecitationDownloads.page(q, page)),
            Triple(DlScope.Juz, t("الجزء {0}", num(juz)), RecitationDownloads.juz(q, juz)),
            Triple(DlScope.Surah, t("سورة {0}", q.surahName(surah)), RecitationDownloads.surah(surah)),
            Triple(DlScope.All, t("القرآن كاملًا"), RecitationDownloads.all()),
        )
    }
    var pick by remember { mutableStateOf(DlScope.Juz) }
    // how much of each is kept already (counted away from the screen)
    var kept by remember { mutableStateOf<Map<DlScope, Int>>(emptyMap()) }
    // what this reciter has of each (only Mustafa Ismail's recordings are partial)
    val avail = remember(reciter.id, page) { scopes.associate { (k, _, v) -> k to v.filter { com.kouwis.alzkr.audio.Reciters.has(reciter, it.first) } } }
    LaunchedEffect(reciter.id, changes, running?.done) {
        kept = withContext(Dispatchers.IO) { scopes.associate { (k, _, _) -> k to RecitationDownloads.keptOf(ctx, reciter, avail[k].orEmpty()) } }
    }
    val free = remember { runCatching { ctx.filesDir.usableSpace }.getOrDefault(0L) }
    val full = RecitationDownloads.fullMb(reciter)

    SafeDialog(onDismiss) {
        Column(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(t("تحميل التلاوة"), color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(t("تُسمع بعد ذلك بدون إنترنت"), color = c.muted, fontSize = 12.sp)
        }
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.card)
                    .springClick(label = t("القارئ"), pressedScale = 0.99f, onClick = onReciter)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(reciter.name, color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    val cov = com.kouwis.alzkr.audio.Reciters.coverage(reciter)
                    Text(if (cov.isEmpty()) reciter.style else "${reciter.style} · $cov", color = c.muted, fontSize = 11.sp)
                }
                Text(t("تغيير"), color = c.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.card).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(t("ماذا تحمّل؟"), color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                for ((k, label, _) in scopes) {
                    val verses = avail[k].orEmpty()
                    val on = k == pick
                    val have = kept[k] ?: 0
                    val whole = verses.isNotEmpty() && have >= verses.size
                    val size = if (verses.isEmpty()) t("غير متوفرة بصوت هذا القارئ") else RecitationDownloads.sizeLabel(full * RecitationDownloads.share(q, verses))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (on) c.primarySoft else Color.Transparent)
                            .springClick(label = label, pressedScale = 0.99f) { pick = k }.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(18.dp).clip(CircleShape).border(2.dp, if (on) c.primary else c.muted, CircleShape), contentAlignment = Alignment.Center) {
                            if (on) Box(Modifier.size(9.dp).clip(CircleShape).background(c.primary))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(label, color = c.text, fontSize = 14.5.sp, maxLines = 1)
                            val part = if (!whole && have > 0) "  ·  " + t("محمّل {0}٪", num((have * 100 / verses.size).coerceAtLeast(1))) else ""
                            Text(size + part, color = c.muted, fontSize = 11.5.sp, maxLines = 1)
                        }
                        if (whole) Box(Modifier.size(22.dp).clip(CircleShape).background(DlGreen.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                            Icon(Ic.check, null, tint = DlGreen, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
            val p = running
            if (p != null) Progress(p)
        }
        val p = running
        val active = p != null && !p.finished
        if (!active) {
            val chosen = scopes.first { it.first == pick }
            val verses = avail[pick].orEmpty()
            val done = (kept[pick] ?: 0) >= verses.size
            Text(
                t("يكمل التحميل في الخلفية، ويظهر في الإشعارات"), color = c.muted, fontSize = 11.5.sp,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            Text(
                if (done) t("محمّل بالكامل") else t("تحميل"),
                color = if (done) c.muted else DlDark, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(if (done) c.chip else DlGold)
                    .springClick(label = t("تحميل")) {
                        if (done) return@springClick
                        RecitationDownloads.dismiss()
                        RecitationDownloads.start(ctx, DownloadJob(reciter.id, chosen.second, verses))
                    }
                    .padding(vertical = 12.dp),
            )
            Text(
                t("المساحة المتاحة: {0}", RecitationDownloads.mbLabel(free)), color = c.muted, fontSize = 11.5.sp,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            )
        } else {
            Text(
                t("إغلاق (يكمل في الخلفية)"), color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.padding(12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.chip)
                    .springClick(label = t("إغلاق")) { onDismiss() }.padding(vertical = 12.dp),
            )
        }
    }
}

/** the download going on (or just done): how far, and pause / go on / cancel */
@Composable
private fun Progress(p: com.kouwis.alzkr.audio.DownloadProgress) {
    val c = LocalColors.current
    val ctx = LocalContext.current
    val r = com.kouwis.alzkr.audio.Reciters.byId(p.reciterId)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.card).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    p.finished -> t("اكتمل تحميل {0}", p.label)
                    p.paused -> t("متوقف: {0}", p.label)
                    p.waiting -> t("في انتظار الإنترنت: {0}", p.label)
                    else -> t("جارٍ تحميل {0}", p.label)
                },
                color = c.text, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f),
            )
            Text(t("{0}٪", num((p.fraction * 100).toInt())), color = if (p.finished) DlGreen else c.primary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.primarySoft)) {
            Box(Modifier.fillMaxWidth(p.fraction.coerceIn(0f, 1f)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(if (p.finished) DlGreen else c.primary))
        }
        Text(
            if (p.finished && p.failed > 0) t("تعذّر تحميل {0} آية، أعد التحميل لإكمالها", num(p.failed))
            else if (p.finished && p.missing > 0) t("{0} آية غير متوفرة بصوت هذا القارئ", num(p.missing))
            else t("{0} من {1} آية · {2}", num(p.done), num(p.total), "${r.name} · ${r.style}"),
            color = c.muted, fontSize = 11.5.sp, maxLines = 2,
        )
        if (!p.finished) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val label = if (p.paused) t("متابعة") else t("إيقاف مؤقت")
            Text(
                label, color = c.text, fontSize = 12.5.sp, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).border(1.dp, c.border, RoundedCornerShape(12.dp))
                    .springClick(role = Role.Button, label = label) { if (p.paused) RecitationDownloads.resume(ctx) else RecitationDownloads.pause(ctx) }
                    .padding(vertical = 7.dp),
            )
            Text(
                t("إلغاء"), color = c.heart, fontSize = 12.5.sp, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).border(1.dp, c.border, RoundedCornerShape(12.dp))
                    .springClick(role = Role.Button, label = t("إلغاء")) { RecitationDownloads.cancel(ctx) }
                    .padding(vertical = 7.dp),
            )
        }
    }
}

/** «التلاوات المحمّلة»: each reciter's kept recordings, their size, and deleting them. */
@Composable
fun RecitationsScreen(nav: Nav) = AdhkarTheme {
    val c = LocalColors.current
    val ctx = LocalContext.current
    val changes by RecitationDownloads.changes.collectAsState()
    var list by remember { mutableStateOf<List<Triple<Reciter, Long, Int>>?>(null) }
    LaunchedEffect(changes) { list = withContext(Dispatchers.IO) { RecitationDownloads.kept(ctx) } }
    var ask by remember { mutableStateOf<Reciter?>(null) }
    var askAll by remember { mutableStateOf(false) }
    val total = RecitationDownloads.all().size
    SettingsPage(t("التلاوات المحمّلة"), nav) {
        val l = list
        item {
            Text(
                if (l == null) "" else t("المساحة المستخدمة: {0}", RecitationDownloads.mbLabel(l.sumOf { it.second })),
                color = c.muted, fontSize = 13.sp,
            )
        }
        if (l != null && l.isEmpty()) item {
            Text(
                t("لا توجد تلاوات محمّلة. حمّلها من «الاستماع» في المصحف، ثم «تحميل للاستماع بدون إنترنت»."),
                color = c.muted, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(vertical = 20.dp),
            )
        }
        if (!l.isNullOrEmpty()) item {
            Group {
                l.forEachIndexed { i, (r, bytes, count) ->
                    val frac = (count.toFloat() / total).coerceIn(0f, 1f)
                    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(r.name, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(
                                    "${r.style} · " + if (count >= total) t("القرآن كاملًا") else t("{0} من {1} آية", num(count), num(total)),
                                    color = c.muted, fontSize = 11.5.sp, maxLines = 1,
                                )
                            }
                            Text(RecitationDownloads.mbLabel(bytes), color = c.text, fontSize = 12.5.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(c.primarySoft)) {
                                Box(Modifier.fillMaxWidth(frac.coerceAtLeast(0.01f)).height(5.dp).clip(RoundedCornerShape(3.dp)).background(if (count >= total) DlGreen else c.primary))
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                t("حذف"), color = c.heart, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).springClick(role = Role.Button, label = t("حذف")) { ask = r }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (i < l.lastIndex) Line()
                }
            }
        }
        if (!l.isNullOrEmpty()) item {
            Text(
                t("حذف كل التلاوات المحمّلة"), color = c.heart, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, c.border, RoundedCornerShape(16.dp))
                    .springClick(role = Role.Button, label = t("حذف كل التلاوات المحمّلة")) { askAll = true }
                    .padding(vertical = 13.dp),
            )
        }
    }
    ask?.let { r ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { ask = null },
            containerColor = c.card,
            title = { Text(t("حذف تلاوة {0}؟", r.name), color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
            text = { Text(t("تُحذف من الهاتف، وتحتاج الإنترنت لسماعها مرة أخرى."), color = c.muted, fontSize = 14.sp) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { RecitationDownloads.delete(ctx, r); ask = null }) { Text(t("حذف"), color = c.heart, fontWeight = FontWeight.Bold) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { ask = null }) { Text(t("إلغاء"), color = c.text) } },
        )
    }
    if (askAll) androidx.compose.material3.AlertDialog(
        onDismissRequest = { askAll = false },
        containerColor = c.card,
        title = { Text(t("حذف كل التلاوات المحمّلة؟"), color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
        text = { Text(t("تُحذف من الهاتف، وتحتاج الإنترنت لسماعها مرة أخرى."), color = c.muted, fontSize = 14.sp) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { RecitationDownloads.deleteAll(ctx); askAll = false }) { Text(t("حذف"), color = c.heart, fontWeight = FontWeight.Bold) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { askAll = false }) { Text(t("إلغاء"), color = c.text) } },
    )
}
