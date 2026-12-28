package com.kouwis.alzkr.audio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.kouwis.alzkr.MainActivity
import com.kouwis.alzkr.R
import com.kouwis.alzkr.data.ArabicText
import com.kouwis.alzkr.data.QuranData
import com.kouwis.alzkr.data.t
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/** What to download: a reciter's verses (a page, a juz, a surah or the whole Quran). */
data class DownloadJob(val reciterId: String, val label: String, val verses: List<Pair<Int, Int>>)

data class DownloadProgress(
    val reciterId: String,
    val label: String,
    val done: Int,
    val total: Int,
    val bytes: Long,
    val paused: Boolean = false,
    /** no internet: it waits and goes on by itself when it comes back */
    val waiting: Boolean = false,
    /** verses that could not be had (the internet) */
    val failed: Int = 0,
    /** verses this reciter has no recording of */
    val missing: Int = 0,
    val finished: Boolean = false,
) {
    val fraction get() = if (total == 0) 1f else done.toFloat() / total
}

/**
 * «تحميل التلاوة»: a reciter's recordings kept on the phone ahead of time, to listen with no internet.
 * The download runs in a service of its own (it goes on with the app closed, its progress in the
 * notifications), three verses at a time, skipping what is already kept; with no internet it waits.
 */
object RecitationDownloads {
    val progress = MutableStateFlow<DownloadProgress?>(null)
    @Volatile internal var job: DownloadJob? = null
    /** bumped when recordings are added or removed, for the screens that count them */
    val changes = MutableStateFlow(0)

    private fun send(c: Context, action: String) {
        val i = Intent(c, RecitationDownloadService::class.java).setAction(action)
        runCatching {
            if (action == RecitationDownloadService.START) androidx.core.content.ContextCompat.startForegroundService(c, i)
            else c.startService(i)
        }
    }

    fun start(c: Context, j: DownloadJob) {
        job = j
        progress.value = DownloadProgress(j.reciterId, j.label, 0, j.verses.size, 0)
        send(c, RecitationDownloadService.START)
    }
    fun pause(c: Context) = send(c, RecitationDownloadService.PAUSE)
    fun resume(c: Context) { if (job != null) send(c, RecitationDownloadService.START) }
    fun cancel(c: Context) = send(c, RecitationDownloadService.CANCEL)
    /** the finished download's note put away */
    fun dismiss() { if (progress.value?.finished == true) progress.value = null }

    // ---------- the verses of each choice ----------

    /** with the basmala (kept as al-Fatiha's first verse) when a surah other than al-Fatiha and at-Tawba starts in them */
    private fun withBasmala(v: List<Pair<Int, Int>>): List<Pair<Int, Int>> =
        if (v.any { (s, a) -> a == 1 && s != 1 && s != 9 } && (1 to 1) !in v) listOf(1 to 1) + v else v

    fun page(q: QuranData, p: Int) = withBasmala(q.versesOnPage(p, false))
    fun surah(n: Int) = withBasmala((1..Reciters.ayahs[n - 1]).map { n to it })
    fun juz(q: QuranData, j: Int): List<Pair<Int, Int>> {
        val from = q.meta.juz[j - 1]
        val next = q.meta.juz.getOrNull(j)
        val out = ArrayList<Pair<Int, Int>>()
        var s = from.s; var a = from.a
        while (s <= 114 && !(next != null && s == next.s && a == next.a)) {
            out += s to a
            if (a < Reciters.ayahs[s - 1]) a++ else { s++; a = 1 }
        }
        return withBasmala(out)
    }
    fun all(): List<Pair<Int, Int>> = (1..114).flatMap { s -> (1..Reciters.ayahs[s - 1]).map { s to it } }

    /** how many of [verses] are kept for [r] */
    fun keptOf(c: Context, r: Reciter, verses: List<Pair<Int, Int>>): Int = verses.count { (s, a) -> QuranAudio.kept(c, r, s, a) }

    // ---------- sizes ----------

    private var totalChars = 0L
    /** the share of the Quran's recitation in [verses], by the length of their text */
    fun share(q: QuranData, verses: List<Pair<Int, Int>>): Double {
        if (totalChars == 0L) totalChars = all().sumOf { (s, a) -> q.simple(s, a).length.toLong() }
        return verses.sumOf { (s, a) -> q.simple(s, a).length.toLong() }.toDouble() / totalChars.coerceAtLeast(1)
    }

