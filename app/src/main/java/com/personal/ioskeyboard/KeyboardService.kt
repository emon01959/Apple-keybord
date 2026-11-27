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
    private var romanBuffer = ""
    var language = "en"

    override fun onCreateInputView(): View {
        keyboard = KeyboardCanvas(this) { action ->
            val ic = currentInputConnection
            when (action) {
                is KeyAction.Text -> {
                    if (language == "bn" && action.value.length == 1 && action.value[0].isLetter()) {
                        romanBuffer += action.value.lowercase()
                        ic?.setComposingText(BanglaPhonetic.convert(romanBuffer), 1)
                        keyboard?.phoneticPreview = BanglaPhonetic.convert(romanBuffer)
                    } else ic?.commitText(action.value, 1)
                    keyboard?.invalidate()
                }
                KeyAction.Backspace -> {
                    if (romanBuffer.isNotEmpty() && language == "bn") {
                        romanBuffer = romanBuffer.dropLast(1)
                        if (romanBuffer.isEmpty()) ic?.finishComposingText()
                        else ic?.setComposingText(BanglaPhonetic.convert(romanBuffer), 1)
                        keyboard?.phoneticPreview = BanglaPhonetic.convert(romanBuffer)
                    } else ic?.deleteSurroundingText(1, 0)
                    keyboard?.invalidate()
                }
                KeyAction.Enter -> { commitPhonetic(); ic?.sendKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_ENTER)) }
                KeyAction.Space -> { commitPhonetic(); ic?.commitText(" ", 1) }
                KeyAction.ToggleLanguage -> {
                    commitPhonetic()
                    language = if (language == "en") "bn" else "en"
                    keyboard?.language = language
                    keyboard?.invalidate()
                }
                KeyAction.Emoji -> { keyboard?.emojiMode = !(keyboard?.emojiMode ?: false); keyboard?.invalidate() }
                is KeyAction.EmojiPick -> ic?.commitText(action.value, 1)
                KeyAction.Voice -> startVoice()
                KeyAction.Symbols -> { keyboard?.symbols = !(keyboard?.symbols ?: false); keyboard?.invalidate() }
            }
        }
        keyboard?.language = language
        return keyboard!!
    }

    private fun commitPhonetic() {
        if (romanBuffer.isNotEmpty()) {
            currentInputConnection?.commitText(BanglaPhonetic.convert(romanBuffer), 1)
            romanBuffer = ""
            keyboard?.phoneticPreview = ""
        }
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
                    commitPhonetic()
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

private object BanglaPhonetic {
    private val words = mapOf(
        "ami" to "আমি", "tumi" to "তুমি", "apni" to "আপনি", "amra" to "আমরা",
        "bangla" to "বাংলা", "bangladesh" to "বাংলাদেশ", "bhalo" to "ভালো", "valo" to "ভালো",
        "kemon" to "কেমন", "acho" to "আছো", "achi" to "আছি", "ache" to "আছে",
        "ki" to "কি", "keno" to "কেন", "kothay" to "কোথায়", "ekhane" to "এখানে",
        "dhonnobad" to "ধন্যবাদ", "shundor" to "সুন্দর", "sundor" to "সুন্দর",
        "onek" to "অনেক", "amar" to "আমার", "tomar" to "তোমার", "naam" to "নাম",
        "nam" to "নাম", "hobe" to "হবে", "korbo" to "করব", "koro" to "করো",
        "korte" to "করতে", "chai" to "চাই", "daw" to "দাও", "dao" to "দাও",
        "theke" to "থেকে", "jodi" to "যদি", "na" to "না", "hya" to "হ্যাঁ",
        "ha" to "হ্যাঁ", "hoy" to "হয়", "hoye" to "হয়ে", "kaj" to "কাজ",
        "mobile" to "মোবাইল", "keyboard" to "কিবোর্ড", "shob" to "সব", "sob" to "সব",
        "ekhon" to "এখন", "pore" to "পরে", "please" to "প্লিজ", "dhaka" to "ঢাকা",
        "khub" to "খুব", "bujhi" to "বুঝি", "bujhte" to "বুঝতে", "kotha" to "কথা"
    )
    private val rules = listOf(
        "ksh" to "ক্ষ", "chh" to "ছ", "sh" to "শ", "kh" to "খ", "gh" to "ঘ",
        "ch" to "চ", "jh" to "ঝ", "th" to "থ", "dh" to "ধ", "ph" to "ফ",
        "bh" to "ভ", "ny" to "ঞ", "ng" to "ং", "ee" to "ী", "oo" to "ূ",
        "oi" to "ৈ", "ou" to "ৌ", "a" to "া", "i" to "ি", "u" to "ু",
        "e" to "ে", "o" to "ো", "k" to "ক", "g" to "গ", "c" to "চ",
        "j" to "জ", "t" to "ত", "d" to "দ", "n" to "ন", "p" to "প",
        "f" to "ফ", "b" to "ব", "v" to "ভ", "m" to "ম", "y" to "য়",
        "r" to "র", "l" to "ল", "s" to "স", "h" to "হ", "w" to "ও",
        "z" to "য", "q" to "ক", "x" to "ক্স"
    ).sortedByDescending { it.first.length }

    fun convert(input: String): String {
        words[input.lowercase()]?.let { return it }
        val out = StringBuilder()
        var i = 0
        while (i < input.length) {
            val match = rules.firstOrNull { (latin, _) ->
                i + latin.length <= input.length && input.regionMatches(i, latin, 0, latin.length, true)
            }
            if (match != null) { out.append(match.second); i += match.first.length }
            else { out.append(input[i]); i++ }
        }
        return out.toString()
    }
}
