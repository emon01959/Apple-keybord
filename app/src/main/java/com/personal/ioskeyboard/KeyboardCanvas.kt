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
    data class EmojiPick(val value: String) : KeyAction()
    object Backspace : KeyAction()
    object Enter : KeyAction()
    object Space : KeyAction()
    object ToggleLanguage : KeyAction()
    object Emoji : KeyAction()
    object Voice : KeyAction()\n    object Gif : KeyAction()\n    object Sticker : KeyAction()
    object Symbols : KeyAction()
}

class KeyboardCanvas(context: Context, private val dispatch: (KeyAction) -> Unit) : View(context) {
    var language = "en"
    var symbols = false
    var emojiMode = false
    var voiceActive = false
    var voiceLevel = 0f
    var voicePreview = ""
    var phoneticPreview = ""
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tone = ToneGenerator(AudioManager.STREAM_SYSTEM, 24)
    private var pressed: Key? = null
    private var pressScale = 1f
    private var downX = 0f
    private var downY = 0f
    private data class Key(val label: String, val action: KeyAction, val row: Int, val index: Int, val bounds: RectF)
    private val h = 47f
    private val gap = 5f
    private val en = listOf("QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM")
    private val sym = listOf("1234567890", "@#$%&-*+=", "()!?:;'/")
    private val emojis = listOf(
        "😀","😃","😄","😁","😆","😅","😂","🤣","🥲","😊",
        "😇","🙂","🙃","😉","😍","🥰","😘","😋","😎","🤩",
        "🤔","🫡","🤗","😭","🥺","😡","🤯","😴","🤒","🤧",
        "👍","👎","👏","🙌","🙏","💪","❤️","🧡","💛","💚",
        "💙","💜","🖤","🤍","🔥","✨","🎉","💯","🌹","🌸",
        "🌞","🌙","⭐","☀️","☁️","⚡","🍎","🍕","🍔","☕",
        "🐱","🐶","🦋","🌈","🚗","✈️","🏠","🎵","⚽","🎂"
    )

    override fun onMeasure(w: Int, hSpec: Int) {
        val desired = if (emojiMode) 270 else (14f + 3f * (h + 7f) + 47f + 20f + if (phoneticPreview.isNotEmpty()) 24f else 0f).toInt()
        setMeasuredDimension(MeasureSpec.getSize(w), resolveSize(desired, hSpec))
    }

    private fun rows() = if (symbols) sym else en

    override fun onDraw(c: Canvas) {
        c.drawColor(Color.rgb(218, 220, 226))
        if (emojiMode) {
            drawEmojiPanel(c)
            return
        }
        val labels = rows()
        val previewOffset = if (phoneticPreview.isNotEmpty()) 24f else 0f
        if (phoneticPreview.isNotEmpty()) {
            p.color = Color.rgb(65, 75, 95); p.textSize = 15f; p.textAlign = Paint.Align.CENTER
            c.drawText("বাংলা: $phoneticPreview", width / 2f, 19f, p)
        }
        labels.forEachIndexed { r, row ->
            val kw = (width - 24f - gap * (row.length - 1)) / row.length
            row.forEachIndexed { i, ch ->
                val rect = RectF(12f + i * (kw + gap), 10f + previewOffset + r * (h + 7f), 12f + i * (kw + gap) + kw, 10f + previewOffset + r * (h + 7f) + h)
                val isPressed = pressed?.row == r && pressed?.index == i
                p.color = if (isPressed) Color.rgb(169, 194, 235) else Color.WHITE
                val scale = if (isPressed) pressScale else 1f
                val cx = rect.centerX(); val cy = rect.centerY()
                c.save(); c.scale(scale, scale, cx, cy)
                c.drawRoundRect(rect, 9f, 9f, p)
                p.color = Color.rgb(35, 36, 42); p.textAlign = Paint.Align.CENTER; p.textSize = 22f
                c.drawText(ch.toString(), cx, cy + 8f, p)
                c.restore()
                if (isPressed) {
                    val bubble = RectF(cx - 25f, rect.top - 58f, cx + 25f, rect.top - 7f)
                    p.color = Color.WHITE; c.drawRoundRect(bubble, 11f, 11f, p)
                    p.color = Color.BLACK; p.textSize = 29f
                    c.drawText(ch.toString(), bubble.centerX(), bubble.centerY() + 9f, p)
                }
            }
        }
        drawControls(c, 10f + previewOffset + 3f * (h + 7f))
        if (voiceActive) {
            p.color = Color.rgb(40, 115, 235); p.textSize = 13f; p.textAlign = Paint.Align.CENTER
            c.drawText("Listening… $voicePreview", width / 2f, height - 4f, p)
        }
    }

