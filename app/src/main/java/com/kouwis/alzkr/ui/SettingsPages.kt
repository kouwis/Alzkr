package com.kouwis.alzkr.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kouwis.alzkr.data.AppFonts
import com.kouwis.alzkr.data.AppPrefs
import com.kouwis.alzkr.data.ArabicText.num
import com.kouwis.alzkr.data.Hijri
import com.kouwis.alzkr.data.Prefs
import com.kouwis.alzkr.data.t
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsPage(title: String, nav: Nav, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    val c = LocalColors.current
    Column(
        Modifier.fillMaxSize().background(c.bg)
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility),
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.align(Alignment.CenterStart)) { RoundIconButton(Ic.back, t("رجوع"), { nav.back() }) }
            Text(title, color = c.text, fontSize = 22.sp, fontFamily = AppFonts.title, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** «التاريخ»: move the Hijri date a day or two (to match the local sighting), and choose how each date is written. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DateSettingsScreen(prefs: AppPrefs, store: Prefs, nav: Nav) = AdhkarTheme {
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    val day = remember(prefs.hijriOffset) { Hijri.of(today) }
    var pick by remember { mutableStateOf<String?>(null) }
    SettingsPage(t("التاريخ"), nav) {
        item {
            Group {
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(t("تعديل التاريخ الهجري"), color = c.text, fontSize = 17.sp, modifier = Modifier.weight(1f))
                    Step("−", prefs.hijriOffset > -2) { scope.launch { store.setHijriOffset(prefs.hijriOffset - 1) } }
                    Text(
                        (if (prefs.hijriOffset > 0) "+" else "") + num(prefs.hijriOffset), color = c.text, fontSize = 18.sp,
                        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(52.dp),
                    )
                    Step("+", prefs.hijriOffset < 2) { scope.launch { store.setHijriOffset(prefs.hijriOffset + 1) } }
                }
                Line()
                Text(
                    Hijri.hijriText(day, 0), color = c.goldText, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 14.dp),
                )
            }
        }
        item {
            Text(
                t("التقويم على حساب أم القرى، ويبدأ اليوم الهجري من المغرب. إن خالف رؤية الهلال في بلدك فقدّمه أو أخّره يومًا."),
                color = c.muted, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
        item {
            Group {
                ValueRow(t("تنسيق التاريخ الهجري"), Hijri.hijriText(day, prefs.hijriFormat)) { pick = "h" }
                Line()
                ValueRow(t("تنسيق التاريخ الميلادي"), Hijri.gregorianText(today, prefs.gregFormat)) { pick = "g" }
            }
        }
    }
    when (pick) {
        "h" -> Choice(t("تنسيق التاريخ الهجري"), (0..3).map { Hijri.hijriText(day, it) to "" }, prefs.hijriFormat,
            { i -> scope.launch { store.setDateFormats(i, prefs.gregFormat) } }) { pick = null }
        "g" -> Choice(t("تنسيق التاريخ الميلادي"), (0..3).map { Hijri.gregorianText(today, it) to "" }, prefs.gregFormat,
            { i -> scope.launch { store.setDateFormats(prefs.hijriFormat, i) } }) { pick = null }
    }
}

/** «المصحف»: the page background, shown as a word of the mushaf on each colour. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MushafSettingsScreen(prefs: AppPrefs, store: Prefs, nav: Nav) = AdhkarTheme {
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    fun choose(id: String) = scope.launch { store.setMushafBg(id) }
    SettingsPage(t("المصحف"), nav) {
        item { Header(t("الورد اليومي")) }
        item {
            Group {
                Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t("عدد صفحات الورد"), color = c.text, fontSize = 17.sp)
                        Text(t("قرأت اليوم {0} من {1}", num(prefs.wardDone.coerceAtMost(prefs.wardTarget)), num(prefs.wardTarget)), color = c.muted, fontSize = 12.sp)
                    }
                    Step("−", prefs.wardTarget > 1) { scope.launch { store.setWardTarget(prefs.wardTarget - 1) } }
                    Text(num(prefs.wardTarget), color = c.text, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.width(52.dp))
                    Step("+", prefs.wardTarget < 60) { scope.launch { store.setWardTarget(prefs.wardTarget + 1) } }
                }
                Line()
                Row(
                    Modifier.fillMaxWidth().springClick(label = t("إعادة ورد اليوم"), pressedScale = 0.98f) {
                        scope.launch { store.resetWard() }
                    }.padding(vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(t("إعادة ورد اليوم"), color = c.goldText, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Icon(Ic.refresh, null, tint = c.goldText, modifier = Modifier.size(20.dp))
                }
                Line()
            }
        }
        item { Header(t("حجم خط المصحف")) }
        item {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            Group {
                Segmented(com.kouwis.alzkr.data.MushafSize.labels, com.kouwis.alzkr.data.MushafSize.level,
                    { com.kouwis.alzkr.data.MushafSize.choose(ctx, it) }, Modifier.fillMaxWidth().padding(vertical = 12.dp))
                Text(
                    t("«عادي» يعرض الصفحة كالمصحف المطبوع. وما فوقه يكبّر الخط في الصفحات وفي عرض الآيات، فتنساب كلمات الصفحة نفسها في أسطر أكثر وتمرّرها."),
                    color = c.muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(bottom = 12.dp),
                )
            }
        }
        item { Header(t("التلاوة")) }
        item {
            Group {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).springClick(role = Role.Button, label = t("التلاوات المحمّلة")) { nav.go(Screen.Recitations) }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t("التلاوات المحمّلة"), color = c.text, fontSize = 17.sp)
                        Text(t("للاستماع بدون إنترنت، وحذفها"), color = c.muted, fontSize = 12.sp)
                    }
                    Icon(Ic.forward, null, tint = c.muted, modifier = Modifier.size(18.dp))
                }
            }
        }
        item { Header(t("التسميع")) }
        item {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            var ask by remember { mutableStateOf(false) }
            Group {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).springClick(role = Role.Button, label = t("حذف جميع التسميع")) { ask = true }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t("حذف جميع التسميع"), color = c.heart, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(t("يمسح كل ما سمّعته لتبدأ من جديد"), color = c.muted, fontSize = 12.sp)
                    }
                    Icon(Ic.trash, null, tint = c.heart, modifier = Modifier.size(20.dp))
                }
            }
            if (ask) androidx.compose.material3.AlertDialog(
                onDismissRequest = { ask = false },
                containerColor = c.card,
                title = { Text(t("حذف جميع التسميع؟"), color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
                text = { Text(t("تعود كل الصفحات باهتة لتسمّعها من الأول."), color = c.muted, fontSize = 14.sp) },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { com.kouwis.alzkr.data.Tasmee.clearAll(ctx); ask = false }) { Text(t("حذف"), color = c.heart, fontWeight = FontWeight.Bold) } },
                dismissButton = { androidx.compose.material3.TextButton(onClick = { ask = false }) { Text(t("إلغاء"), color = c.text) } },
            )
        }
        item { Header(t("الخاتمة")) }
        item {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            var ask by remember { mutableStateOf(false) }
            Group {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).springClick(role = Role.Button, label = t("ابدأ خاتمة جديدة")) { ask = true }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t("ابدأ خاتمة جديدة"), color = c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        val kp = com.kouwis.alzkr.data.Khatma.page
                        Text(if (kp in 1..604) t("الخاتمة الآن عند صفحة {0}", num(kp)) else t("لم تبدأ الخاتمة بعد"), color = c.muted, fontSize = 12.sp)
                    }
                    Icon(Ic.refresh, null, tint = c.primary, modifier = Modifier.size(20.dp))
                }
            }
            if (ask) androidx.compose.material3.AlertDialog(
                onDismissRequest = { ask = false },
                containerColor = c.card,
                title = { Text(t("ابدأ خاتمة جديدة؟"), color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
                text = { Text(t("تعود الخاتمة إلى أولها، وتبدأ من الفاتحة عند فتحها."), color = c.muted, fontSize = 14.sp) },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { com.kouwis.alzkr.data.Khatma.restart(ctx); ask = false }) { Text(t("ابدأ"), color = c.primary, fontWeight = FontWeight.Bold) } },
                dismissButton = { androidx.compose.material3.TextButton(onClick = { ask = false }) { Text(t("إلغاء"), color = c.text) } },
            )
        }
        item { Header(t("لون خلفية الصفحة")) }
        item {
            Group {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).springClick(label = t("حسب وضع الهاتف"), pressedScale = 0.98f) { choose("") }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t("حسب وضع الهاتف"), color = c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text(t("أبيض في الوضع الفاتح، وداكن في الوضع الليلي"), color = c.muted, fontSize = 12.sp)
                    }
                    Radio(prefs.mushafBg.isEmpty())
                }
            }
        }
        items(MushafBgs.chunked(2).size) { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MushafBgs.chunked(2)[row].forEach { b ->
                    val on = prefs.mushafBg == b.id
                    val edge by animateColorAsState(if (on) c.gold else b.accent.copy(alpha = 0.35f), label = "edge")
                    val w by animateDpAsState(if (on) 3.dp else 1.dp, label = "w")
                    Box(
                        Modifier.weight(1f).aspectRatio(1.7f).clip(RoundedCornerShape(22.dp)).background(b.paper)
                            .border(w, edge, RoundedCornerShape(22.dp))
                            .springClick(label = t("لون خلفية الصفحة"), pressedScale = 0.95f) { choose(b.id) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("الرَّحْمَٰنُ", color = b.ink, fontSize = 26.sp, fontFamily = AppFonts.naskhBold)
                            Box(Modifier.size(26.dp).border(2.dp, b.accent, CircleShape), contentAlignment = Alignment.Center) {
                                Text(num(1), color = b.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (on) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(22.dp).clip(CircleShape).background(c.gold), contentAlignment = Alignment.Center) {
                            Icon(Ic.check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Radio(on: Boolean) {
    val c = LocalColors.current
    val edge by animateColorAsState(if (on) c.gold else c.muted, label = "radio")
    val dot by animateDpAsState(if (on) 12.dp else 0.dp, label = "dot")
    Box(Modifier.size(24.dp).border(2.dp, edge, CircleShape), contentAlignment = Alignment.Center) {
        Box(Modifier.size(dot).clip(CircleShape).background(c.gold))
    }
}
