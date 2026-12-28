package com.kouwis.alzkr.ui

import com.kouwis.alzkr.data.t
import android.content.Intent
import androidx.activity.compose.BackHandler
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.kouwis.alzkr.data.PageLine
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.layout.displayCutoutPadding
import com.kouwis.alzkr.data.AppFonts
import kotlinx.coroutines.delay
import com.kouwis.alzkr.data.AppPrefs
import com.kouwis.alzkr.data.ArabicText.num
import com.kouwis.alzkr.data.ArabicText.quranNum
import com.kouwis.alzkr.data.Prefs
import com.kouwis.alzkr.data.QuranData
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private fun parseKey(k: String?): Pair<Int, Int>? =
    k?.split(":")?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 }?.let { it[0] to it[1] }

@Composable
fun MushafScreen(
    q: QuranData,
    prefs: AppPrefs,
    store: Prefs,
    nav: Nav,
    startPage: Int,
    startVerse: String?,
    highlightStart: Boolean = false,
    khatma: Boolean = false,
) {
    // the ayah opened from favourites / bookmarks / search glows until the reader taps
    var focus by remember { mutableStateOf(if (highlightStart) startVerse else null) }
    val c = LocalColors.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val clipboard = LocalClipboardManager.current

    // Quran only on screen: keep it awake and hide the system bars while reading.
    DisposableEffect(view) {
        view.keepScreenOn = true
        val window = (view.context as? android.app.Activity)?.window
        val ctrl = window?.let { WindowCompat.getInsetsController(it, view) }
        ctrl?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctrl?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            view.keepScreenOn = false
            ctrl?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // opening at a verse only positions the reader there; selecting is a long-press
    var selected by remember { mutableStateOf<String?>(null) }
    // «المراجعة»: the verse whose words to review are being picked
    var picking by remember { mutableStateOf<String?>(null) }
    val mistakesMap = remember(prefs.mistakes) { prefs.mistakes.toMap() }
    var showLegend by remember { mutableStateOf(false) }
    LaunchedEffect(prefs.tajweedOn) { if (prefs.tajweedOn) com.kouwis.alzkr.data.TajweedFonts.prefetchAll(ctx) }
    var barsVisible by remember { mutableStateOf(false) }
    var barsTick by remember { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    // «التسميع»: the plain pages only, nothing beside them
    val tasmee = com.kouwis.alzkr.data.Tasmee.on
    val verseMode = prefs.verseMode && !tasmee
    // the tajweed mushaf is the 1421 print: its page breaks differ a little from the normal one
    val tj = q.tajweedReady(prefs.tajweedOn) && !verseMode && !tasmee
    var currentPage by remember {
        // opened at a verse: its page in the print being read
        mutableIntStateOf((parseKey(startVerse)?.let { (s, a) -> q.pageOf(s, a, tj) } ?: startPage).coerceIn(1, 604))
    }
    // page and ayah bookmarks are linked: an ayah mark lights the page's mark too
    val ayahsOnPage = remember(currentPage, tj) { q.versesOnPage(currentPage, tj).map { "${it.first}:${it.second}" }.toSet() }
    val pageMarked = "p:$currentPage" in prefs.bookmarks || ayahsOnPage.any { "a:$it" in prefs.bookmarks }

    // system bars come back together with our top bar, so it sits in its normal place
    LaunchedEffect(barsVisible) {
        val window = (view.context as? android.app.Activity)?.window ?: return@LaunchedEffect
        val ctrl = WindowCompat.getInsetsController(window, view)
        if (barsVisible) ctrl.show(WindowInsetsCompat.Type.systemBars()) else ctrl.hide(WindowInsetsCompat.Type.systemBars())
    }
    // leaving the mushaf always brings the phone's status and navigation bars back
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            val window = (view.context as? android.app.Activity)?.window
            if (window != null) WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars())
        }
    }
    // the top bar shows on tap and hides itself after a few seconds
    LaunchedEffect(barsVisible, barsTick) {
        if (barsVisible) {
            delay(3500)
            barsVisible = false
        }
    }
    val showBars = { barsVisible = true; barsTick++ }
    val onTap: () -> Unit = {
        when {
            selected != null -> selected = null
            focus != null -> focus = null
            barsVisible -> barsVisible = false
            else -> showBars()
        }
    }

    // a small, quiet note when you turn onto a page where a juz or a hizb begins
    var markNote by remember { mutableStateOf<String?>(null) }
    var noteTick by remember { mutableIntStateOf(0) }
    var firstPageSeen by remember { mutableStateOf(false) }
    LaunchedEffect(currentPage) {
        if (!firstPageSeen) firstPageSeen = true
        else if (!verseMode) {
            // only the start of a juz or a hizb (no quarters)
            val juz = q.meta.juz.firstOrNull { q.pageOf(it.s, it.a, tj) == currentPage }
            val hizb = q.meta.hizb.firstOrNull { q.pageOf(it.s, it.a, tj) == currentPage }
            val note = when {
                juz != null -> t("بداية الجزء {0}", quranNum(juz.n))
                hizb != null -> t("بداية الحزب {0}", quranNum(hizb.n))
                else -> null
            }
            if (note != null) { markNote = note; noteTick++ }
        }
    }
    LaunchedEffect(noteTick) {
        if (markNote != null) { delay(2600); markNote = null }
    }

    var readingStarted by remember { mutableStateOf(false) }
    LaunchedEffect(currentPage) {
        val first = q.versesOnPage(currentPage, tj).firstOrNull()
        val key = selected?.takeIf { it in ayahsOnPage }
            ?: first?.let { "${it.first}:${it.second}" } ?: ""
        // in «الخاتمة» only the khatma moves; «متابعة» and the recent places stay as they were
        if (khatma) {
            store.markWard(currentPage)
            if (com.kouwis.alzkr.data.Khatma.read(ctx, currentPage)) {
                Toast.makeText(ctx, t("بارك الله لك، أتممت ختم القرآن"), Toast.LENGTH_LONG).show()
            }
        } else store.markRead(currentPage, key, newSession = !readingStarted)
        readingStarted = true
    }

    val pageVerses = { pg: Int -> q.versesOnPage(pg, q.tajweedReady(prefs.tajweedOn)).map { "${it.first}:${it.second}" } }

    // listening: the verse heard glows and the mushaf turns to it
    val recitation by com.kouwis.alzkr.audio.QuranAudio.state.collectAsState()
    var follow by remember { mutableStateOf<Int?>(null) }
    var followKey by remember { mutableStateOf<String?>(null) }
    // each new verse heard brings the reader back to it, even onto the same page they wandered from
    var followTick by remember { mutableIntStateOf(0) }
    var pickReciter by remember { mutableStateOf(false) }
    // «تحميل التلاوة» (from «الاستماع»)
    var downloads by remember { mutableStateOf(false) }
    // «الاستماع»: nothing plays before the reader says what (the verse to start from, and the choice shown first)
    var listen by remember { mutableStateOf<Pair<String, ListenMode>?>(null) }
    var clearPage by remember { mutableStateOf(false) }
    // «التسميع»: the ear, and the page's words it lines what it hears up with
    val ear = remember { TasmeeEar(ctx.applicationContext) }
    val askMic = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) ear.start() else Toast.makeText(ctx, t("اسمح للتطبيق باستخدام الميكروفون"), Toast.LENGTH_LONG).show()
    }
    // the microphone closes when the mushaf is left, and when the app goes out of sight
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_STOP) ear.stop() }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs); ear.stop() }
    }
    LaunchedEffect(tasmee) {
        if (tasmee) { if (recitation != null) com.kouwis.alzkr.audio.QuranAudio.stop(ctx) } else ear.stop()
    }
    // «اختبار الحفظ»: the setup panel, the test going on, and its result
    var examSetup by remember { mutableStateOf(false) }
    val exam = com.kouwis.alzkr.data.Exam.session
    val question = exam?.current
    // the verses to recite now, and how many words each has (to know when they are all said)
    val examTargets = question?.targets?.toSet()
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { com.kouwis.alzkr.data.Exam.cancel(); com.kouwis.alzkr.data.Tasmee.endTest() }
    }
    fun listenNow() {
        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) ear.start()
        else askMic.launch(android.Manifest.permission.RECORD_AUDIO)
    }
    val tasmeeWords = remember(currentPage) { tasmeeWordsOf(q, currentPage) }
    // the word whose turn it is on this page (-1: the first not yet recited)
    var pointer by remember(currentPage) { mutableIntStateOf(-1) }
    // where this hearing started on the page, and how many of its words belong to pages already turned
    var hearingStart by remember { mutableIntStateOf(-1) }
    var skipHeard by remember { mutableIntStateOf(0) }
    // how many of this hearing's words are already judged, for the mistake tone
    var judged by remember { mutableIntStateOf(0) }
    ear.onNewHearing = { hearingStart = -1; skipHeard = 0; judged = 0 }
    val tone = remember { runCatching { android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 55) }.getOrNull() }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { tone?.release() } }
    var lastTone by remember { mutableStateOf(0L) }
    val tasmeeDone = { k: Int -> tasmeeWords[k].wi in com.kouwis.alzkr.data.Tasmee.words(tasmeeWords[k].key) }
    fun turnFrom(): Int {
        // in a test the turn starts at the first word after the lit verse
        var p = when {
            pointer >= 0 -> pointer
            examTargets != null -> tasmeeWords.indexOfFirst { it.key in examTargets }.let { if (it < 0) tasmeeWords.size else it }
            else -> 0
        }
        while (p < tasmeeWords.size && tasmeeDone(p)) p++
        return p
    }
    fun wordsOf(key: String): Int = parseKey(key)?.let { (s, a) -> q.simple(s, a).split(' ').count { it.isNotBlank() } } ?: 0
    // a question recited to its end: on to the next one, or the result after the last
    var advancing by remember { mutableStateOf(false) }
    fun checkQuestion() {
        val qn = com.kouwis.alzkr.data.Exam.session?.current ?: return
        if (qn.finished) return
        val all = qn.targets.all { k -> val n = wordsOf(k); (0 until n).all { it in com.kouwis.alzkr.data.Tasmee.words(k) } }
        if (all) { qn.finished = true; advancing = true }
    }
    fun markWords(range: Iterable<Int>) {
        // each word shown; a verse's number shows with its last word
        val marks = range.filter { it in tasmeeWords.indices }.flatMap { k ->
            val w = tasmeeWords[k]
            if (w.wi + 1 == w.count) listOf(w.key to w.wi, w.key to w.count) else listOf(w.key to w.wi)
        }
        com.kouwis.alzkr.data.Tasmee.mark(ctx, marks)
    }
    // the page recited to its end: on to the next, and the listening goes on there
    fun pageEnded(heardUsed: Int) {
        if (examTargets != null) {
            checkQuestion()
            // the verses to recite go on over the page
            val qn = com.kouwis.alzkr.data.Exam.session?.current
            if (qn != null && !qn.finished && turnFrom() >= tasmeeWords.size && currentPage < 604) {
                skipHeard += heardUsed
                hearingStart = -1; judged = 0
                follow = currentPage + 1; followTick++
            }
            return
        }
        if (tasmeeWords.isNotEmpty() && tasmeeWords.indices.all(tasmeeDone) && currentPage < 604) {
            skipHeard += heardUsed
            hearingStart = -1; judged = 0
            follow = currentPage + 1; followTick++
        }
    }
    ear.onHeard = { guesses ->
        // in a test only the verses asked for can be recited (nothing after them), and nothing while moving on
        val words = if (examTargets != null) tasmeeWords.let { w ->
            val last = w.indexOfLast { it.key in examTargets }
            if (last >= 0) w.subList(0, last + 1) else w
        } else tasmeeWords
        if (words.isNotEmpty() && !advancing) {
            if (hearingStart < 0) hearingStart = turnFrom()
            // of the service's guesses, the one that goes furthest, word by word
            var best = hearingStart to 0
            var bestTokens: List<String> = emptyList()
            var bestPassed: List<Int> = emptyList()
            // only the service's best guess: its other guesses are often nearby words, and a word is
            // accepted only as it was truly said
            for (heard in guesses.take(1)) {
                val tokens = heard.drop(skipHeard).map { com.kouwis.alzkr.data.Tasmee.norm(it) }.filter { it.isNotEmpty() }
                if (tokens.isEmpty()) continue
                val passed = ArrayList<Int>()
                val r = com.kouwis.alzkr.data.Tasmee.follow(tokens, words, hearingStart, tasmeeDone, passed)
                if (r.first > best.first || bestTokens.isEmpty()) { best = r; bestTokens = tokens; bestPassed = passed }
            }
            // a short low tone for a word that was not the one whose turn it is (never for a right one);
            // the last word of a hearing still being heard may change, so it is judged once settled
            val settled = if (ear.final) bestTokens.size else bestTokens.size - 1
            val wrong = bestPassed.filter { it in judged until settled }
                .filterNot { com.kouwis.alzkr.data.Tasmee.repeated(bestTokens[it], words, best.first) }
            if (settled > judged) judged = settled
            val now = System.currentTimeMillis()
            if (wrong.isNotEmpty() && now - lastTone > 1200) {
                lastTone = now
                com.kouwis.alzkr.data.Exam.session?.current?.let { it.mistakes++ }
                runCatching { tone?.startTone(android.media.ToneGenerator.TONE_PROP_NACK, 180) }
            }
            if (best.first > hearingStart) {
                markWords(hearingStart until best.first)
                pointer = best.first
                pageEnded(best.second)
            }
        }
    }
    // «كلمة»: the word whose turn it is; «الآية»: the rest of its verse
    val hintWord = {
        val p = turnFrom()
        if (p < tasmeeWords.size) {
            com.kouwis.alzkr.data.Exam.session?.current?.let { it.hints++ }
            markWords(listOf(p)); pointer = p + 1; pageEnded(0)
        }
    }
    val hintVerse = {
        val p = turnFrom()
        if (p < tasmeeWords.size) {
            val key = tasmeeWords[p].key
            val end = (p until tasmeeWords.size).firstOrNull { tasmeeWords[it].key != key } ?: tasmeeWords.size
            com.kouwis.alzkr.data.Exam.session?.current?.let { it.hints++ }
            markWords(p until end); pointer = end; pageEnded(0)
        }
    }
    // each question: only its verse shown and lit, the page turned to it, a new hearing
    LaunchedEffect(exam, exam?.index) {
        val qn = question ?: run { com.kouwis.alzkr.data.Tasmee.endTest(); return@LaunchedEffect }
        val n = wordsOf(qn.key)
        com.kouwis.alzkr.data.Tasmee.beginTest(mapOf(qn.key to (0..n).toSet()), qn.key)
        pointer = -1; hearingStart = -1; skipHeard = 0; judged = 0
        val pg = q.pageOf(qn.s, qn.a)
        if (pg != currentPage) { follow = pg; followTick++ }
        if (ear.listening) { ear.stop(); ear.start() }
    }
    // the lit verse ends its page: the verses to recite are on the next one
    LaunchedEffect(currentPage, exam?.index, tasmeeWords) {
        val qn = question ?: return@LaunchedEffect
        if (currentPage == q.pageOf(qn.s, qn.a) && tasmeeWords.none { it.key in qn.targets } && currentPage < 604) {
            follow = currentPage + 1; followTick++
        }
    }
    LaunchedEffect(advancing) {
        if (!advancing) return@LaunchedEffect
        kotlinx.coroutines.delay(900)
        advancing = false
        val e = com.kouwis.alzkr.data.Exam.session ?: return@LaunchedEffect
        if (e.index + 1 < e.questions.size) e.index++ else { ear.stop(); com.kouwis.alzkr.data.Exam.finish(ctx) }
    }
    val skipQuestion = {
        val e = com.kouwis.alzkr.data.Exam.session
        val qn = e?.current
        if (e != null && qn != null && !advancing) {
            if (!qn.finished) { qn.skipped = true; qn.finished = true }
            if (e.index + 1 < e.questions.size) e.index++ else { ear.stop(); com.kouwis.alzkr.data.Exam.finish(ctx) }
        }
    }
    LaunchedEffect(Unit) { com.kouwis.alzkr.audio.QuranAudio.loadOptions(ctx) }
    val playing = recitation != null
    LaunchedEffect(playing) { if (playing) showBars() }
    LaunchedEffect(recitation?.s, recitation?.a) {
        val r = recitation ?: return@LaunchedEffect
        val key = "${r.s}:${r.a}"
        focus = key; followKey = key
        follow = q.pageOf(r.s, r.a, tj); followTick++
    }
    LaunchedEffect(Unit) {
        com.kouwis.alzkr.audio.QuranAudio.error.collect { msg ->
            if (msg != null) { Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show(); com.kouwis.alzkr.audio.QuranAudio.error.value = null }
        }
    }
    val listenFrom = { key: String ->
        parseKey(key)?.let { (s, a) -> com.kouwis.alzkr.audio.QuranAudio.play(ctx, s, a) }
        Unit
    }
    // the verse being recited stays lit while the recitation plays (a tap on the page does not clear it)
    val reciting = recitation?.let { "${it.s}:${it.a}" }
    Box(Modifier.fillMaxSize().background(c.paper)) {
        if (verseMode) CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            VerseList(
                q, prefs, selected ?: reciting ?: focus,
                // currentPage is a page of the print the pages view shows (normal or tajweed)
                startKey = selected ?: startVerse?.takeIf { it in pageVerses(currentPage) } ?: pageVerses(currentPage).firstOrNull() ?: "1:1",
                onVisibleVerse = { s, a -> currentPage = q.pageOf(s, a, q.tajweedReady(prefs.tajweedOn)) },
                onLongPress = { selected = it },
                onTap = onTap,
                follow = followKey,
            )
        } else {
            PagesPager(q, currentPage, selected, reciting ?: focus, prefs.bookmarks, tj, mistakesMap,
                follow = follow, followTick = followTick,
                onPage = { currentPage = it },
                onLongPressVerse = { selected = it },
                onTap = onTap,
            )
            AnimatedVisibility(
                visible = prefs.tafsirOn && !tasmee,
                enter = slideInVertically(tween(450)) { it } + fadeIn(tween(450)),
                exit = slideOutVertically(tween(350)) { it } + fadeOut(tween(350)),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                StudyPanel(q, currentPage, tj, true, false, selected, Modifier.align(Alignment.BottomCenter))
            }
        }

        AnimatedVisibility(
            visible = markNote != null && !barsVisible,
            enter = slideInVertically(tween(350)) { -it } + fadeIn(tween(350)),
            exit = slideOutVertically(tween(300)) { -it } + fadeOut(tween(300)),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 46.dp),
        ) {
            var shown by remember { mutableStateOf("") }
            markNote?.let { shown = it }
            Text(
                shown,
                color = Color.White,
                fontSize = 14.sp,
                fontFamily = AppFonts.naskhBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(c.primary.copy(alpha = 0.92f))
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }

        AnimatedVisibility(
            visible = barsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            TopBar(
                q, currentPage, verseMode, tj,
                pageBookmarked = pageMarked,
                onBookmarkPage = {
                    val wasOn = pageMarked
                    scope.launch { store.togglePageBookmark(currentPage, ayahsOnPage) }
                    Toast.makeText(ctx, if (wasOn) t("أُزيلت علامة الصفحة") else t("وُضعت علامة على صفحة {0}", quranNum(currentPage)), Toast.LENGTH_SHORT).show()
                    showBars()
                },
                onBack = { nav.back() },
                onToggleMode = { scope.launch { store.setVerseMode(!verseMode) }; showBars() },
                onTajweed = { showLegend = true },
                tajweedOn = prefs.tajweedOn && !verseMode,
                onSearch = { nav.go(Screen.Search) },
                onListen = { listen = (pageVerses(currentPage).firstOrNull() ?: "1:1") to ListenMode.Page; showBars() },
                tasmee = tasmee,
                onClearTasmee = { clearPage = true },
                khatma = khatma,
                onExam = { examSetup = true },
                exam = exam?.let { t("سؤال {0} من {1}", quranNum(it.index + 1), quranNum(it.questions.size)) to it.label },
                onEndExam = { ear.stop(); com.kouwis.alzkr.data.Exam.finish(ctx) },
            )
        }

        if (tasmee) TasmeeBar(q, currentPage, ear, onHintWord = hintWord, onHintVerse = hintVerse, onStart = { listenNow() },
            exam = exam, onNext = skipQuestion)
        if (examSetup) ExamSetupPanel(q, onClose = { examSetup = false }, onStart = { setup ->
            if (com.kouwis.alzkr.data.Exam.start(ctx, q, setup)) { examSetup = false; listenNow() }
            else Toast.makeText(ctx, t("النطاق صغير: اختر آيات أكثر"), Toast.LENGTH_LONG).show()
        })
        com.kouwis.alzkr.data.Exam.result?.let { r ->
            ExamResult(q, r, onClose = { com.kouwis.alzkr.data.Exam.result = null }, onAgain = { com.kouwis.alzkr.data.Exam.result = null; examSetup = true })
        }

        // the player comes and goes with the top bar (a tap on the page), so it never sits over the last lines;
        // touching it keeps it up
        var lastRec by remember { mutableStateOf(recitation) }
        recitation?.let { lastRec = it }
        AnimatedVisibility(
            visible = recitation != null && barsVisible && !tasmee,
            enter = slideInVertically(tween(300)) { it } + fadeIn(tween(300)),
            exit = slideOutVertically(tween(250)) { it } + fadeOut(tween(250)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            lastRec?.let { r ->
                QuranPlayerBar(q, r, onReciter = { pickReciter = true }, onOptions = { listen = "${r.s}:${r.a}" to ListenMode.Range },
                    modifier = Modifier.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                showBars()
                            }
                        }
                    })
            }
        }

        val sel = selected
        if (sel != null) {
            AyahActions(
                isFavorite = sel in prefs.favorites,
                isMistake = mistakesMap.containsKey(sel),
                onMistake = { picking = sel },
                isBookmarked = "a:$sel" in prefs.bookmarks,
                onBookmark = {
                    val wasOn = "a:$sel" in prefs.bookmarks
                    scope.launch { store.toggleBookmark("a:$sel") }
                    Toast.makeText(ctx, if (wasOn) t("أُزيلت علامة الآية") else t("وُضعت علامة على الآية"), Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = if (recitation != null && barsVisible) 150.dp else 28.dp),
                onListen = { listen = sel to ListenMode.Verse; selected = null },
                onFavorite = { scope.launch { store.toggleFavorite(sel) } },
                onTafsir = { dialog = t("التفسير الميسر") to sel },
                onTranslation = { dialog = t("الترجمة (English)") to sel },
                onCopy = {
                    verseText(q, sel)?.let {
                        clipboard.setText(AnnotatedString(it))
                        Toast.makeText(ctx, t("تم النسخ"), Toast.LENGTH_SHORT).show()
                    }
                },
                onShare = {
                    val text = verseText(q, sel) ?: return@AyahActions
                    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
                    ctx.startActivity(Intent.createChooser(send, t("مشاركة الآية")))
                },
            )
        }
    }

    if (showLegend) TajweedLegendDialog(onDismiss = { showLegend = false })
    if (pickReciter) ReciterPicker(onDismiss = { pickReciter = false })
    if (clearPage) {
        val keys = remember(currentPage) { q.versesOnPage(currentPage, false).map { "${it.first}:${it.second}" } }
        ConfirmDialog(
            title = t("مسح تسميع هذه الصفحة؟"),
            text = t("تعود كلمات الصفحة {0} باهتة لتسمّعها من جديد.", quranNum(currentPage)),
            confirm = t("مسح"),
            onConfirm = { com.kouwis.alzkr.data.Tasmee.clearVerses(ctx, keys); clearPage = false },
            onDismiss = { clearPage = false },
        )
    }
    listen?.let { (key, mode) ->
        ListenSheet(q, pageVerses(currentPage), key, mode, onReciter = { pickReciter = true }, onDismiss = { listen = null }, onDownload = { downloads = true })
    }
    if (downloads) DownloadSheet(q, currentPage, onReciter = { pickReciter = true }, onDismiss = { downloads = false })

    picking?.let { key ->
        val (s, a) = parseKey(key) ?: return@let
        MistakePicker(q, s, a, mistakesMap[key], onDismiss = { picking = null }, onSave = { words ->
            scope.launch { store.setMistake(key, words) }
            Toast.makeText(ctx, if (words == null) t("أُزيلت من المراجعة") else t("أُضيفت إلى المراجعة"), Toast.LENGTH_SHORT).show()
            picking = null
            selected = null
        })
    }

    dialog?.let { (title, key) ->
        val (s, a) = parseKey(key) ?: return@let
        val body = if (title == t("التفسير الميسر")) q.tafsirOf(s, a) else q.translationOf(s, a)
        AlertDialog(
            onDismissRequest = { dialog = null },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text(t("تم"), color = c.primary) } },
            title = { Text("$title · ${q.surahName(s)} ${quranNum(a)}", fontSize = 17.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    QuranVerse(q, s, a, fontSize = 22.sp, color = c.primary)
                    Text(
                        body.ifBlank { t("غير متوفر") },
                        fontSize = 15.sp, lineHeight = 26.sp, color = c.text,
                        modifier = Modifier.padding(top = 10.dp),
                        style = TextStyle(textDirection = if (title == t("التفسير الميسر")) TextDirection.Rtl else TextDirection.Ltr),
                    )
                }
            },
            containerColor = c.card,
        )
    }
}