    /** about how many MB the whole Quran takes in [r]'s voice (from its bit rate and the usual length of the style) */
    fun fullMb(r: Reciter): Double {
        val kbps = Regex("(\\d+)kbps").find(r.folder)?.groupValues?.get(1)?.toIntOrNull() ?: 128
        val hours = when {
            r.id.contains("muallim") -> 40.0
            r.arStyle == "مجود" -> 32.0
            else -> 19.0
        }
        return kbps * 1000.0 / 8 * hours * 3600 / 1_000_000
    }

    /** «حوالي ٣٦ ميجا», «حوالي ١٫١ جيجا» */
    fun sizeLabel(mb: Double): String = when {
        mb >= 1000 -> t("حوالي {0} جيجا", ArabicText.digitsOf("%.1f".format(java.util.Locale.US, mb / 1024)))
        mb >= 10 -> t("حوالي {0} ميجا", ArabicText.num(mb.toInt()))
        else -> t("حوالي {0} ميجا", ArabicText.digitsOf("%.1f".format(java.util.Locale.US, mb.coerceAtLeast(0.1))))
    }

    fun mbLabel(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return when {
            mb >= 1000 -> t("{0} جيجا", ArabicText.digitsOf("%.1f".format(java.util.Locale.US, mb / 1024)))
            mb >= 10 -> t("{0} ميجا", ArabicText.num(mb.toInt()))
            else -> t("{0} ميجا", ArabicText.digitsOf("%.1f".format(java.util.Locale.US, mb)))
        }
    }

    // ---------- what is kept ----------

    /** each reciter with recordings kept: their size and how many verses */
    fun kept(c: Context): List<Triple<Reciter, Long, Int>> = Reciters.all.mapNotNull { r ->
        val dir = java.io.File(c.filesDir, "recitations/${r.folder}")
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".mp3") && f.length() > 0 } ?: return@mapNotNull null
        if (files.isEmpty()) null else Triple(r, files.sumOf { it.length() }, files.size)
    }

    fun delete(c: Context, r: Reciter) {
        java.io.File(c.filesDir, "recitations/${r.folder}").deleteRecursively()
        changes.value++
    }

    fun deleteAll(c: Context) {
        QuranAudio.clearStored(c)
        changes.value++
    }
}

