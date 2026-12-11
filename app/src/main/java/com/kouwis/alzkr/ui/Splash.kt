package com.kouwis.alzkr.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kouwis.alzkr.data.AppFonts
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private val Page = Color(0xFFD9DEEA)
private val Smooth = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * The opening, as the app's icon is built: the mushaf opens, the mosque rises out of it, its two
 * minarets spring up, the crescent lights with a soft glow, then the name «الذِّكر». A tap skips it.
 */
@Composable
fun Splash(onDone: () -> Unit) {
    val open = remember { Animatable(0f) }
    val rise = remember { Animatable(0f) }
    val minarets = remember { Animatable(0f) }
    val crescent = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    val name = remember { Animatable(0f) }
    val leave = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { open.animateTo(1f, tween(600, easing = Smooth)) }
        delay(330)
        launch { rise.animateTo(1f, tween(620, easing = Smooth)) }
        delay(380)
        launch { minarets.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow)) }
        delay(300)
        launch { crescent.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 300f)) }
        launch { glow.animateTo(1f, tween(900, easing = Smooth)) }
        delay(250)
        name.animateTo(1f, tween(600, easing = Smooth))
        delay(650)
        leave.animateTo(1f, tween(380, easing = Smooth))
        onDone()
    }
    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF34406A), Color(0xFF151B33))))
            .graphicsLayer { alpha = 1f - leave.value }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDone() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(0.dp),
            // on the way out the whole mark draws a little nearer
            modifier = Modifier.graphicsLayer { val z = 1f + 0.08f * leave.value; scaleX = z; scaleY = z },
        ) {
            Box(contentAlignment = Alignment.Center) {
                // the light behind it
                Canvas(Modifier.size(300.dp)) {
                    val g = glow.value
                    if (g > 0f) drawCircle(
                        Brush.radialGradient(listOf(Color.White.copy(alpha = 0.16f * g), Color.Transparent), center, size.minDimension / 2 * (0.55f + 0.45f * g)),
                        size.minDimension / 2,
                    )
                }
                Canvas(Modifier.size(250.dp).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
                    mark(open.value, rise.value, minarets.value, crescent.value)
                }
            }
            Text(
                "الذِّكر", color = Color.White, fontSize = 46.sp, fontFamily = AppFonts.naskhBold, lineHeight = 66.sp,
                modifier = Modifier.alpha(name.value).graphicsLayer { translationY = (1f - name.value) * 16.dp.toPx() },
            )
        }
    }
}

// the icon's drawing, in its 1080 units
private const val CX = 540f
private const val BASE = 680f
private const val K = 1.05f

private fun DrawScope.mark(open: Float, rise: Float, minarets: Float, crescent: Float) {
    val s = size.width / 1080f
    scale(s, s, pivot = Offset.Zero) {
        // the mosque rises out of the book: shown from its base up, lifted into place
        if (rise > 0f) {
            val top = BASE - (BASE - 380f) * rise
            translate(top = (1f - rise) * 50f) {
                clipRect(0f, top, 1080f, BASE) { mosqueBody() }
            }
        }
        // the minarets spring up from the base (a little past, then settle)
        if (minarets > 0f) for (sx in intArrayOf(-1, 1)) {
            val mx = CX + sx * 205f * K
            scale(1f, minarets, pivot = Offset(mx, BASE)) { minaret(mx) }
        }
        // the crescent above the dome
        if (crescent > 0f) {
            val c = Offset(CX, BASE - 292f * K)
            scale(crescent, crescent, pivot = c) { crescentAt(c, 22f * K) }
        }
        // the open mushaf, its pages opening from the spine
        if (open > 0f) {
            for (sx in intArrayOf(-1, 1)) scale(open, 1f, pivot = Offset(CX, 0f)) { drawPath(pagePath(sx), Page) }
            drawLine(Color.Transparent, Offset(CX, 730f), Offset(CX, 790f), 5f, blendMode = BlendMode.Clear)
        }
    }
}

private fun DrawScope.mosqueBody() {
    val w = Color.White
    drawRect(w, Offset(CX - 150f * K, BASE - 110f * K), Size(300f * K, 110f * K))
    val r = 105f * K
    val domeBase = BASE - 110f * K
    drawArc(w, 180f, 180f, true, Offset(CX - r, domeBase - r * 1.05f), Size(2 * r, 2 * r * 1.05f))
    drawPath(Path().apply {
        moveTo(CX - r * 0.35f, domeBase - r * 0.95f); lineTo(CX, domeBase - r * 1.35f); lineTo(CX + r * 0.35f, domeBase - r * 0.95f); close()
    }, w)
    drawRect(w, Offset(CX - 12f * K, BASE - 270f * K), Size(24f * K, 40f * K))
    // the door, cut through
    val d = 34f * K
    drawRect(Color.Transparent, Offset(CX - d, BASE - 70f * K), Size(2 * d, 70f * K), blendMode = BlendMode.Clear)
    drawArc(Color.Transparent, 180f, 180f, true, Offset(CX - d, BASE - 104f * K), Size(2 * d, 68f * K), blendMode = BlendMode.Clear)
}

private fun DrawScope.minaret(mx: Float) {
    val w = Color.White
    drawRect(w, Offset(mx - 24f * K, BASE - 300f * K), Size(48f * K, 300f * K))
    drawRect(w, Offset(mx - 34f * K, BASE - 240f * K), Size(68f * K, 18f * K))
    drawPath(Path().apply {
        moveTo(mx - 26f * K, BASE - 300f * K); lineTo(mx, BASE - 370f * K); lineTo(mx + 26f * K, BASE - 300f * K); close()
    }, w)
}

private fun DrawScope.crescentAt(c: Offset, r: Float) {
    drawCircle(Color.White, r, c)
    // the bite, as an oval up and to the right
    drawOval(
        Color.Transparent, Offset(c.x - r * 0.4f, c.y - r), Size(r * 1.6f, r * 1.7f), blendMode = BlendMode.Clear,
    )
}

/** one page of the open mushaf, to the right ([sx] 1) or the left (-1) of the spine */
private fun pagePath(sx: Int): Path = Path().apply {
    val y = 690f
    val n = 20
    for (i in 0..n) {
        val t = i / n.toFloat()
        val x = CX + sx * 250f * t
        val yy = y + 40f - 60f * sin(PI * t).toFloat() * 0.6f - 10f * t
        if (i == 0) moveTo(x, yy) else lineTo(x, yy)
    }
    for (i in n downTo 0) {
        val t = i / n.toFloat()
        lineTo(CX + sx * 250f * t, y + 100f - 40f * sin(PI * t).toFloat() * 0.6f)
    }
    close()
}
