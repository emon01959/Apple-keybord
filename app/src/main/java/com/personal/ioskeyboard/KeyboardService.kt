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
import java.net.URLEncoder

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
                KeyAction.Gif -> openMediaSearch(false)
                KeyAction.Sticker -> openMediaSearch(true)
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

    private fun openMediaSearch(sticker: Boolean) {
        val query = if (sticker) "trending" else "trending"
        val url = "https://giphy.com/${if (sticker) "stickers" else "gifs"}/$query"
        try {
            val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "GIF/Sticker search could not open", Toast.LENGTH_SHORT).show()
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

/**
 * Avro-inspired Bengali phonetic transliterator.
 * Supports common digraphs, retroflex capitals, conjuncts, vowel matras,
 * independent vowels, punctuation and a practical high-frequency dictionary.
 * This is a local rule engine; it is not the full Gboard language model.
 */
private object BanglaPhonetic {
    private val dictionary = mapOf(
        "ami" to "আমি", "amra" to "আমরা", "amar" to "আমার", "amake" to "আমাকে",
        "tumi" to "তুমি", "tomar" to "তোমার", "tomake" to "তোমাকে", "apni" to "আপনি",
        "apnader" to "আপনাদের", "bangla" to "বাংলা", "banglay" to "বাংলায়",
        "bangladesh" to "বাংলাদেশ", "bhalo" to "ভালো", "valo" to "ভালো",
        "kemon" to "কেমন", "acho" to "আছো", "achi" to "আছি", "ache" to "আছে",
        "ki" to "কি", "keno" to "কেন", "kothay" to "কোথায়", "ekhane" to "এখানে",
        "dhonnobad" to "ধন্যবাদ", "shundor" to "সুন্দর", "sundor" to "সুন্দর",
        "onek" to "অনেক", "naam" to "নাম", "nam" to "নাম", "hobe" to "হবে",
        "korbo" to "করব", "koro" to "করো", "korte" to "করতে", "kore" to "করে",
        "chai" to "চাই", "daw" to "দাও", "dao" to "দাও", "theke" to "থেকে",
        "jodi" to "যদি", "na" to "না", "hya" to "হ্যাঁ", "ha" to "হ্যাঁ",
        "hoy" to "হয়", "hoye" to "হয়ে", "kaj" to "কাজ", "shob" to "সব",
        "sob" to "সব", "ekhon" to "এখন", "pore" to "পরে", "dhaka" to "ঢাকা",
        "khub" to "খুব", "bujhi" to "বুঝি", "bujhte" to "বুঝতে", "kotha" to "কথা",
        "bose" to "বসে", "boshe" to "বসে", "mon" to "মন", "bondhu" to "বন্ধু",
        "sonar" to "সোনার", "baro" to "বারো", "dekho" to "দেখো", "phone" to "ফোন",
        "fon" to "ফোন", "boi" to "বই", "pani" to "পানি", "manush" to "মানুষ",
        "shomoy" to "সময়", "somoy" to "সময়", "prothom" to "প্রথম",
        "assalamualaikum" to "আসসালামু আলাইকুম", "waalaikum" to "ওয়ালাইকুম"
    )

    private data class Rule(val latin: String, val bangla: String, val independent: String? = null)
    private val rules = listOf(
        Rule("kSh","ক্ষ"), Rule("ksh","ক্ষ"), Rule("kkh","ক্ষ"), Rule("jNG","জ্ঞ"),
        Rule("GNG","জ্ঞ"), Rule("ng","ং"), Rule("chh","ছ"), Rule("Ch","ছ"),
        Rule("kh","খ"), Rule("gh","ঘ"), Rule("ch","চ"), Rule("jh","ঝ"),
        Rule("Th","ঠ"), Rule("th","থ"), Rule("Dh","ঢ"), Rule("dh","ধ"),
        Rule("ph","ফ"), Rule("bh","ভ"), Rule("sh","শ"), Rule("Sh","ষ"),
        Rule("Ng","ঙ"), Rule("NG","ঞ"), Rule("rri","ৃ","ঋ"),
        Rule("aa","া","আ"), Rule("ii","ী","ঈ"), Rule("ee","ী","ঈ"),
        Rule("uu","ূ","ঊ"), Rule("oo","ূ","ঊ"), Rule("oi","ৈ","ঐ"),
        Rule("ou","ৌ","ঔ"), Rule("a","া","আ"), Rule("i","ি","ই"),
        Rule("u","ু","উ"), Rule("e","ে","এ"), Rule("o","ো","ও"),
        Rule("T","ট"), Rule("D","ড"), Rule("N","ণ"), Rule("R","ড়"),
        Rule("Rh","ঢ়"), Rule("z","য"), Rule("y","য়"), Rule("S","শ"),
        Rule("k","ক"), Rule("g","গ"), Rule("c","চ"), Rule("j","জ"),
        Rule("t","ত"), Rule("d","দ"), Rule("n","ন"), Rule("p","প"),
        Rule("f","ফ"), Rule("b","ব"), Rule("v","ভ"), Rule("m","ম"),
        Rule("r","র"), Rule("l","ল"), Rule("s","স"), Rule("h","হ"),
        Rule("w","ও"), Rule("q","ক"), Rule("x","ক্স")
    ).sortedByDescending { it.latin.length }

    fun convert(input: String): String {
        if (input.isEmpty()) return ""
        val exact = dictionary[input.lowercase()]
        if (exact != null) return exact
        val out = StringBuilder()
        var i = 0
        var previousWasConsonant = false
        while (i < input.length) {
            val ch = input[i]
            if (!ch.isLetter()) {
                when (ch) {
                    '.' -> out.append('।')
                    '^' -> out.append('ঁ')
                    ':' -> out.append('ঃ')
                    else -> out.append(ch)
                }
                previousWasConsonant = false
                i++
                continue
            }
            val rule = rules.firstOrNull { r ->
                i + r.latin.length <= input.length &&
                    input.regionMatches(i, r.latin, 0, r.latin.length, ignoreCase = false)
            }
            if (rule == null) {
                out.append(ch)
                previousWasConsonant = false
                i++
                continue
            }
            val isVowel = rule.independent != null
            if (isVowel) {
                if (previousWasConsonant) {
                    // Avro smart-O: inherent অ is silent after a consonant.
                    if (rule.latin == "o" || rule.latin == "a") {
                        if (rule.latin == "a") out.append(rule.bangla)
                    } else out.append(rule.bangla)
                } else out.append(rule.independent)
                previousWasConsonant = false
            } else {
                out.append(rule.bangla)
                previousWasConsonant = true
            }
            i += rule.latin.length
        }
        return out.toString()
    }
}
