package com.kouwis.alzkr.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kouwis.alzkr.data.t

/**
 * The ear of «التسميع»: the phone's own speech service, in Arabic, listening without pause
 * (each pause in the reading ends a hearing and the next one starts at once). What it hears,
 * as it hears it, goes to [onHeard]; [onNewHearing] marks where a new hearing starts.
 */
class TasmeeEar(private val context: Context) {
    var listening by mutableStateOf(false)
        private set
    /** how loud the reader is now, 0..1, for the microphone's pulse */
    var level by mutableFloatStateOf(0f)
        private set
    var problem by mutableStateOf<String?>(null)
        private set

    /** what is heard: the service's guesses, best first, each as its words */
    var onHeard: (List<List<String>>) -> Unit = {}
    /** whether what [onHeard] last got is the hearing's final word (a partial one may still change its last word) */
    var final = false
        private set
    var onNewHearing: () -> Unit = {}

    private val main = Handler(Looper.getMainLooper())
    private var rec: SpeechRecognizer? = null

    // the phone's own Arabic model when it has one: it answers sooner than the network
    private var offline = true
    private var offlineMisses = 0
    private var speechSeen = false
    private var heardAny = false

    private fun intent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, offline)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-SA")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 15000L)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
    }

    fun available() = SpeechRecognizer.isRecognitionAvailable(context)

    fun start() {
        if (!available()) {
            problem = t("لا توجد خدمة للتعرّف على الكلام على هذا الجهاز")
            return
        }
        problem = null
        listening = true
        hear()
    }

    fun stop() {
        listening = false
        level = 0f
        main.removeCallbacksAndMessages(null)
        runCatching { rec?.cancel() }
        runCatching { rec?.destroy() }
        rec = null
    }

    private fun hear(fresh: Boolean = false) {
        if (!listening) return
        if (fresh || rec == null) {
            runCatching { rec?.destroy() }
            rec = runCatching { SpeechRecognizer.createSpeechRecognizer(context).apply { setRecognitionListener(listener) } }.getOrNull()
        }
        val r = rec ?: run { problem = t("تعذّر تشغيل التعرّف على الكلام"); stop(); return }
        onNewHearing()
        speechSeen = false; heardAny = false
        runCatching { r.startListening(intent()) }.onFailure { again(600, fresh = true) }
    }

    private fun again(ms: Long, fresh: Boolean = false) {
        main.removeCallbacksAndMessages(null)
        if (listening) main.postDelayed({ hear(fresh) }, ms)
    }

    private fun words(b: Bundle?): List<List<String>>? =
        b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.map { it.split(' ', '\n').filter { w -> w.isNotBlank() } }
            ?.filter { it.isNotEmpty() }?.takeIf { it.isNotEmpty() }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) { problem = null }
        override fun onBeginningOfSpeech() { speechSeen = true }
        override fun onRmsChanged(rmsdB: Float) { level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() { level = 0f }
        override fun onPartialResults(partialResults: Bundle?) { words(partialResults)?.let { heardAny = true; final = false; onHeard(it) } }
        override fun onEvent(eventType: Int, params: Bundle?) {}
        override fun onResults(results: Bundle?) {
            words(results)?.let { heardAny = true; final = true; onHeard(it) }
            if (heardAny) offlineMisses = 0
            again(80)
        }
        override fun onError(error: Int) {
            level = 0f
            when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> { problem = t("اسمح للتطبيق باستخدام الميكروفون"); stop() }
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> {
                    problem = t("التسميع يحتاج اتصالًا بالإنترنت، أو تنزيل العربية للتعرّف على الكلام دون اتصال")
                    again(2500)
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT -> again(500, fresh = true)
                12, 13 -> { offline = false; again(80) } // no Arabic on the phone itself: the network then
                else -> {
                    // the phone's own model heard speech twice and made nothing of it: use the network
                    if (offline && speechSeen && !heardAny && ++offlineMisses >= 2) offline = false
                    again(80) // nothing heard yet, or a pause: listen again
                }
            }
        }
    }
}