class RecitationDownloadService : Service() {
    companion object {
        const val START = "com.kouwis.alzkr.recitation.START"
        const val PAUSE = "com.kouwis.alzkr.recitation.PAUSE"
        const val CANCEL = "com.kouwis.alzkr.recitation.CANCEL"
        private const val CHANNEL = "recitation_download"
        private const val ID = 7402
        private const val DONE_ID = 7403
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var work: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            START -> begin()
            PAUSE -> pause()
            CANCEL -> cancel()
            else -> if (work?.isActive != true) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun online(): Boolean {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun begin() {
        val j = RecitationDownloads.job ?: run { stopSelf(); return }
        val r = Reciters.byId(j.reciterId)
        foreground(RecitationDownloads.progress.value ?: DownloadProgress(j.reciterId, j.label, 0, j.verses.size, 0))
        work?.cancel()
        work = scope.launch {
            val todo = j.verses.filter { (s, a) -> Reciters.has(r, s) && !QuranAudio.kept(this@RecitationDownloadService, r, s, a) }
            val done = AtomicInteger(j.verses.size - todo.size)
            val failed = AtomicInteger(0)
            val missing = AtomicInteger(0)
            val bytes = AtomicLong(0)
            var waiting = false
            fun publish() {
                val p = DownloadProgress(j.reciterId, j.label, done.get(), j.verses.size, bytes.get(), waiting = waiting, failed = failed.get(), missing = missing.get())
                RecitationDownloads.progress.value = p
                notifyProgress(p)
            }
            publish()
            val queue = ConcurrentLinkedQueue(todo)
            coroutineScope {
                repeat(3) {
                    launch {
                        while (isActive) {
                            val (s, a) = queue.poll() ?: break
                            var f = QuranAudio.fetch(this@RecitationDownloadService, r, s, a)
                            // no internet: wait for it (the download goes on by itself)
                            while (f == null && isActive && !online()) {
                                waiting = true; publish()
                                delay(5_000)
                                if (online()) { waiting = false; f = QuranAudio.fetch(this@RecitationDownloadService, r, s, a) }
                            }
                            waiting = false
                            when {
                                f != null -> bytes.addAndGet(f.length())
                                QuranAudio.isMissing(r, s, a) -> missing.incrementAndGet()
                                else -> failed.incrementAndGet()
                            }
                            done.incrementAndGet()
                            publish()
                        }
                    }
                }
            }
            if (!isActive) return@launch
            val end = DownloadProgress(j.reciterId, j.label, done.get(), j.verses.size, bytes.get(), failed = failed.get(), missing = missing.get(), finished = true)
            RecitationDownloads.progress.value = end
            RecitationDownloads.job = null
            RecitationDownloads.changes.value++
            ServiceCompat.stopForeground(this@RecitationDownloadService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            notifyDone(end, r)
            stopSelf()
        }
    }

    private fun pause() {
        work?.cancel(); work = null
        RecitationDownloads.progress.value?.let { p ->
            val q = p.copy(paused = true, waiting = false)
            RecitationDownloads.progress.value = q
            runCatching { getSystemService(NotificationManager::class.java).notify(ID, build(q)) }
        }
        RecitationDownloads.changes.value++
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
        stopSelf()
    }

    private fun cancel() {
        work?.cancel(); work = null
        RecitationDownloads.job = null
        RecitationDownloads.progress.value = null
        RecitationDownloads.changes.value++
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        runCatching { getSystemService(NotificationManager::class.java).cancel(ID) }
        stopSelf()
    }

    /** Android 15 lets a download run 6 hours a day: then it pauses, and goes on from the app. */
    override fun onTimeout(startId: Int, fgsType: Int) = pause()

    private fun channel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, t("تحميل التلاوة"), NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        }
    }

    private fun pending(action: String, code: Int) = PendingIntent.getService(
        this, code, Intent(this, RecitationDownloadService::class.java).setAction(action), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun open() = PendingIntent.getActivity(
        this, 75, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE,
    )

    private fun build(p: DownloadProgress): android.app.Notification {
        channel()
        val r = Reciters.byId(p.reciterId)
        val pct = (p.fraction * 100).toInt()
        val text = when {
            p.paused -> t("متوقف مؤقتًا · {0} من {1} آية", ArabicText.num(p.done), ArabicText.num(p.total))
            p.waiting -> t("في انتظار الاتصال بالإنترنت")
            else -> t("{0} من {1} آية · {2}٪", ArabicText.num(p.done), ArabicText.num(p.total), ArabicText.num(pct))
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(t("تحميل {0} · {1}", p.label, r.name))
            .setContentText(text)
            .setProgress(p.total, p.done, false)
            .setOngoing(!p.paused).setOnlyAlertOnce(true)
            .setContentIntent(open())
            .apply {
                if (p.paused) addAction(0, t("متابعة"), pending(START, 11)) else addAction(0, t("إيقاف مؤقت"), pending(PAUSE, 12))
                addAction(0, t("إلغاء"), pending(CANCEL, 13))
            }
            .build()
    }

    private fun foreground(p: DownloadProgress) {
        ServiceCompat.startForeground(this, ID, build(p), if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0)
    }

    private var lastNotify = 0L
    private fun notifyProgress(p: DownloadProgress) {
        // not more than twice a second (the notification is not redrawn for every verse)
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastNotify < 500 && p.done < p.total) return
        lastNotify = now
        runCatching { getSystemService(NotificationManager::class.java).notify(ID, build(p)) }
    }

    private fun notifyDone(p: DownloadProgress, r: Reciter) {
        channel()
        val text = when {
            p.failed > 0 -> t("تعذّر تحميل {0} آية، أعد التحميل لإكمالها", ArabicText.num(p.failed))
            p.missing > 0 -> t("تُسمع الآن بدون إنترنت. {0} آية غير متوفرة بصوت هذا القارئ", ArabicText.num(p.missing))
            else -> t("تُسمع الآن بدون إنترنت")
        }
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(t("اكتمل تحميل {0} · {1}", p.label, r.name))
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(open())
            .build()
        runCatching { getSystemService(NotificationManager::class.java).notify(DONE_ID, n) }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
