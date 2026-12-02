package com.kouwis.alzkr.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kouwis.alzkr.data.AppFonts
import com.kouwis.alzkr.data.AppPrefs
import com.kouwis.alzkr.data.ArabicText.num
import com.kouwis.alzkr.data.Hijri
import com.kouwis.alzkr.data.I18n
import com.kouwis.alzkr.data.Prayer
import com.kouwis.alzkr.data.PrayerTimes
import com.kouwis.alzkr.data.Prefs
import com.kouwis.alzkr.data.QuranData
import com.kouwis.alzkr.data.t
import kotlinx.coroutines.delay
import java.time.LocalDateTime

/**
 * «الرئيسية»: the day at a glance. The greeting and the date, the next prayer on a sky of its
 * time (the day's times folded under it), what fits this moment («حان وقتها»), carrying on with
 * the mushaf, and the tools a tap away.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun MainHomeScreen(q: QuranData, prefs: AppPrefs, store: Prefs, nav: Nav, onSectionSwipe: (Int) -> Unit) {
    val c = LocalColors.current
    val view = LocalView.current

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { delay(1_000 - System.currentTimeMillis() % 1_000); now = LocalDateTime.now() } }

    val hasPlace = prefs.lat != null && prefs.lng != null
    val lat = prefs.lat ?: CAIRO_LAT
    val lng = prefs.lng ?: CAIRO_LNG
    val place = when {
        !hasPlace -> t("القاهرة")
        prefs.place.isNotBlank() -> prefs.place
        else -> t("موقعك")
    }
    val today = now.toLocalDate()
    val times = remember(today, lat, lng, prefs.prayer) { PrayerTimes.forDay(today, lat, lng, prefs.prayer) }
    val tomorrowTimes = remember(today, lat, lng, prefs.prayer) { PrayerTimes.forDay(today.plusDays(1), lat, lng, prefs.prayer) }
    val (current, next) = PrayerTimes.current(times, now)
    val minuteNow = now.hour * 60 + now.minute
    val secondNow = minuteNow * 60 + now.second
    val showTomorrow = Prayer.entries.none { times.getValue(it) > minuteNow } &&
        minuteNow >= times.getValue(Prayer.Isha) + (prefs.prayer.iqama[Prayer.Isha]?.takeIf { it > 0 } ?: 0)
    val shown = if (showTomorrow) tomorrowTimes else times
    val untilNext = if (showTomorrow) tomorrowTimes.getValue(Prayer.Fajr) * 60 + 86_400 - secondNow else times.getValue(next) * 60 - secondNow
    val iqamaAt = prefs.prayer.iqama[current]?.takeIf { it > 0 }?.let { times.getValue(current) + it }
    val untilIqama = iqamaAt?.let { at -> (at * 60 - secondNow).takeIf { it > 0 && secondNow >= times.getValue(current) * 60 } }
    val hijri = remember(today, prefs.hijriOffset) { Hijri.of(today, false) }
    val suggestions = suggestionsNow(q, prefs, nav, today, minuteNow, times)

    // swipe the top to the next section (right to left in Arabic): القرآن
    var drag by remember { mutableFloatStateOf(0f) }
    val swipe = Modifier.pointerInput(Unit) {
        detectHorizontalDragGestures(
            onDragEnd = {
                if (drag > 70.dp.toPx()) { view.haptic(Haptic.Tick); onSectionSwipe(1) }
                drag = 0f
            },
            onDragCancel = { drag = 0f },
        ) { change, dx -> change.consume(); drag += if (I18n.lang.rtl) dx else -dx }
    }

    Column(
        Modifier.fillMaxSize().background(c.bg)
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility),
    ) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, bottom = SectionBarSpace + 8.dp)) {
            item {
                Column(Modifier.then(swipe), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // the name, between the qibla and the settings
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        RoundIconButton(AdhkarIc.qibla, t("القبلة"), { nav.go(Screen.Qibla) }, tint = c.primary)
                        Text(
                            "الذِّكر", color = c.text, fontSize = 30.sp, fontFamily = AppFonts.naskhBold, lineHeight = 44.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1f),
                        )
                        RoundIconButton(Ic.settings, t("الإعدادات"), { nav.go(Screen.Settings) })
                    }
                    // greeting and date, the place beside them
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(t("السلام عليكم"), color = c.text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "${hijri.weekday} ${Hijri.gregorianText(today)} · ${Hijri.hijriText(hijri)}",
                                color = c.muted, fontSize = 13.sp, maxLines = 2,
                            )
                        }
                        Row(
                            Modifier.padding(start = 10.dp).clip(RoundedCornerShape(50)).border(1.dp, c.border, RoundedCornerShape(50))
                                .springClick(role = Role.Button, label = place) { nav.go(Screen.PrayerSettings) }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(AdhkarIc.pin, null, tint = c.primary, modifier = Modifier.size(16.dp))
                            Text(place, color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                                modifier = Modifier.widthIn(max = 110.dp))
                        }
                    }
                    // search
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).border(1.dp, c.border, RoundedCornerShape(18.dp))
                            .springClick(role = Role.Button, label = t("بحث"), pressedScale = 0.99f) { nav.go(Screen.AdhkarSearch) }
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Ic.search, null, tint = c.primary, modifier = Modifier.size(20.dp))
                        Text(t("ابحث في الأذكار والأدعية…"), color = c.muted, fontSize = 14.sp, maxLines = 1)
                    }
                    NextPrayerCard(
                        next = if (untilIqama != null) current else next,
                        iqama = untilIqama != null,
                        clockText = clock(if (untilIqama != null && iqamaAt != null) iqamaAt else shown.getValue(next)),
                        left = untilIqama ?: untilNext,
                        scene = current, hijriDay = hijri.day, times = shown, tomorrow = showTomorrow,
                    )
                    // the mushaf, and what is due now («حان وقتها»), side by side at one size
                    Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val page = prefs.lastPage.takeIf { it > 0 } ?: 1
                        val surah = q.surahOfPage(page)
                        Tile(
                            Modifier.weight(1f).fillMaxHeight(), Ic.book, listOf(Color(0xFF1E5B4A), Color(0xFF3C8C70)), t("أكمل القراءة"),
                            title = { SurahTitle(q, surah) }, sub = t("صفحة {0}", num(page)),
                        ) { nav.go(Screen.Mushaf(page, prefs.lastVerse.ifBlank { null })) }
                        val now = suggestions.firstOrNull()
                        Tile(
                            Modifier.weight(1f).fillMaxHeight(), now?.icon ?: Ic.check, listOf(Color(0xFF13314B), Color(0xFF2F6380)),
                            if (now != null) t("حان وقتها") else t("الأذكار"),
                            title = { Text(now?.title ?: t("أتممت أذكار هذا الوقت"), color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, lineHeight = 26.sp) },
                            sub = when {
                                now == null -> t("والحمد لله")
                                suggestions.size > 1 -> t("و{0} غيرها", num(suggestions.size - 1))
                                else -> now.sub
                            },
                        ) { now?.onClick?.invoke() ?: onSectionSwipe(2) }
                    }
                    // the tools
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Tool(Modifier.weight(1f), AdhkarIc.list, t("متابعتي")) { nav.go(Screen.Tracker) }
                        Tool(Modifier.weight(1f), Ic.bell, t("الأذان")) { nav.go(Screen.Alerts) }
                        Tool(Modifier.weight(1f), AdhkarIc.qibla, t("القبلة")) { nav.go(Screen.Qibla) }
                        Tool(Modifier.weight(1f), Ic.widgets, t("الودجت")) { nav.go(Screen.Widgets) }
                    }
                }
            }
        }
    }
}


/** The next prayer on the sky of the hour: its name and time large, the time left, the day's times folded below. */
@Composable
private fun NextPrayerCard(
    next: Prayer, iqama: Boolean, clockText: String, left: Int,
    scene: Prayer, hijriDay: Int, times: Map<Prayer, Int>, tomorrow: Boolean,
) {    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalTextStyle provides androidx.compose.material3.LocalTextStyle.current.copy(fontFamily = com.kouwis.alzkr.data.AppFonts.prayer)) {

    val sky = skyOf(scene)
    var open by rememberSaveable { mutableStateOf(false) }
    val white = Color.White
    val soft = white.copy(alpha = 0.82f)
    val shade = TextStyle(shadow = Shadow(Color(0x55000000), Offset(0f, 2f), 8f), fontFamily = AppFonts.prayer)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .drawBehind {
                drawRect(Brush.verticalGradient(0f to sky.top, 0.6f to sky.mid, 1f to sky.bottom))
                starSpots.forEachIndexed { i, (sx, sy) ->
                    if (sky.stars > 0f) drawCircle(white.copy(alpha = sky.stars * (0.5f + 0.4f * ((i * 37) % 10) / 10f)), radius = (0.7f + (i % 3) * 0.35f) * density, center = Offset(sx * size.width, sy * size.height * 0.7f))
                }
                // the sun or the moon low on the far side, the land along the bottom
                val center = Offset((if (I18n.lang.rtl) 0.16f else 0.84f) * size.width, size.height * 0.30f)
                if (sky.sun > 0.01f) drawSun(center, (sky.glowR * 0.8f).dp.toPx(), sky.glow, sky.sunMid, sky.sunEdge, sky.sun * 0.9f)
                if (sky.moon > 0.01f) drawMoon(center, 18.dp.toPx(), hijriDay, sky.moon, sky.top)
                drawLand(sky.land, sky.land2)
            }
            .animateContentSize(tween(320))
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when { iqama -> t("الإقامة"); tomorrow -> t("الصلاة القادمة · غدًا"); else -> t("الصلاة القادمة") },
                color = soft, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), style = shade,
            )
            Text(
                t("بعد {0}", countdown(left)), color = Color(0xFF1B1F27), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(white.copy(alpha = 0.86f)).padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(next.ar, color = white, fontSize = 50.sp, fontWeight = FontWeight.Bold, lineHeight = 62.sp, style = shade, modifier = Modifier.weight(1f))
            Text(clockText, color = white, fontSize = 34.sp, fontWeight = FontWeight.Bold, style = shade)
        }
        Row(
            Modifier.padding(top = 4.dp).clip(RoundedCornerShape(50)).springClick(role = Role.Button, label = t("مواقيت اليوم كلها")) { open = !open }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(if (tomorrow) t("مواقيت الغد كلها") else t("مواقيت اليوم كلها"), color = soft, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, style = shade)
            Box(Modifier.size(22.dp).clip(CircleShape).background(white.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                Icon(Ic.chevronDown, null, tint = white, modifier = Modifier.size(14.dp).rotate(if (open) 180f else 0f))
            }
        }
        if (open) {
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(18.dp)).background(Color(0x33000000)).padding(vertical = 10.dp),
            ) {
                listOf(Prayer.Fajr, Prayer.Sunrise, Prayer.Dhuhr, Prayer.Asr, Prayer.Maghrib, Prayer.Isha).forEach { p ->
                    val on = p == next
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(p.ar, color = if (on) white else soft, fontSize = 12.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                        Text(clock(times.getValue(p)), color = white, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
    }
    }
}

/** «حان وقتها»: the first thing that fits this moment, and a way to the rest. */
@Composable
private fun NowCard(list: List<Suggestion>, onMore: () -> Unit) {
    val c = LocalColors.current
    val s = list.firstOrNull()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.card).border(1.dp, c.border, RoundedCornerShape(24.dp))
            .springClick(role = Role.Button, label = s?.title ?: t("الأذكار"), pressedScale = 0.99f) { s?.onClick?.invoke() ?: onMore() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(78.dp).clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF1E4E79), Color(0xFF3E7CB3)))),
            contentAlignment = Alignment.Center,
        ) { Icon(s?.icon ?: Ic.check, null, tint = Color.White, modifier = Modifier.size(34.dp)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(if (s != null) t("حان وقتها") else t("الأذكار"), color = c.muted, fontSize = 13.sp)
            Text(s?.title ?: t("أتممت أذكار هذا الوقت"), color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(s?.sub ?: t("والحمد لله"), color = c.muted, fontSize = 12.sp, maxLines = 2)
            if (list.size > 1) Text(
                t("و{0} غيرها", num(list.size - 1)), color = c.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 2.dp).clip(RoundedCornerShape(8.dp)).springClick(role = Role.Button, label = t("المزيد"), onClick = onMore).padding(vertical = 2.dp),
            )
        }
        Text(if (s != null) t("ابدأ ›") else t("الأذكار ›"), color = c.primary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}


/** A surah's name: the mushaf's calligraphy in Arabic, plain letters in the other languages. */
@Composable
private fun SurahTitle(q: QuranData, surah: Int) {
    val c = LocalColors.current
    if (I18n.lang.rtl) Text(
        AppFonts.surahNameChar(surah).toString(), color = c.text, fontSize = 36.sp, lineHeight = 54.sp, fontFamily = AppFonts.surahNames, maxLines = 1,
        style = TextStyle(textDirection = TextDirection.Ltr),
    ) else Text(q.surahName(surah), color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
}

/** A card with a drawn picture on top (a gradient and a large icon), a label, a title and a note. */
@Composable
private fun Tile(
    modifier: Modifier, icon: ImageVector, colors: List<Color>, label: String,
    title: @Composable () -> Unit, sub: String, onClick: () -> Unit,
) {
    val c = LocalColors.current
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(c.card).border(1.dp, c.border, RoundedCornerShape(24.dp))
            .springClick(role = Role.Button, label = label, pressedScale = 0.98f, onClick = onClick).padding(10.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1.6f).clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(colors)),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(58.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(30.dp))
            }
        }
        Column(Modifier.padding(start = 6.dp, end = 6.dp, top = 10.dp, bottom = 4.dp)) {
            Text(label, color = c.muted, fontSize = 13.sp, maxLines = 1)
            title()
            Text(sub, color = c.muted, fontSize = 12.sp, maxLines = 1)
        }
    }
}

/** A small square tool: an icon over its name. */
@Composable
private fun Tool(modifier: Modifier, icon: ImageVector, label: String, onClick: () -> Unit) {
    val c = LocalColors.current
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(c.card).border(1.dp, c.border, RoundedCornerShape(20.dp))
            .springClick(role = Role.Button, label = label, pressedScale = 0.96f, onClick = onClick).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(c.primarySoft), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.primary, modifier = Modifier.size(20.dp))
        }
        Text(label, color = c.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
