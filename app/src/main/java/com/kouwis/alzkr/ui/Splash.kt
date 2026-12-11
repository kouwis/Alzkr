package com.kouwis.alzkr.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kouwis.alzkr.data.AppFonts
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Navy = Color(0xFF232D4B)
private val Smooth = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * The opening, in the logo's two colours: the mihrab rises from its base, the stones of its arch
 * are set one pair at a time from the springing up to the crown, then the name «الذِّكر». A tap skips it.
 */
@Composable
fun Splash(onDone: () -> Unit) {
    val rise = remember { Animatable(0f) }
    val stones = remember { Animatable(0f) }
    val name = remember { Animatable(0f) }
    val out = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        launch { rise.animateTo(1f, tween(650, easing = Smooth)) }
        delay(450)
        launch { stones.animateTo(1f, tween(650, easing = Smooth)) }
        delay(450)
        name.animateTo(1f, tween(550, easing = Smooth))
        delay(600)
        out.animateTo(0f, tween(320))
        onDone()
    }
    Box(
        Modifier.fillMaxSize().background(Navy).alpha(out.value)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDone() },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Canvas(Modifier.size(210.dp)) { mihrab(rise.value, stones.value) }
            Text(
                "الذِّكر", color = Color.White, fontSize = 44.sp, fontFamily = AppFonts.naskhBold, lineHeight = 64.sp,
                modifier = Modifier.alpha(name.value).graphicsLayer { translationY = (1f - name.value) * 14.dp.toPx() },
            )
        }
    }
}

/** the logo's arch: an ogee with a fine tip, legs down to [base]; in the logo's 1080 units */
private fun ogee(hw: Float, ys: Float, top: Float, base: Float, s: Float): Path = Path().apply {
    val cx = 540f; val h = ys - top
    moveTo((cx - hw) * s, base * s)
    lineTo((cx - hw) * s, ys * s)
    cubicTo((cx - hw) * s, (ys - h * 0.8f) * s, (cx - hw * 0.05f) * s, (ys - h * 0.62f) * s, cx * s, top * s)
    cubicTo((cx + hw * 0.05f) * s, (ys - h * 0.62f) * s, (cx + hw) * s, (ys - h * 0.8f) * s, (cx + hw) * s, ys * s)
    lineTo((cx + hw) * s, base * s)
    close()
}

private fun DrawScope.mihrab(rise: Float, stones: Float) {
    val s = size.width / 1080f
    val base = 1000f
    // rising: shown from the base up to the crown
    val shownTop = base - (base - 250f) * rise
    clipRect(0f, shownTop * s, size.width, size.height) {
        drawPath(ogee(230f, 600f, 270f, base, s), Color.White)
        // the arch's stones: every other wedge navy, set a pair at a time from the springing up
        clipPath(ogee(212f, 604f, 300f, base, s)) {
            clipRect(0f, 0f, size.width, 660f * s) {
                val n = 11
                val c = Offset(540f * s, 660f * s)
                val r = 2000f * s
                for (k in 1 until n step 2) {
                    val order = (minOf(k, n - 1 - k) - 1) / 2
                    val a = (stones * 3f - order).coerceIn(0f, 1f)
                    if (a <= 0f) continue
                    val wedge = Path().apply {
                        moveTo(c.x, c.y)
                        for (j in 0..8) {
                            val t = (PI * k / n + PI / n * j / 8).toFloat()
                            lineTo(c.x - r * cos(t), c.y - r * sin(t))
                        }
                        close()
                    }
                    drawPath(wedge, Navy.copy(alpha = a))
                }
            }
        }
        // the niche, with its white rim
        drawPath(ogee(100f, 674f, 476f, base, s), Color.White)
        drawPath(ogee(86f, 680f, 500f, base, s), Navy)
    }
}
