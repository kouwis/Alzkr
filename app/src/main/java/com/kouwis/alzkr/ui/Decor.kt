package com.kouwis.alzkr.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

/**
 * Quran-section card backdrop: a faint field of eight-pointed stars and a quiet mosque
 * silhouette on the left, so the green card isn't a flat colour. Purely decorative and very
 * low contrast, so the text and buttons on top stay crisp.
 */
fun Modifier.mosqueBackdrop(tint: Color = Color.White): Modifier = drawBehind {
    // 1) eight-pointed stars (two overlapping squares), offset every other row
    val step = 44.dp.toPx()
    val r = 9.dp.toPx()
    val starStroke = Stroke(width = 1.dp.toPx())
    val starColor = tint.copy(alpha = 0.07f)
    var row = 0
    var y = step / 2
    while (y < size.height + step) {
        var x = if (row % 2 == 0) step / 2 else step
        while (x < size.width + step) {
            star(Offset(x, y), r, starColor, starStroke)
            x += step
        }
        y += step * 0.8f
        row++
    }

}

private fun Path.addArcPath(oval: Rect) {
    // upper half of the oval, closed along its middle — a dome
    arcTo(oval, 180f, 180f, forceMoveTo = true)
    close()
}

private fun DrawScope.star(c: Offset, r: Float, color: Color, stroke: Stroke) {
    val topLeft = Offset(c.x - r, c.y - r)
    drawRect(color, topLeft, Size(r * 2, r * 2), style = stroke)
    rotate(45f, pivot = c) { drawRect(color, topLeft, Size(r * 2, r * 2), style = stroke) }
}