private fun verseText(q: QuranData, key: String): String? {
    val (s, a) = parseKey(key) ?: return null
    return t("{0} ﴿{1}﴾\n[سورة {2}]", q.simple(s, a), quranNum(a), q.surahName(s))
}

@Composable
private fun PagesPager(
    q: QuranData,
    page: Int,
    selected: String?,
    focus: String?,
    bookmarks: List<String>,
    tajweed: Boolean,
    mistakes: Map<String, Set<Int>>,
    onPage: (Int) -> Unit,
    onLongPressVerse: (String) -> Unit,
    onTap: () -> Unit,
    follow: Int? = null,
    followTick: Int = 0,
    onBack: (() -> Unit)? = null,
) {
    // pages that carry a bookmark (the page itself, or an ayah on it) show a ribbon
    val marked = remember(bookmarks) {
        bookmarks.mapNotNull { b ->
            val parts = b.split(":")
            when {
                parts.size == 2 && parts[0] == "p" -> parts[1].toIntOrNull()
                parts.size == 3 && parts[0] == "a" -> {
                    val s = parts[1].toIntOrNull(); val a = parts[2].toIntOrNull()
                    if (s != null && a != null) runCatching { q.pageOf(s, a, tajweed) }.getOrNull() else null
                }
                else -> null
            }
        }.toSet()
    }
    val state = rememberPagerState(initialPage = page - 1) { 604 }
    LaunchedEffect(state) {
        androidx.compose.runtime.snapshotFlow { state.currentPage }.distinctUntilChanged().collect { onPage(it + 1) }
    }
    // the page of the verse being recited
    LaunchedEffect(follow, followTick) {
        val f = follow ?: return@LaunchedEffect
        if (state.currentPage != f - 1) state.animateScrollToPage(f - 1)
    }
    val landscape = LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp
    // the mushaf always turns its pages from right to left, whatever the interface language
    // the pages a juz, a hizb or a quarter starts on, and its name (shown in the gap while turning to it)
    val starts = remember(tajweed) {
        val m = HashMap<Int, String>()
        q.meta.rub.forEach { r ->
            val hizb = (r.n - 1) / 4 + 1
            m[q.pageOf(r.s, r.a, tajweed)] = when ((r.n - 1) % 4) {
                0 -> t("الحزب {0}", quranNum(hizb))
                1 -> t("ربع الحزب {0}", quranNum(hizb))
                2 -> t("نصف الحزب {0}", quranNum(hizb))
                else -> t("ثلاثة أرباع الحزب {0}", quranNum(hizb))
            }
        }
        q.meta.juz.forEach { j -> m[q.pageOf(j.s, j.a, tajweed)] = t("الجزء {0}", quranNum(j.n)) }
        m
    }
    val gutter = 64.dp
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
    BoxWithConstraints(Modifier.fillMaxSize().background(LocalColors.current.bg)) {
    val pageW = constraints.maxWidth.toFloat()
    val gapPx = with(androidx.compose.ui.platform.LocalDensity.current) { gutter.toPx() }
    HorizontalPager(state = state, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = 1, key = { it }, pageSpacing = if (landscape) 0.dp else gutter) { idx ->
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        val p = idx + 1
        // a verse that runs over two pages is lit on both
        val onPage = remember(p, tajweed) { q.versesOnPage(p, tajweed).map { "${it.first}:${it.second}" }.toSet() }
        val sel = selected?.takeIf { it in onPage }
        val foc = focus?.takeIf { it in onPage }
        if (landscape) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val w = maxWidth
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    MushafPageTall(q, p, sel, onLongPressVerse, onTap, w, foc, tajweed, mistakes)
                }
            }
        } else {
            MushafPage(
                q, p, sel, onLongPressVerse, onTap,
                Modifier.fillMaxSize().background(LocalColors.current.paper).pageEdges(p, LocalColors.current.dark, bookmarked = p in marked, ribbon = LocalColors.current.gold).displayCutoutPadding(),
                focus = foc,
                tajweed = tajweed,
                mistakes = mistakes,
                onBack = onBack,
            )
        }
    }
    }
    if (!landscape) SeamOrnament(state, starts, pageW, gapPx)
    }
    }
}

