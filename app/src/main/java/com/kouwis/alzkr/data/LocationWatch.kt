package com.kouwis.alzkr.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.first
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Keeps the prayer times' place up to date by itself, the moment the app is in front and every few
 * minutes while it stays there: first from the fix the phone already holds (no waiting), then from a
 * fresh one. A move of more than 2 km is a new place; its name is looked up again until found.
 * Nothing here asks for anything: it works only when «تحديث الموقع تلقائيًا» is on and the
 * location permission was given.
 */
object LocationWatch {
    private val busy = AtomicBoolean(false)
    @Volatile private var lastFresh = 0L

    fun granted(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    suspend fun check(context: Context) {
        if (!busy.compareAndSet(false, true)) return
        try {
            val store = Prefs(context)
            val p = store.flow.first()
            if (!p.autoLocate || !granted(context)) return
            // at once: what the phone already knows (another app, or the phone itself, may have a fix minutes old)
            Locator.lastKnown(context, 15 * 60_000L)?.let { use(context, store, it.latitude, it.longitude) }
            // then a fresh fix, not more often than every two minutes
            val now = System.currentTimeMillis()
            if (now - lastFresh > 2 * 60_000L) {
                lastFresh = now
                Locator.fresh(context)?.let { use(context, store, it.latitude, it.longitude) }
            }
            // a place still without its name (the lookup needs the network): try again
            val q = store.flow.first()
            if (q.lat != null && q.lng != null && q.place.isBlank() && !q.placeCustom) {
                val name = Locator.placeName(context, q.lat, q.lng)
                if (name.isNotBlank()) store.setLocation(q.lat, q.lng, name, custom = false)
            }
        } catch (_: Throwable) {
        } finally {
            busy.set(false)
        }
    }

    private suspend fun use(context: Context, store: Prefs, lat: Double, lng: Double) {
        val cur = store.flow.first()
        val moved = cur.lat == null || cur.lng == null || Locator.km(cur.lat, cur.lng, lat, lng) > 2.0
        if (!moved) return
        store.setFoundLocation(cur, lat, lng, Locator.placeName(context, lat, lng))
        // the adhan, the alerts and the widgets follow the new place even if no screen is open to see it
        com.kouwis.alzkr.alerts.AlertScheduler.reschedule(context)
        com.kouwis.alzkr.widget.WidgetUpdater.refresh(context)
    }
}
