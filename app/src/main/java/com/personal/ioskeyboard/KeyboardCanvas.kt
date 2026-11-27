package com.personal.ioskeyboard

import android.content.Context
import android.graphics.*
import android.media.AudioManager
import android.media.ToneGenerator
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

sealed class KeyAction {
    data class Text(val value: String) : KeyAction()
    object Backspace : KeyAction()
    object Enter : KeyAction()
    object Space : KeyAction()
    object ToggleLanguage : KeyAction()
    object Emoji : KeyAction()
    object Voice : KeyAction()
    object Symbols : KeyAction()
}

class KeyboardCanvas(context: Context, private val dispatch: (KeyAction) -> Unit) : View(context) {
    var language = "en"
    var symbols = false
    var voiceActive = false
    var voiceLevel = 0f
    var voicePreview = ""
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tone = ToneGenerator(AudioManager.STREAM_SYSTEM, 30)
    private var pressed: Key? = null
    private var downX = 0f
    private var downY = 0f
    private data class Key(val label: String, val action: KeyAction, val row: Int, val index: Int)
    private val h = 49f
    private val gap = 5f
    private val en = listOf("QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM")
    private val bn = listOf("কখগঘঙচছজঝঞ", "টঠডঢণতথদধ", "নপফবভমযরল")
    private val sym = listOf("1234567890", "@#$%&-*+=", "()!?:;'/")

    override fun onMeasure(w: Int, hSpec: Int) {
        val desired = (16f + 3f * (h + 8f) + 48f + 24f).toInt()
        setMeasuredDimension(MeasureSpec.getSize(w), resolveSize(desired, hSpec))
    }

    private fun rows() = if (symbols) sym else if (language == "bn") bn else en

    override fun onDraw(c: Canvas) {
        c.drawColor(Color.rgb(218, 220, 226))
        val labels = rows()
        labels.forEachIndexed { r, row ->
            val kw = (width - 24f - gap * (row.length - 1)) / row.length
            row.forEachIndexed { i, ch ->
                val rect = RectF(12f + i * (kw + gap), 10f + r * (h + 8f), 12f + i * (kw + gap) + kw, 10f + r * (h + 8f) + h)
                p.color = if (pressed?.row == r && pressed?.index == i) Color.rgb(170, 198, 244) else Color.WHITE
                c.drawRoundRect(rect, 8f, 8f, p)
                p.color = Color.rgb(35, 36, 42); p.textAlign = Paint.Align.CENTER
                p.textSize = if (ch.code > 127) 22f else 23f
                c.drawText(ch.toString(), rect.centerX(), rect.centerY() + 8f, p)
                if (pressed?.row == r && pressed?.index == i) {
                    val bubble = RectF(rect.centerX() - 25, rect.top - 57, rect.centerX() + 25, rect.top - 7)
                    p.color = Color.WHITE; c.drawRoundRect(bubble, 10f, 10f, p)
                    p.color = Color.BLACK; p.textSize = 29f
                    c.drawText(ch.toString(), bubble.centerX(), bubble.centerY() + 9f, p)
                }
            }
        }
        val top = 10f + 3 * (h + 8f)
        val controls = listOf(
            Triple("123", .8f, KeyAction.Symbols), Triple("😊", .8f, KeyAction.Emoji),
            Triple(if (language == "en") "EN" else "বাংলা", 1f, KeyAction.ToggleLanguage),
            Triple("space", 2.1f, KeyAction.Space), Triple("🎙", .8f, KeyAction.Voice),
            Triple("⌫", .8f, KeyAction.Backspace), Triple("↵", .8f, KeyAction.Enter)
        )
        val unit = (width - 24f - gap * (controls.size - 1)) / controls.sumOf { it.second.toDouble() }.toFloat()
        var x = 12f
        controls.forEach { (label, factor, _) ->
            val w = unit * factor
            val rect = RectF(x, top, x + w, top + 46f)
            p.color = if (label == "space") Color.WHITE else Color.rgb(190, 194, 204)
            c.drawRoundRect(rect, 8f, 8f, p)
            p.color = Color.rgb(35, 36, 42); p.textAlign = Paint.Align.CENTER; p.textSize = 14f
            c.drawText(label, rect.centerX(), rect.centerY() + 5f, p)
            x += w + gap
        }
        if (voiceActive) {
            p.color = Color.rgb(40, 115, 235); p.textSize = 13f
            c.drawText("Listening… $voicePreview", width / 2f, height - 5f, p)
        }
    }

    private fun keyAt(x: Float, y: Float): Key? {
        val top = 10f
        val row = ((y - top) / (h + 8f)).toInt()
        if (row in 0..2) {
            val chars = rows()[row]
            val kw = (width - 24f - gap * (chars.length - 1)) / chars.length
            val approx = ((x - 12f) / (kw + gap)).toInt().coerceIn(0, chars.length - 1)
            // Adaptive hit testing prototype: resolve adjacent-key overlap by nearest key centre.
            val chosen = (max(0, approx - 1)..min(chars.length - 1, approx + 1)).minByOrNull { i ->
                abs(x - (12f + i * (kw + gap) + kw / 2f))
            } ?: approx
            return Key(chars[chosen].toString(), KeyAction.Text(chars[chosen].toString()), row, chosen)
        }
        val controlsTop = 10f + 3 * (h + 8f)
        if (y in controlsTop..(controlsTop + 50f)) {
            val controls = listOf(
                Triple("123", .8f, KeyAction.Symbols), Triple("😊", .8f, KeyAction.Emoji),
                Triple(if (language == "en") "EN" else "বাংলা", 1f, KeyAction.ToggleLanguage),
                Triple("space", 2.1f, KeyAction.Space), Triple("🎙", .8f, KeyAction.Voice),
                Triple("⌫", .8f, KeyAction.Backspace), Triple("↵", .8f, KeyAction.Enter)
            )
            val unit = (width - 24f - gap * (controls.size - 1)) / controls.sumOf { it.second.toDouble() }.toFloat()
            var left = 12f
            controls.forEach { (label, factor, action) ->
                val right = left + unit * factor
                if (x in left..right) return Key(label, action, 3, controls.indexOfFirst { it.first == label })
                left = right + gap
            }
        }
        return null
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                downX = e.x; downY = e.y; pressed = keyAt(e.x, e.y); invalidate(); return true
            }
            MotionEvent.ACTION_UP -> {
                keyAt(e.x, e.y)?.let { dispatch(it.action) }
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                try { tone.startTone(ToneGenerator.TONE_PROP_BEEP, 25) } catch (_: Exception) {}
                pressed = null; invalidate(); return true
            }
            MotionEvent.ACTION_CANCEL -> { pressed = null; invalidate(); return true }
        }
        return true
    }
}
