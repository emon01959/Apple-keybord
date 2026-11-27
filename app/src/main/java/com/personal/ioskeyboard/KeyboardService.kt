package com.personal.ioskeyboard

import android.inputmethodservice.InputMethodService
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.View
import android.widget.Toast
import java.util.Locale

class KeyboardService : InputMethodService() {
    private var keyboard: KeyboardCanvas? = null
    private var speech: SpeechRecognizer? = null
    var language = "en"

    override fun onCreateInputView(): View {
        keyboard = KeyboardCanvas(this) { action ->
            when (action) {
                is KeyAction.Text -> currentInputConnection?.commitText(action.value, 1)
                KeyAction.Backspace -> currentInputConnection?.deleteSurroundingText(1, 0)
                KeyAction.Enter -> currentInputConnection?.sendKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_ENTER))
                KeyAction.Space -> currentInputConnection?.commitText(" ", 1)
                KeyAction.ToggleLanguage -> {
                    language = if (language == "en") "bn" else "en"
                    keyboard?.language = language
                    keyboard?.invalidate()
                }
                KeyAction.Emoji -> currentInputConnection?.commitText("😊", 1)
                KeyAction.Voice -> startVoice()
                KeyAction.Symbols -> { keyboard?.symbols = !(keyboard?.symbols ?: false); keyboard?.invalidate() }
            }
        }
        return keyboard!!
    }

    private fun startVoice() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Speech recognition unavailable", Toast.LENGTH_SHORT).show()
            return
        }
        speech?.destroy()
        speech = SpeechRecognizer.createSpeechRecognizer(this)
        speech?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { keyboard?.voiceActive = true; keyboard?.invalidate() }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) { keyboard?.voiceLevel = rmsdB; keyboard?.invalidate() }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { keyboard?.voiceActive = false; keyboard?.invalidate() }
            override fun onError(error: Int) { keyboard?.voiceActive = false; keyboard?.invalidate() }
            override fun onResults(results: Bundle?) {
                keyboard?.voiceActive = false
                results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let {
                    currentInputConnection?.commitText(it, 1)
                }
                keyboard?.invalidate()
            }
            override fun onPartialResults(partialResults: Bundle?) {
                keyboard?.voicePreview = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: ""
                keyboard?.invalidate()
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (language == "bn") "bn-BD" else Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        try { speech?.startListening(intent) } catch (_: Exception) {
            keyboard?.voiceActive = false
            Toast.makeText(this, "Voice input could not start", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        speech?.destroy()
        speech = null
        super.onDestroy()
    }
}
