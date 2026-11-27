package com.personal.ioskeyboard

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 48, 32, 32)
            setBackgroundColor(0xFFF4F4F8.toInt())
        }
        root.addView(TextView(this).apply {
            text = "iOS Style Keyboard"
            textSize = 27f
            setTextColor(0xFF17171C.toInt())
        })
        root.addView(TextView(this).apply {
            text = "\nবাংলা + English • Voice typing • Emoji • Haptic • Smart touch\n\n১) Enable Keyboard চাপুন।\n২) তালিকা থেকে iOS Style Keyboard চালু করুন।\n৩) Select Keyboard চাপুন এবং এটি নির্বাচন করুন।"
            textSize = 16f
            setTextColor(0xFF42424A.toInt())
        })
        root.addView(Button(this).apply {
            text = "Enable Keyboard"
            setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        })
        root.addView(Button(this).apply {
            text = "Select Keyboard"
            setOnClickListener {
                (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
            }
        })
        setContentView(root)
    }
}