/**
 * While a page turns, the gap between the two pages: when the coming page starts a quarter, a
 * hizb or a juz, an ornament stands in the gap with its name (as the printed mushaf marks it).
 */
@Composable
private fun SeamOrnament(state: androidx.compose.foundation.pager.PagerState, starts: Map<Int, String>, pageW: Float, gapPx: Float) {
    val f = state.currentPageOffsetFraction
    if (kotlin.math.abs(f) < 0.001f) return
    val cur = state.currentPage
    val other = if (f > 0) cur + 1 else cur - 1
    val later = maxOf(cur, other) + 1 // the 1-based number of the later page of the two
    val label = starts[later] ?: return
    val step = pageW + gapPx
    // pages laid from the right (RTL): page i's right edge sits at W - (i - cur - f) * step
    val first = minOf(cur, other)
    val gapRight = pageW - ((first + 1 - cur - f) * step) + gapPx // the gap between first and first+1, in screen x from the left
    val centre = gapRight - gapPx / 2f
    if (centre < -gapPx || centre > pageW + gapPx) return
    val c = LocalColors.current
    val gold = c.gold
    val density = androidx.compose.ui.platform.LocalDensity.current
    val w = 58.dp; val h = 220.dp
    val wPx = with(density) { w.toPx() }
    // placed in screen x (left to right), whatever the direction around it
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.absoluteOffset { androidx.compose.ui.unit.IntOffset((centre - wPx / 2f).toInt(), 0) }
                .align(Alignment.CenterStart).size(w, h),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val W = size.width; val H = size.height
                val stroke = 1.6.dp.toPx()
                // an arch: pointed above and below, rounded sides, a stem at each end
                val body = androidx.compose.ui.graphics.Path().apply {
                    moveTo(W / 2f, H * 0.06f)
                    cubicTo(W * 0.62f, H * 0.12f, W, H * 0.14f, W, H * 0.26f)
                    lineTo(W, H * 0.74f)
                    cubicTo(W, H * 0.86f, W * 0.62f, H * 0.88f, W / 2f, H * 0.94f)
                    cubicTo(W * 0.38f, H * 0.88f, 0f, H * 0.86f, 0f, H * 0.74f)
                    lineTo(0f, H * 0.26f)
                    cubicTo(0f, H * 0.14f, W * 0.38f, H * 0.12f, W / 2f, H * 0.06f)
                    close()
                }
                drawPath(body, c.paper)
                drawPath(body, gold, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                // an inner line, and the stems
                val inset = 5.dp.toPx()
                val inner = androidx.compose.ui.graphics.Path().apply {
                    moveTo(W / 2f, H * 0.06f + inset * 1.6f)
                    cubicTo(W * 0.6f, H * 0.13f + inset, W - inset, H * 0.15f + inset, W - inset, H * 0.27f)
                    lineTo(W - inset, H * 0.73f)
                    cubicTo(W - inset, H * 0.85f - inset, W * 0.6f, H * 0.87f - inset, W / 2f, H * 0.94f - inset * 1.6f)
                    cubicTo(W * 0.4f, H * 0.87f - inset, inset, H * 0.85f - inset, inset, H * 0.73f)
                    lineTo(inset, H * 0.27f)
                    cubicTo(inset, H * 0.15f + inset, W * 0.4f, H * 0.13f + inset, W / 2f, H * 0.06f + inset * 1.6f)
                    close()
                }
                drawPath(inner, gold.copy(alpha = 0.55f), style = androidx.compose.ui.graphics.drawscope.Stroke(stroke * 0.7f))
                drawLine(gold, Offset(W / 2f, 0f), Offset(W / 2f, H * 0.06f), stroke)
                drawLine(gold, Offset(W / 2f, H * 0.94f), Offset(W / 2f, H), stroke)
                drawCircle(gold, 2.5.dp.toPx(), Offset(W / 2f, H * 0.03f))
                drawCircle(gold, 2.5.dp.toPx(), Offset(W / 2f, H * 0.97f))
            }
            // the name, one word to a line
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                label.split(' ').forEach { word ->
                    Text(word, color = gold, fontSize = 13.sp, lineHeight = 18.sp, fontFamily = AppFonts.naskhBold, maxLines = 1, softWrap = false)
                }
            }
        }
    }
    }
}