    private fun drawControls(c: Canvas, top: Float) {
        val controls = listOf(
            Triple("123", .78f, KeyAction.Symbols), Triple("😊", .78f, KeyAction.Emoji),
            Triple(if (language == "en") "EN" else "বাংলা", 1.05f, KeyAction.ToggleLanguage),
            Triple("space", 2.0f, KeyAction.Space), Triple("🎙", .78f, KeyAction.Voice),
            Triple("⌫", .78f, KeyAction.Backspace), Triple("↵", .78f, KeyAction.Enter)
        )
        val unit = (width - 24f - gap * (controls.size - 1)) / controls.sumOf { it.second.toDouble() }.toFloat()
        var x = 12f
        controls.forEach { (label, factor, _) ->
            val w = unit * factor
            val rect = RectF(x, top, x + w, top + 44f)
            p.color = if (label == "space") Color.WHITE else Color.rgb(190, 194, 204)
            c.drawRoundRect(rect, 9f, 9f, p)
            p.color = Color.rgb(35, 36, 42); p.textAlign = Paint.Align.CENTER; p.textSize = 13f
            c.drawText(label, rect.centerX(), rect.centerY() + 5f, p)
            x += w + gap
        }
    }

    private fun drawEmojiPanel(c: Canvas) {
        p.color = Color.rgb(250, 250, 252); p.textAlign = Paint.Align.LEFT; p.textSize = 16f
        c.drawText("Emoji", 14f, 24f, p)
        p.textAlign = Paint.Align.RIGHT; p.textSize = 20f
        c.drawText("×", width - 16f, 25f, p)
        val cols = 10
        val cellW = width / cols.toFloat()
        val startY = 38f
        emojis.forEachIndexed { i, emoji ->
            val row = i / cols
            val col = i % cols
            val x = col * cellW + cellW / 2f
            val y = startY + row * 32f
            p.textAlign = Paint.Align.CENTER; p.textSize = 23f
            c.drawText(emoji, x, y + 20f, p)
        }
    }

    private fun keyAt(x: Float, y: Float): Key? {
        if (emojiMode) {
            if (y < 36f && x > width - 48f) return Key("×", KeyAction.Emoji, -1, -1, RectF(width - 48f, 0f, width.toFloat(), 36f))
            val cols = 10
            val cellW = width / cols.toFloat()
            val col = (x / cellW).toInt().coerceIn(0, cols - 1)
            val row = ((y - 38f) / 32f).toInt()
            val index = row * cols + col
            if (row >= 0 && index in emojis.indices) return Key(emojis[index], KeyAction.EmojiPick(emojis[index]), row, col, RectF(col*cellW,row*32f+38f,(col+1)*cellW,row*32f+70f))
            return null
        }
        val offset = if (phoneticPreview.isNotEmpty()) 24f else 0f
        val row = ((y - 10f - offset) / (h + 7f)).toInt()
        if (row in 0..2) {
            val chars = rows()[row]
            val kw = (width - 24f - gap * (chars.length - 1)) / chars.length
            val centers = chars.indices.map { 12f + it * (kw + gap) + kw / 2f }
            // Expand each key's touch region; overlaps are resolved by the nearest center.
            val nearest = centers.indices.minByOrNull { abs(x - centers[it]) } ?: 0
            if (abs(x - centers[nearest]) <= kw * .78f) {
                val left = 12f + nearest * (kw + gap)
                val rect = RectF(left, 10f + offset + row * (h + 7f), left + kw, 10f + offset + row * (h + 7f) + h)
                return Key(chars[nearest].toString(), KeyAction.Text(chars[nearest].toString()), row, nearest, rect)
            }
        }
        val top = 10f + offset + 3f * (h + 7f)
        if (y in top..(top + 48f)) {
            val controls = listOf(
                Triple("123", .78f, KeyAction.Symbols), Triple("😊", .78f, KeyAction.Emoji),
                Triple(if (language == "en") "EN" else "বাংলা", 1.05f, KeyAction.ToggleLanguage),
                Triple("space", 2.0f, KeyAction.Space), Triple("🎙", .78f, KeyAction.Voice),
                Triple("⌫", .78f, KeyAction.Backspace), Triple("↵", .78f, KeyAction.Enter)
            )
            val unit = (width - 24f - gap * (controls.size - 1)) / controls.sumOf { it.second.toDouble() }.toFloat()
            var left = 12f
            controls.forEachIndexed { index, item ->
                val right = left + unit * item.second
                if (x in (left - 5f)..(right + 5f)) return Key(item.first, item.third, 3, index, RectF(left, top, right, top + 44f))
                left = right + gap
            }
        }
        return null
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                downX = e.x; downY = e.y; pressed = keyAt(e.x, e.y)
                pressScale = 1.07f; invalidate(); return true
            }
            MotionEvent.ACTION_UP -> {
                keyAt(e.x, e.y)?.let { dispatch(it.action) }
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                try { tone.startTone(ToneGenerator.TONE_PROP_BEEP, 22) } catch (_: Exception) {}
                pressed = null; pressScale = 1f; invalidate(); return true
            }
            MotionEvent.ACTION_CANCEL -> { pressed = null; pressScale = 1f; invalidate(); return true }
        }
        return true
    }
}
