package com.knowra.feature.chat.presentation

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.knowra.core.ai.contract.ResearchResponse
import com.knowra.core.datastore.UserPreferences
import com.knowra.feature.chat.domain.model.Message

/** Reads text aloud with the phone's own voice. Use it on the main thread only. */
class VoiceOutput(private val context: Context) {
    private class Speech(val text: String, val voice: UserPreferences, val onDone: () -> Unit, val onError: () -> Unit)

    private val mainThread = Handler(Looper.getMainLooper())
    private var engine: TextToSpeech? = null
    private var isReady = false
    private var current: Speech? = null
    private var speechNumber = 0

    /** Replaces anything being read. Calls exactly one of [onDone] and [onError], unless [stop] comes first. */
    fun speak(text: String, voice: UserPreferences, onDone: () -> Unit, onError: () -> Unit) {
        speechNumber++
        current = Speech(text, voice, onDone, onError)
        when {
            isReady -> startSpeaking()
            engine == null -> engine = TextToSpeech(context) { status -> mainThread.post { onEngineStarted(status) } }
        }
    }

    fun stop() {
        speechNumber++
        current = null
        engine?.stop()
    }

    fun release() {
        stop()
        engine?.shutdown()
        engine = null
        isReady = false
    }

    private fun onEngineStarted(status: Int) {
        val engine = engine ?: return
        if (status != TextToSpeech.SUCCESS) {
            // Forget the engine, so the next try starts a new one.
            engine.shutdown()
            this.engine = null
            finish(succeeded = false)
            return
        }
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        engine.setOnUtteranceProgressListener(Listener())
        isReady = true
        startSpeaking()
    }

    private fun startSpeaking() {
        val speech = current ?: return
        val hasVoice = engine?.setLanguage(speech.voice.voiceLanguage.locale())?.let { it >= TextToSpeech.LANG_AVAILABLE }
        if (hasVoice != true) {
            finish(succeeded = false)
            return
        }
        engine?.setSpeechRate(speech.voice.speechRate)
        engine?.setPitch(speech.voice.speechPitch)
        val parts = splitForSpeech(speech.text, TextToSpeech.getMaxSpeechInputLength() - 1)
        if (parts.isEmpty()) {
            finish(succeeded = true)
            return
        }
        parts.forEachIndexed { index, part ->
            val queueMode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val id = if (index == parts.lastIndex) "$speechNumber$LAST_PART" else "$speechNumber"
            if (engine?.speak(part, queueMode, null, id) != TextToSpeech.SUCCESS) {
                engine?.stop()
                finish(succeeded = false)
                return
            }
        }
    }

    private fun finish(succeeded: Boolean) {
        val speech = current ?: return
        current = null
        if (succeeded) speech.onDone() else speech.onError()
    }

    // Called on a background thread. Reports about replaced or stopped speech are ignored.
    private inner class Listener : UtteranceProgressListener() {
        override fun onStart(utteranceId: String) = Unit

        override fun onDone(utteranceId: String) {
            mainThread.post { if (utteranceId == "$speechNumber$LAST_PART") finish(succeeded = true) }
        }

        @Deprecated("Replaced by onError with an error code, which calls this one")
        override fun onError(utteranceId: String) {
            mainThread.post { if (utteranceId.removeSuffix(LAST_PART) == "$speechNumber") finish(succeeded = false) }
        }
    }

    private companion object {
        const val LAST_PART = "-last"
    }
}

/** Splits long text at sentence ends or spaces, because Android limits how much it reads at once. */
internal fun splitForSpeech(text: String, maxLength: Int): List<String> {
    val parts = mutableListOf<String>()
    var rest = text.trim()
    while (rest.length > maxLength) {
        val window = rest.take(maxLength)
        val sentenceEnd = window.lastIndexOfAny(listOf(". ", "? ", "! ", "। ", "\n"))
        val cut = when {
            sentenceEnd > 0 -> sentenceEnd + 1
            window.lastIndexOf(' ') > 0 -> window.lastIndexOf(' ')
            else -> maxLength
        }
        parts += rest.take(cut).trim()
        rest = rest.drop(cut).trim()
    }
    if (rest.isNotEmpty()) parts += rest
    return parts
}

/** Removes what sounds wrong when read aloud: Markdown signs, links and source numbers such as [1]. */
internal fun cleanForSpeech(text: String): String = text
    .replace(Regex("""\[([^\]]+)]\([^)]*\)"""), "$1")
    .replace(Regex("""\s*\[\d+(?:\s*,\s*\d+)*]"""), "")
    .replace(Regex("""https?://\S+"""), "")
    .replace(Regex("""(?m)^\s*(?:#{1,6}|[-*•])\s+"""), "")
    .replace(Regex("""\*\*|__|`"""), "")
    .trim()

/** In a spoken conversation only the direct answer is read. The details stay on the screen. */
internal fun Message.spokenAnswer(): String =
    cleanForSpeech(researchResponse?.directAnswer?.ifBlank { null } ?: content)

/** A briefing is meant to be heard, so its findings are read too. */
internal fun Message.briefingSpeech(): String = cleanForSpeech(
    researchResponse?.let { (listOf(it.directAnswer) + it.keyFindings).filter(String::isNotBlank).joinToString("\n") }
        ?.ifBlank { null } ?: content
)

/** Everything there is to read when someone taps "Read aloud". */
internal fun Message.fullSpeech(): String =
    cleanForSpeech(researchResponse?.let(ResearchResponse::readableText)?.ifBlank { null } ?: content)

private fun ResearchResponse.readableText(): String =
    (listOf(directAnswer, detailedExplanation) + keyFindings).filter { it.isNotBlank() }.joinToString("\n")

@Composable
fun rememberVoiceOutput(): VoiceOutput {
    val context = LocalContext.current.applicationContext
    val voiceOutput = remember(context) { VoiceOutput(context) }
    DisposableEffect(voiceOutput) { onDispose { voiceOutput.release() } }
    return voiceOutput
}