@Composable
private fun TopBar(
    q: QuranData,
    page: Int,
    verseMode: Boolean,
    tj: Boolean,
    pageBookmarked: Boolean,
    onBookmarkPage: () -> Unit,
    onBack: () -> Unit,
    onToggleMode: () -> Unit,
    onTajweed: () -> Unit,
    tajweedOn: Boolean = false,
    onSearch: () -> Unit = {},
    onListen: () -> Unit = {},
    tasmee: Boolean = false,
    onClearTasmee: () -> Unit = {},
    khatma: Boolean = false,
    onExam: () -> Unit = {},
    /** a test going on: «سؤال ٣ من ١٠» and its range */
    exam: Pair<String, String>? = null,
    onEndExam: () -> Unit = {},
) {
    val c = LocalColors.current
    Column(Modifier.fillMaxWidth().shadow(6.dp).background(c.card)) {
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(60.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).springClick(label = t("رجوع"), onClick = onBack), contentAlignment = Alignment.Center) {
                Icon(Ic.back, t("رجوع"), tint = c.text, modifier = Modifier.size(22.dp))
            }
            if (exam != null) Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(t("اختبار · {0}", exam.first), color = c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(exam.second, color = c.muted, fontSize = 11.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            } else Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(q.surahName(q.surahOfPage(page, tj)), color = c.text, fontSize = 18.sp, fontFamily = AppFonts.naskhBold, maxLines = 1)
                    // reading in «الخاتمة», not the ordinary reading
                    if (khatma) Text(
                        t("الخاتمة"), color = KhatmaGold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                        modifier = Modifier.padding(start = 8.dp).border(1.dp, KhatmaGold, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 1.dp),
                    )
                }
                Text(
                    t("صفحة {0} · الجزء {1} · الحزب {2}", quranNum(page), quranNum(q.juzOfPage(page, tj)), quranNum(q.hizbOfPage(page, tj))),
                    color = c.muted, fontSize = 11.sp, maxLines = 1,
                )
            }
            // in «التسميع» there is no listening: its place is «اختبار» (or «إنهاء» during one), then clearing the page
            if (tasmee) {
                val label = if (exam != null) t("إنهاء") else t("اختبار")
                Text(
                    label, color = KhatmaGold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(20.dp)).border(1.dp, KhatmaGold, RoundedCornerShape(20.dp))
                        .springClick(role = Role.Button, label = label) { if (exam != null) onEndExam() else onExam() }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                )
                if (exam == null) RoundIconButton(Ic.trash, t("مسح تسميع الصفحة"), onClearTasmee, tint = c.heart, size = 40.dp)
            } else RoundIconButton(Ic.headphones, t("استماع"), onListen, tint = c.primary, size = 40.dp)
            RoundIconButton(Ic.search, t("بحث"), onSearch, size = 40.dp)
            RoundIconButton(
                if (pageBookmarked) Ic.bookmarkFilled else Ic.bookmark,
                if (pageBookmarked) t("إزالة علامة الصفحة") else t("علامة على الصفحة"),
                onBookmarkPage, tint = if (pageBookmarked) c.gold else c.text, size = 40.dp, haptic = Haptic.Confirm,
            )
            if (tajweedOn) RoundIconButton(Ic.palette, t("دليل ألوان التجويد"), onTajweed, tint = c.primary, size = 40.dp)
            if (!tasmee) RoundIconButton(if (verseMode) Ic.page else Ic.lines, if (verseMode) t("وضع الصفحات") else t("وضع الآيات"), onToggleMode, size = 40.dp)
        }
    }
}

