package com.kouwis.alzkr.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kouwis.alzkr.data.AppFonts
import com.kouwis.alzkr.data.ArabicText.num
import com.kouwis.alzkr.data.Fasting
import com.kouwis.alzkr.data.Hijri
import com.kouwis.alzkr.data.t
import java.time.LocalDate

/**
 * «صيام رمضان»: the days of Ramadan, each marked fasted or missed (a missed day is owed as qada),
 * and the qada: how many are owed, how many made up, and what is left.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun FastingScreen(nav: Nav) = AdhkarTheme {
    val c = LocalColors.current
    val ctx = LocalContext.current
    val view = LocalView.current
    val today = remember { LocalDate.now() }
    val current = remember { Fasting.currentYear(today) }
    var year by remember { mutableIntStateOf(current) }
    @Suppress("UNUSED_VARIABLE") val v = Fasting.version // read: redraw on every change
    val days = Fasting.days(ctx, year)
    val length = Fasting.ramadanLength(year)
    val start = Fasting.ramadanStart(year)
    val fasted = (0 until length).count { days[it] == Fasting.FASTED }
    val missed = (0 until length).count { days[it] == Fasting.MISSED }
    val owed = Fasting.owed(ctx)
    val done = Fasting.qadaDone(ctx)
    val left = (owed - done.size).coerceAtLeast(0)

    Column(
        Modifier.fillMaxSize().background(c.bg)
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility),
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.align(Alignment.CenterStart)) { RoundIconButton(Ic.back, t("رجوع"), { nav.back() }) }
            Text(t("صيام رمضان"), color = c.text, fontSize = 22.sp, fontFamily = AppFonts.title, fontWeight = FontWeight.Bold)
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // the year, the days, and what they add up to
            item {
                Card {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        RoundIconButton(Ic.back, t("السابق"), { year -= 1 }, size = 36.dp)
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(t("رمضان {0}", num(year)), color = c.text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            Text(Hijri.gregorianText(start), color = c.muted, fontSize = 12.sp)
                        }
                        if (year < current) RoundIconButton(Ic.forward, t("التالي"), { year += 1 }, size = 36.dp)
                        else Spacer(Modifier.width(36.dp))
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 12.dp)) {
                        Stat(num(fasted), t("صمت"), c.primary, Modifier.weight(1f))
                        Stat(num(missed), t("أفطرت"), c.heart, Modifier.weight(1f))
                        Stat(num(length - fasted - missed), t("لم يُسجَّل"), c.muted, Modifier.weight(1f))
                    }
                    // six to a row; a day still to come cannot be marked yet
                    (0 until length).chunked(6).forEach { row ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { i ->
                                val date = start.plusDays(i.toLong())
                                DayCell(i + 1, days[i], date.isAfter(today), Modifier.weight(1f)) {
                                    view.haptic(Haptic.Tick)
                                    val next = when (days[i]) { Fasting.NONE -> Fasting.FASTED; Fasting.FASTED -> Fasting.MISSED; else -> Fasting.NONE }
                                    Fasting.setDay(ctx, year, i + 1, next)
                                }
                            }
                            repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    Text(
                        t("اضغط على اليوم: صمت، ثم أفطرت (فيُضاف إلى القضاء)، ثم إلغاء."),
                        color = c.muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
            // the qada
            item {
                Card {
                    Text(t("القضاء"), color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp)) {
                        Stat(num(owed), t("عليك"), c.heart, Modifier.weight(1f))
                        Stat(num(done.size), t("قضيت"), c.primary, Modifier.weight(1f))
                        Stat(num(left), t("باقٍ"), c.text, Modifier.weight(1f))
                    }
                    if (owed > 0) {
                        val frac = (done.size.toFloat() / owed).coerceIn(0f, 1f)
                        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.chip)) {
                            Box(Modifier.fillMaxWidth(frac).height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.primary))
                        }
                    }
                    val todayDone = today in done
                    Text(
                        if (todayDone) t("سُجِّل صيام اليوم قضاءً ✓") else t("صمت اليوم قضاءً"),
                        color = if (todayDone) c.muted else c.onPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(if (todayDone) c.chip else c.primary)
                            .springClick(role = Role.Button, label = t("صمت اليوم قضاءً")) {
                                if (todayDone) Fasting.removeQada(ctx, today) else Fasting.addQada(ctx, today)
                            }
                            .padding(vertical = 13.dp),
                    )
                    // days owed from before the app (or from a Ramadan not marked here)
                    Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(t("أيام من سنوات سابقة"), color = c.text, fontSize = 15.sp)
                            Text(t("ما عليك من قبل ولم تسجّله هنا"), color = c.muted, fontSize = 12.sp)
                        }
                        val extra = Fasting.extraOwed(ctx)
                        RoundIconButton(Ic.minus, t("أقل"), { if (extra > 0) Fasting.setExtraOwed(ctx, extra - 1) }, size = 34.dp)
                        Text(num(extra), color = c.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(40.dp))
                        RoundIconButton(Ic.plus, t("أكثر"), { Fasting.setExtraOwed(ctx, extra + 1) }, size = 34.dp)
                    }
                }
            }
            if (done.isNotEmpty()) item {
                Card {
                    Text(t("أيام القضاء التي صمتها"), color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
                    done.reversed().forEach { d ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(Hijri.hijriText(Hijri.of(d)) + " · " + Hijri.gregorianText(d), color = c.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            RoundIconButton(Ic.trash, t("حذف"), { Fasting.removeQada(ctx, d) }, tint = c.heart, size = 32.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Card(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val c = LocalColors.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.card).border(1.dp, c.border, RoundedCornerShape(22.dp)).padding(16.dp), content = content)
}

@Composable
private fun Stat(value: String, label: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    val c = LocalColors.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(label, color = c.muted, fontSize = 12.sp)
    }
}

@Composable
private fun DayCell(n: Int, state: Char, future: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val c = LocalColors.current
    val shape = RoundedCornerShape(12.dp)
    val bg = when (state) { Fasting.FASTED -> c.primary; else -> c.chip }
    val fg = when (state) { Fasting.FASTED -> c.onPrimary; Fasting.MISSED -> c.heart; else -> if (future) c.muted.copy(alpha = 0.5f) else c.text }
    Box(
        modifier.aspectRatio(1f).clip(shape).background(bg)
            .then(if (state == Fasting.MISSED) Modifier.border(1.5.dp, c.heart, shape) else Modifier)
            .then(if (future) Modifier else Modifier.springClick(role = Role.Button, label = num(n), pressedScale = 0.92f, haptic = Haptic.None, onClick = onTap)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(num(n), color = fg, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            if (state == Fasting.MISSED) Text(t("قضاء"), color = c.heart, fontSize = 9.sp)
            if (state == Fasting.FASTED) Icon(Ic.check, null, tint = c.onPrimary, modifier = Modifier.size(11.dp))
        }
    }
}
