package com.kouwis.alzkr.ui

import com.kouwis.alzkr.data.t
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.setValue

@Composable
fun RoundIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = LocalColors.current.text,
    size: Dp = 44.dp,
    haptic: Haptic = Haptic.Tap,
) {
    val c = LocalColors.current
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(c.card)
            .border(1.dp, c.border, CircleShape)
            .springClick(label = label, haptic = haptic, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val pop = popScale(icon)
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp).graphicsLayer { scaleX = pop; scaleY = pop })
    }
}

@Composable
fun CardBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = LocalColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = c.card,
        border = BorderStroke(1.dp, c.border),
        content = content,
    )
}

/** Segmented control: equal-width options inside a soft track. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, height: Dp = 40.dp) {
    val c = LocalColors.current
    // one white pill that glides to the chosen tab (no flashing), text colours cross-fade
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(c.chip)
            .padding(4.dp)
            .height(height),
    ) {
        val segW = maxWidth / options.size
        val x by androidx.compose.animation.core.animateDpAsState(
            segW * selected,
            androidx.compose.animation.core.tween(280, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            label = "pill",
        )
        Box(
            Modifier
                .offset(x = x)
                .width(segW)
                .fillMaxHeight()
                .shadow(1.dp, RoundedCornerShape(10.dp))
                .clip(RoundedCornerShape(10.dp))
                .background(c.card),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, label ->
                val on = i == selected
                val col by androidx.compose.animation.animateColorAsState(
                    if (on) c.text else c.muted, androidx.compose.animation.core.tween(260), label = "segText",
                )
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .springClick(role = Role.Tab, haptic = Haptic.Tick, pressedScale = 0.96f, ripple = false) { onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = col,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** The diamond number badge used in lists. */
@Composable
fun NumberBadge(n: String) {
    val c = LocalColors.current
    // a plain number in a thin ring: quiet, like the rest of the list
    Box(
        Modifier
            .size(32.dp)
            .border(1.dp, c.border, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(n, color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun soon(): (String) -> Unit {
    val ctx = LocalContext.current
    return { what -> Toast.makeText(ctx, t("{0} — قريبًا إن شاء الله", what), Toast.LENGTH_SHORT).show() }
}

@Composable
fun RowScope.Spacer1() = androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))

/** Swipe a card left or right to delete it (favourites, bookmarks). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SwipeToDelete(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val c = LocalColors.current
    val view = androidx.compose.ui.platform.LocalView.current
    // only a swipe carried most of the way across counts: a touch, a nudge or a quick flick does nothing
    var widthPx by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val holder = androidx.compose.runtime.remember { arrayOfNulls<androidx.compose.material3.SwipeToDismissBoxState>(1) }
    val state = androidx.compose.material3.rememberSwipeToDismissBoxState(
        confirmValueChange = { v ->
            val far = widthPx > 0f && kotlin.math.abs(runCatching { holder[0]?.requireOffset() ?: 0f }.getOrDefault(0f)) >= widthPx * 0.6f
            if (v != androidx.compose.material3.SwipeToDismissBoxValue.Settled && far) {
                view.haptic(Haptic.Delete)
                onDelete(); true
            } else false
        },
        positionalThreshold = { total -> total * 0.6f },
    )
    holder[0] = state
    // a light tick the moment the swipe passes the "delete" point (and back)
    val armed = state.targetValue != androidx.compose.material3.SwipeToDismissBoxValue.Settled
    androidx.compose.runtime.LaunchedEffect(armed) { if (armed) view.haptic(Haptic.Tick) }
    androidx.compose.material3.SwipeToDismissBox(
        state = state,
        modifier = Modifier.onSizeChanged { widthPx = it.width.toFloat() },
        backgroundContent = {
            val toStart = state.dismissDirection == androidx.compose.material3.SwipeToDismissBoxValue.EndToStart
            Row(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.heart.copy(alpha = 0.14f))
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (toStart) androidx.compose.foundation.layout.Arrangement.Start else androidx.compose.foundation.layout.Arrangement.End,
            ) {
                Icon(Ic.trash, t("حذف"), tint = c.heart, modifier = Modifier.size(22.dp))
                Text(t("  حذف"), color = c.heart, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        },
    ) { content() }
}

/** A text size that ignores the system text scale: for headers laid out to fit beside their buttons. */
@Composable
fun fixedSp(v: Float): androidx.compose.ui.unit.TextUnit = (v / androidx.compose.ui.platform.LocalDensity.current.fontScale).sp

/**
 * Swipe a card aside to mark it done (the suggestions): it slides away over a «تم» mark.
 * Off when [enabled] is false (nothing to mark).
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SwipeToDone(enabled: Boolean, modifier: Modifier = Modifier, onDone: () -> Unit, content: @Composable () -> Unit) {
    val c = LocalColors.current
    val view = androidx.compose.ui.platform.LocalView.current
    // only a swipe carried most of the way across counts: a touch, a nudge or a quick flick does nothing
    var widthPx by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val holder = androidx.compose.runtime.remember { arrayOfNulls<androidx.compose.material3.SwipeToDismissBoxState>(1) }
    val state = androidx.compose.material3.rememberSwipeToDismissBoxState(
        confirmValueChange = { v ->
            val far = widthPx > 0f && kotlin.math.abs(runCatching { holder[0]?.requireOffset() ?: 0f }.getOrDefault(0f)) >= widthPx * 0.6f
            if (v != androidx.compose.material3.SwipeToDismissBoxValue.Settled && far) {
                view.haptic(Haptic.Confirm)
                onDone(); true
            } else false
        },
        positionalThreshold = { total -> total * 0.6f },
    )
    holder[0] = state
    val armed = state.targetValue != androidx.compose.material3.SwipeToDismissBoxValue.Settled
    androidx.compose.runtime.LaunchedEffect(armed) { if (armed) view.haptic(Haptic.Tick) }
    androidx.compose.material3.SwipeToDismissBox(
        state = state,
        modifier = modifier.onSizeChanged { widthPx = it.width.toFloat() },
        enableDismissFromStartToEnd = enabled,
        enableDismissFromEndToStart = enabled,
        backgroundContent = {
            val toStart = state.dismissDirection == androidx.compose.material3.SwipeToDismissBoxValue.EndToStart
            Row(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(20.dp))
                    .background(c.primary.copy(alpha = 0.16f))
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (toStart) androidx.compose.foundation.layout.Arrangement.Start else androidx.compose.foundation.layout.Arrangement.End,
            ) {
                Icon(Ic.check, t("تم"), tint = c.primary, modifier = Modifier.size(22.dp))
                Text(t("  تم"), color = c.primary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        },
    ) { content() }
}
