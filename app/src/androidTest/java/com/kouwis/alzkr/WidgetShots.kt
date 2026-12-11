package com.kouwis.alzkr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kouwis.alzkr.widget.LockWidgets
import com.kouwis.alzkr.widget.WidgetData
import com.kouwis.alzkr.widget.WidgetKind
import com.kouwis.alzkr.widget.WidgetRenderer
import com.kouwis.alzkr.widget.WidgetStyles
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Not a check that passes or fails: it draws every widget, by day and by night, at its usual size
 * and a smaller one, and the lock-screen ones as the phone lays them out, into pictures to look at.
 */
@RunWith(AndroidJUnit4::class)
class WidgetShots {
    @Test
    fun shots() = runBlocking {
        val ins = InstrumentationRegistry.getInstrumentation()
        val ctx = ins.targetContext
        val d = WidgetData.load(ctx)
        val dir = File(ctx.getExternalFilesDir(null), "shots").apply { deleteRecursively(); mkdirs() }
        val dens = ctx.resources.displayMetrics.density
        fun save(name: String, b: Bitmap) = File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        for (k in WidgetKind.entries) {
            val (w, h) = WidgetRenderer.defaultSize(k)
            val style = WidgetStyles.defaultFor(k)
            for (night in listOf(false, true)) for ((tag, f) in listOf("" to 1f, "_small" to 0.85f)) {
                val b = WidgetRenderer.render(ctx, k, style, d, w * f, h * f, dens, night)
                // the clear ones on a wallpaper-like blue, as on a home or lock screen
                val out = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888)
                Canvas(out).apply { drawColor(if (night) Color.rgb(20, 30, 60) else Color.rgb(80, 140, 200)); drawBitmap(b, 0f, 0f, null) }
                save("${k.id}_${if (night) "night" else "day"}$tag", out)
            }
            if (k.lock) {
                // as Samsung's lock screen lays the small capsule out (about 165×72 dp)
                ins.runOnMainSync {
                    val views = LockWidgets.views(ctx, k, d)
                    val host = FrameLayout(ctx)
                    val v: View = views.apply(ctx, host)
                    val pw = (165 * dens).toInt(); val ph = (72 * dens).toInt()
                    v.measure(View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(ph, View.MeasureSpec.EXACTLY))
                    v.layout(0, 0, pw, ph)
                    val out = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888)
                    val c = Canvas(out); c.drawColor(Color.rgb(60, 120, 170)); v.draw(c)
                    save("${k.id}_capsule", out)
                }
            }
        }
    }
}