@Composable
private fun AyahActions(
    isFavorite: Boolean,
    isMistake: Boolean,
    onMistake: () -> Unit,
    isBookmarked: Boolean,
    onBookmark: () -> Unit,
    modifier: Modifier,
    onListen: () -> Unit,
    onFavorite: () -> Unit,
    onTafsir: () -> Unit,
    onTranslation: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
) {
    Row(
        modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF1E2A28))
            .padding(6.dp),
    ) {
        ActionItem(Ic.headphones, t("استماع"), Color(0xFFE9C77B), onListen)
        ActionItem(if (isBookmarked) Ic.bookmarkFilled else Ic.bookmark, t("علامة"), Color(0xFFE9C77B), onBookmark, Haptic.Confirm)
        ActionItem(Ic.pen, t("مراجعة"), if (isMistake) Color(0xFFF08C7E) else Color.White, onMistake)
        ActionItem(Ic.book, t("تفسير"), Color.White, onTafsir)
        ActionItem(Ic.copy, t("نسخ"), Color.White, onCopy)
        ActionItem(Ic.share, t("مشاركة"), Color.White, onShare)
    }
}

@Composable
private fun RowScope.ActionItem(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit, haptic: Haptic = Haptic.Tap) {
    Column(
        Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(12.dp)).springClick(haptic = haptic, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val pop = popScale(icon)
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp).graphicsLayer { scaleX = pop; scaleY = pop })
        Text(label, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

/**
 * Bottom panel with tafsir / translation of the open page. Collapsed it is just a
 * small bar; tap (or drag) it to slide it up, tap again to bring it down.
 */
@Composable
private fun StudyPanel(q: QuranData, page: Int, tj: Boolean, tafsir: Boolean, translation: Boolean, selected: String?, modifier: Modifier) {
    val c = LocalColors.current
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val maxH = with(density) { constraints.maxHeight.toFloat().toDp() }
        // three states: 0 = small floating bar, 1 = half screen, 2 = full screen
        var headerPx by remember { mutableIntStateOf(0) }
        val dividerColor = c.border
        val headerH = 64.dp // fixed: the bar always keeps the same shape
        var state by remember { mutableIntStateOf(0) }
        var dragOffset by remember { mutableFloatStateOf(0f) }
        LaunchedEffect(selected) { if (selected != null && state == 0) state = 1 }
        BackHandler(enabled = state > 0) { state = 0 }
        val stateH = when (state) { 0 -> headerH; 1 -> maxH * 0.58f; else -> maxH }
        val target = stateH - dragOffset.dp
        val anim = if (dragOffset == 0f) spring<androidx.compose.ui.unit.Dp>(dampingRatio = 0.82f, stiffness = 380f) else snap<androidx.compose.ui.unit.Dp>()
        val height by animateDpAsState(target.coerceIn(headerH, maxH), anim, label = "panel")
        // collapsed it floats above the bottom edge with rounded corners; open it spans the width
        val side by animateDpAsState(if (state == 0 && dragOffset == 0f) 14.dp else 0.dp, label = "side")
        val bottom by animateDpAsState(if (state == 0 && dragOffset == 0f) 22.dp else 0.dp, label = "bottom")
        val corner by animateDpAsState(if (state == 2) 0.dp else 24.dp, label = "corner")
        val bottomCorner by animateDpAsState(if (state == 0 && dragOffset == 0f) 24.dp else 0.dp, label = "bcorner")
        val expanded = state > 0
        val verses = remember(page, tj) { q.versesOnPage(page, tj) }
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        LaunchedEffect(selected, page) {
            val idx = verses.indexOfFirst { "${it.first}:${it.second}" == selected }
            if (idx >= 0) listState.animateScrollToItem(idx)
        }
        val shape = RoundedCornerShape(topStart = corner, topEnd = corner, bottomStart = bottomCorner, bottomEnd = bottomCorner)
        Column(
            modifier
                .padding(start = side, end = side, bottom = bottom)
                .then(if (state == 2) Modifier.statusBarsPadding() else Modifier)
                .fillMaxWidth()
                .height(height)
                .shadow(if (state == 0) 3.dp else 6.dp, shape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.18f))
                .clip(shape)
                .background(c.card)
                .border(1.dp, c.border, shape),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .springClick(label = if (expanded) t("تصغير") else t("فتح"), haptic = Haptic.Tick, pressedScale = 0.98f) { state = if (state == 0) 1 else 0 }
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                // pull up -> next state (bar, half, full screen); pull down -> previous
                                if (dragOffset < -40f) state = (state + 1).coerceAtMost(2)
                                else if (dragOffset > 40f) state = if (dragOffset > 260f) 0 else (state - 1).coerceAtLeast(0)
                                dragOffset = 0f
                            },
                            onDragCancel = { dragOffset = 0f },
                        ) { _, dy -> dragOffset += dy / density.density }
                    }
                    .height(headerH)
                    .drawBehind {
                        if (expanded) {
                            val y = size.height - 1.dp.toPx()
                            drawLine(dividerColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // small grip on top; the title row is centred in equal space above and below
                Box(Modifier.padding(top = 8.dp).width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.border))
                Row(
                    Modifier.fillMaxWidth().height(52.dp).padding(start = 20.dp, end = 16.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val title = when {
                        tafsir && translation -> t("التفسير والترجمة")
                        tafsir -> t("التفسير")
                        else -> t("الترجمة")
                    }
                    Text(t("{0} · صفحة {1}", title, quranNum(page)), color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (tafsir) Chip(t("الميسر"), c.primarySoft, c.primary)
                    if (translation) Chip("English", c.goldSoft, c.goldText)
                    val rot by animateFloatAsState(if (expanded) 180f else 0f, label = "chev")
                    Icon(Ic.up, null, tint = c.muted, modifier = Modifier.padding(start = 8.dp).size(20.dp).rotate(rot))
                }
            }
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
                items(verses, key = { "${it.first}:${it.second}" }) { (s, a) ->
                    val isSel = selected == "$s:$a"
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(if (isSel) c.highlight.copy(alpha = 0.5f) else Color.Transparent)
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Chip("${q.surahName(s)} · ${quranNum(a)}", c.chip, c.text)
                        QuranVerse(q, s, a, fontSize = 22.sp, color = c.primary)
                        if (tafsir) Labeled(t("التفسير"), c.primary, q.tafsirOf(s, a), rtl = true)
                        if (translation) Labeled(t("الترجمة"), c.goldText, q.translationOf(s, a), rtl = false)
                    }
                    HorizontalDivider(color = c.border.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
private fun Chip(text: String, bg: Color, fg: Color) {
    Text(
        text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(12.dp)).background(bg).padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

@Composable
private fun Labeled(label: String, accent: Color, body: String, rtl: Boolean) {
    val c = LocalColors.current
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(accent))
        Column(Modifier.padding(start = 10.dp)) {
            Text(label, color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                Text(
                    body.ifBlank { t("غير متوفر") }, color = c.text, fontSize = 15.sp, lineHeight = 26.sp,
                    textAlign = TextAlign.Start, modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** The words of a page to recite, in reading order (not the verse numbers). */
internal fun tasmeeWordsOf(q: QuranData, page: Int): List<com.kouwis.alzkr.data.Tasmee.Word> {
    val out = ArrayList<com.kouwis.alzkr.data.Tasmee.Word>()
    val nth = HashMap<String, Int>()
    val texts = HashMap<String, List<String>>()
    q.pages.getOrNull(page - 1)?.forEach { line ->
        if (line !is PageLine.Text) return@forEach
        line.words.forEach { wd ->
            val wi = nth.getOrPut(wd.key) { q.wordsBefore(page, wd.key, false) }
            nth[wd.key] = wi + 1
            val words = texts.getOrPut(wd.key) { q.simple(wd.surah, wd.ayah).split(' ').filter { it.isNotBlank() } }
            if (wi < words.size) {
                val bare = com.kouwis.alzkr.data.Tasmee.norm(words[wi])
                val alts = com.kouwis.alzkr.data.Tasmee.altsOf(wd.surah, wd.ayah, wi, bare) +
                    com.kouwis.alzkr.data.Tasmee.spellings(words[wi]).filter { it != bare }
                out += com.kouwis.alzkr.data.Tasmee.Word(wd.key, wi, bare, words.size, alts)
            }
        }
    }
    return out
}

/** «التسميع» at the foot of the page: the microphone, how much of the page is recited, start and stop. */
@Composable
private fun BoxScope.TasmeeBar(
    q: QuranData, page: Int, ear: TasmeeEar, onHintWord: () -> Unit, onHintVerse: () -> Unit, onStart: () -> Unit,
    exam: com.kouwis.alzkr.data.Exam.Session? = null, onNext: () -> Unit = {},
) {
    val c = LocalColors.current
    @Suppress("UNUSED_VARIABLE") val v = com.kouwis.alzkr.data.Tasmee.version
    val words = remember(page) { tasmeeWordsOf(q, page) }
    val pct = if (words.isEmpty()) 0 else words.count { it.wi in com.kouwis.alzkr.data.Tasmee.words(it.key) } * 100 / words.size
    val pulse by androidx.compose.animation.core.animateFloatAsState(if (ear.listening) 1f + ear.level * 0.35f else 1f, label = "mic")
    Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 18.dp)) {
    // help when the memory stops: the next word, or the rest of the verse
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        for ((label, act) in listOf(t("الكلمة التالية") to onHintWord, t("أظهر الآية") to onHintVerse)) Text(
            label, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
            modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xFF1C2541))
                .border(1.dp, Color(0xFF34405C), RoundedCornerShape(18.dp))
                .springClick(role = Role.Button, label = label) { act() }
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
    Row(
        Modifier
            .fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color(0xFF1C2541))
            .border(1.dp, Color(0xFF34405C), RoundedCornerShape(28.dp)).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // in a test the microphone itself starts and stops the listening (the button is «التالي»)
        Box(
            Modifier.size(38.dp).graphicsLayer { scaleX = pulse; scaleY = pulse }.clip(CircleShape).background(Color(0xFFD4B47A))
                .then(if (exam != null) Modifier.springClick(role = Role.Button, label = if (ear.listening) t("إيقاف") else t("ابدأ")) { if (ear.listening) ear.stop() else onStart() } else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Ic.mic, null, tint = Color(0xFF1A1508), modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(
                ear.problem ?: when {
                    exam != null -> if (ear.listening) t("أكمل بعد الآية المضيئة") else t("المس الميكروفون وأكمل")
                    ear.listening -> t("أسمعك… اقرأ من حفظك")
                    else -> t("اقرأ من حفظك")
                },
                color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, lineHeight = 18.sp,
            )
            Text(
                if (exam != null) t("سؤال {0} من {1} · صفحة {2}", quranNum(exam.index + 1), quranNum(exam.questions.size), quranNum(page))
                else t("صفحة {0} · سمّعت {1}٪", quranNum(page), quranNum(pct)),
                color = Color(0xFFB9C2D6), fontSize = 11.sp,
            )
        }
        if (exam != null) Text(
            t("التالي"), color = Color(0xFF1A1508), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xFFD4B47A))
                .springClick(role = Role.Button, label = t("التالي")) { onNext() }
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) else Text(
            if (ear.listening) t("إيقاف") else t("ابدأ"),
            color = if (ear.listening) Color.White else Color(0xFF1A1508), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(16.dp))
                .then(if (ear.listening) Modifier.border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(16.dp)) else Modifier.background(Color(0xFFD4B47A)))
                .springClick(role = Role.Button, label = if (ear.listening) t("إيقاف") else t("ابدأ")) { if (ear.listening) ear.stop() else onStart() }
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
    }
}

@Composable
private fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val c = LocalColors.current
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.card,
        title = { Text(title, color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
        text = { Text(text, color = c.muted, fontSize = 14.sp) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onConfirm) { Text(confirm, color = c.heart, fontWeight = FontWeight.Bold) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(t("إلغاء"), color = c.text) } },
    )
}

/** the khatma's mark: gold on the card and in the mushaf */
internal val KhatmaGold = androidx.compose.ui.graphics.Color(0xFFD4B47A)

/** «اختبار الحفظ»: what to be tested on, from the foot of the screen. */
@Composable
private fun BoxScope.ExamSetupPanel(q: QuranData, onClose: () -> Unit, onStart: (com.kouwis.alzkr.data.Exam.Setup) -> Unit) {
    val c = LocalColors.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var st by remember { mutableStateOf(com.kouwis.alzkr.data.Exam.loadSetup(ctx)) }
    val last = remember { com.kouwis.alzkr.data.Exam.lastResult(ctx) }
    val E = com.kouwis.alzkr.data.Exam.Scope.entries
    androidx.activity.compose.BackHandler(onBack = onClose)
    // the dimmed page behind: a tap closes the panel
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).pointerInput(Unit) { detectTapGestures { onClose() } })
    Column(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).background(c.card)
            .pointerInput(Unit) { detectTapGestures { } }
            .navigationBarsPadding().padding(horizontal = 22.dp).padding(top = 10.dp, bottom = 18.dp),
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).size(40.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(c.border))
        Spacer(Modifier.height(14.dp))
        Text(t("اختبار الحفظ"), color = c.text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        Text(t("تضيء آية عشوائية، وتكمل ما بعدها من حفظك"), color = c.muted, fontSize = 12.5.sp)
        Spacer(Modifier.height(16.dp))
        Text(t("من أين"), color = c.text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        ChoiceRow(listOf(t("سورة"), t("عدة سور"), t("آيات"), t("صفحات")), st.scope.ordinal) { st = st.copy(scope = E[it]) }
        Spacer(Modifier.height(12.dp))
        when (st.scope) {
            com.kouwis.alzkr.data.Exam.Scope.Surah ->
                ExamField(t("السورة"), Modifier.fillMaxWidth()) { SurahPick(q, st.surah) { st = st.copy(surah = it) } }
            com.kouwis.alzkr.data.Exam.Scope.Surahs -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ExamField(t("من"), Modifier.weight(1f)) { SurahPick(q, st.surah) { st = st.copy(surah = it) } }
                ExamField(t("إلى"), Modifier.weight(1f)) { SurahPick(q, st.toSurah) { st = st.copy(toSurah = it) } }
            }
            com.kouwis.alzkr.data.Exam.Scope.Ayat -> {
                val n = q.surahs[st.surah - 1].ayahs
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExamField(t("السورة"), Modifier.weight(1.4f)) { SurahPick(q, st.surah) { st = st.copy(surah = it, fromAyah = 1, toAyah = q.surahs[it - 1].ayahs) } }
                    ExamField(t("من آية"), Modifier.weight(1f)) { NumPick(st.fromAyah, 1, n) { st = st.copy(fromAyah = it) } }
                    ExamField(t("إلى آية"), Modifier.weight(1f)) { NumPick(st.toAyah, 1, n) { st = st.copy(toAyah = it) } }
                }
            }
            com.kouwis.alzkr.data.Exam.Scope.Pages -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ExamField(t("من صفحة"), Modifier.weight(1f)) { NumPick(st.fromPage, 1, 604) { st = st.copy(fromPage = it) } }
                ExamField(t("إلى صفحة"), Modifier.weight(1f)) { NumPick(st.toPage, 1, 604) { st = st.copy(toPage = it) } }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(t("عدد الأسئلة"), color = c.text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        val counts = listOf(5, 10, 20)
        ChoiceRow(counts.map { quranNum(it) }, counts.indexOf(st.count).coerceAtLeast(0)) { st = st.copy(count = counts[it]) }
        Spacer(Modifier.height(16.dp))
        Text(t("تُسمّع بعد كل آية"), color = c.text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        ChoiceRow(listOf(t("آية"), t("آيتين"), t("٣ آيات")), (st.after - 1).coerceIn(0, 2)) { st = st.copy(after = it + 1) }
        Spacer(Modifier.height(22.dp))
        Text(
            t("ابدأ الاختبار"), color = c.onPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(c.primary)
                .springClick(role = Role.Button, label = t("ابدأ الاختبار")) { onStart(st) }.padding(vertical = 14.dp),
        )
        if (last.isNotBlank()) Text(
            t("آخر اختبار: {0}", last), color = c.muted, fontSize = 12.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
    }
}

@Composable
private fun ChoiceRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val c = LocalColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, o ->
            val on = i == selected
            Text(
                o, color = if (on) c.onPrimary else c.text, fontSize = 13.5.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1,
                modifier = Modifier.clip(RoundedCornerShape(18.dp))
                    .then(if (on) Modifier.background(c.primary) else Modifier.border(1.dp, c.border, RoundedCornerShape(18.dp)))
                    .springClick(role = Role.Tab, haptic = Haptic.Tick, label = o) { onSelect(i) }
                    .padding(horizontal = 15.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun ExamField(label: String, modifier: Modifier, content: @Composable () -> Unit) {
    val c = LocalColors.current
    Column(modifier) {
        Text(label, color = c.muted, fontSize = 12.sp)
        Spacer(Modifier.height(5.dp))
        Box(
            Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(14.dp)).background(c.bg)
                .border(1.dp, c.border, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.CenterStart,
        ) { content() }
    }
}

@Composable
private fun SurahPick(q: QuranData, value: Int, onPick: (Int) -> Unit) {
    val c = LocalColors.current
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxSize().clickable { open = true }.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(q.surahName(value), color = c.text, fontSize = 17.sp, fontFamily = AppFonts.naskhBold, maxLines = 1, modifier = Modifier.weight(1f))
            Icon(Ic.chevronDown, null, tint = c.muted, modifier = Modifier.size(16.dp))
        }
        androidx.compose.material3.DropdownMenu(open, { open = false }, Modifier.heightIn(max = 360.dp).background(c.card)) {
            for (n in 1..114) androidx.compose.material3.DropdownMenuItem(
                text = { Text("${quranNum(n)}. ${q.surahName(n)}", color = c.text, fontSize = 15.sp) },
                onClick = { onPick(n); open = false },
            )
        }
    }
}

/** a number chosen with − and +, held to [min]..[max]; a tap on it lets it be typed */
@Composable
private fun NumPick(value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    val c = LocalColors.current
    var text by remember(value) { mutableStateOf(value.toString()) }
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clickable { onChange((value - 1).coerceAtLeast(min)) }, contentAlignment = Alignment.Center) {
            Text("−", color = c.muted, fontSize = 18.sp)
        }
        androidx.compose.foundation.text.BasicTextField(
            text, { v -> val d = v.filter { it.isDigit() }.take(3); text = d; d.toIntOrNull()?.let { onChange(it.coerceIn(min, max)) } },
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(color = c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(c.primary),
        )
        Box(Modifier.size(36.dp).clickable { onChange((value + 1).coerceAtMost(max)) }, contentAlignment = Alignment.Center) {
            Text("+", color = c.muted, fontSize = 18.sp)
        }
    }
}

/** the test's result: how many were right, mistakes, help taken, time, and each question */
@Composable
private fun ExamResult(q: QuranData, r: com.kouwis.alzkr.data.Exam.Session, onClose: () -> Unit, onAgain: () -> Unit) {
    val c = LocalColors.current
    androidx.activity.compose.BackHandler(onBack = onClose)
    Column(
        Modifier.fillMaxSize().background(c.bg).pointerInput(Unit) { detectTapGestures { } }
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 24.dp, bottom = 16.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.card).padding(vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(t("نتيجة الاختبار"), color = c.muted, fontSize = 14.sp)
            Text(t("{0} من {1}", quranNum(r.rightCount), quranNum(r.questions.size)), color = c.text, fontSize = 38.sp, fontWeight = FontWeight.Bold)
            Text(r.label, color = c.muted, fontSize = 12.5.sp)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                val sec = r.seconds
                for ((v, l) in listOf(
                    quranNum(r.questions.sumOf { it.mistakes }) to t("أخطاء"),
                    quranNum(r.questions.sumOf { it.hints }) to t("تلميحات"),
                    com.kouwis.alzkr.data.ArabicText.digitsOf("${sec / 60}:${(sec % 60).toString().padStart(2, '0')}") to t("الوقت"),
                )) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(v, color = c.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(l, color = c.muted, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        androidx.compose.foundation.lazy.LazyColumn(
            Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.card),
        ) {
            items(r.questions.size) { i ->
                val qn = r.questions[i]
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(24.dp).clip(CircleShape).background(if (qn.right) Color(0xFF2E7D4F).copy(alpha = 0.14f) else Color(0xFFB4532A).copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (qn.right) Icon(Ic.check, null, tint = Color(0xFF2E7D4F), modifier = Modifier.size(14.dp))
                        else Text("!", color = Color(0xFFB4532A), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("${q.surahName(qn.s)} ${quranNum(qn.a)}", color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    val note = when {
                        qn.skipped -> t("لم تُكمل")
                        qn.hints > 0 && qn.mistakes > 0 -> t("{0} أخطاء · {1} تلميحات", quranNum(qn.mistakes), quranNum(qn.hints))
                        qn.hints > 0 -> t("{0} تلميحات", quranNum(qn.hints))
                        qn.mistakes > 0 -> t("{0} أخطاء", quranNum(qn.mistakes))
                        !qn.finished -> t("لم تُكمل")
                        else -> ""
                    }
                    if (note.isNotEmpty()) Text(note, color = c.muted, fontSize = 12.sp)
                }
                if (i < r.questions.lastIndex) HorizontalDivider(color = c.border.copy(alpha = 0.6f), modifier = Modifier.padding(horizontal = 16.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                t("إنهاء"), color = c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).border(1.dp, c.border, RoundedCornerShape(24.dp))
                    .springClick(role = Role.Button, label = t("إنهاء")) { onClose() }.padding(vertical = 13.dp),
            )
            Text(
                t("اختبار جديد"), color = c.onPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(c.primary)
                    .springClick(role = Role.Button, label = t("اختبار جديد")) { onAgain() }.padding(vertical = 13.dp),
            )
        }
    }
}
