package com.knowra.feature.chat.presentation

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.knowra.core.common.model.VoiceLanguage
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/** Turns speech into text with the phone's own speech recognition. Use it on the main thread only. */
@Stable
class VoiceInput(
    private val context: Context,
    private val onResult: (String) -> Unit,
    private val onError: (String) -> Unit
) {
    var isListening by mutableStateOf(false)
        private set

    /** The microphone is off and the last words are still being worked out. */
    var isFinishing by mutableStateOf(false)
        private set
    var transcript by mutableStateOf("")
        private set

    /** Loudness of the voice, 0 to 1. */
    var level by mutableFloatStateOf(0f)
        private set

    private var recognizer: SpeechRecognizer? = null

    fun start(language: VoiceLanguage) {
        if (isListening) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Voice input isn't available on this phone. You can type your question instead.")
            return
        }
        transcript = ""
        isListening = true
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(Listener())
            startListening(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.locale().toLanguageTag())
            )
        }
    }

    /** Stops the microphone and waits for the final text. A second call gives up waiting. */
    fun stop() {
        if (!isListening) return
        if (isFinishing) {
            finish(transcript, "")
        } else {
            isFinishing = true
            level = 0f
            recognizer?.stopListening()
        }
    }

    fun cancel() {
        recognizer?.destroy()
        recognizer = null
        isListening = false
        isFinishing = false
        level = 0f
        transcript = ""
    }

    private fun finish(text: String, errorIfEmpty: String) {
        cancel()
        if (text.isNotBlank()) onResult(text.trim()) else if (errorIfEmpty.isNotEmpty()) onError(errorIfEmpty)
    }

    private inner class Listener : RecognitionListener {
        override fun onRmsChanged(rmsdB: Float) {
            // Android reports roughly -2 dB (silence) to 10 dB (loud speech).
            if (!isFinishing) level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            partialResults.bestText()?.let { transcript = it }
        }

        override fun onResults(results: Bundle?) {
            finish(results.bestText() ?: transcript, NOTHING_HEARD)
        }

        override fun onError(error: Int) {
            finish(transcript, voiceErrorMessage(error))
        }

        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}

private fun Bundle?.bestText(): String? =
    this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }

private const val NOTHING_HEARD = "I didn't catch that. Tap the microphone to try again."

internal const val MICROPHONE_DENIED =
    "Knowra needs the microphone to hear you. You can allow it in your phone's settings for Knowra."

internal fun voiceErrorMessage(error: Int): String = when (error) {
    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> NOTHING_HEARD
    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
        "Voice input needs an internet connection. Check your connection and try again."
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> MICROPHONE_DENIED
    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
        "Voice input isn't available in your phone's language yet."
    else -> "Voice input stopped working. Please try again."
}

/** Remembers a [VoiceInput] and returns it with an action that asks for the microphone, then listens. */
@Composable
fun rememberVoiceInput(
    language: VoiceLanguage,
    onResult: (String) -> Unit,
    onError: (String) -> Unit
): Pair<VoiceInput, () -> Unit> {
    val context = LocalContext.current
    val currentLanguage by rememberUpdatedState(language)
    val currentOnResult by rememberUpdatedState(onResult)
    val currentOnError by rememberUpdatedState(onError)
    val voiceInput = remember(context) { VoiceInput(context, { currentOnResult(it) }, { currentOnError(it) }) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) voiceInput.start(currentLanguage) else currentOnError(MICROPHONE_DENIED)
    }

    DisposableEffect(voiceInput) { onDispose { voiceInput.cancel() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { voiceInput.cancel() }

    return voiceInput to {
        val permission = Manifest.permission.RECORD_AUDIO
        if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
            voiceInput.start(currentLanguage)
        } else {
            permissionLauncher.launch(permission)
        }
    }
}
