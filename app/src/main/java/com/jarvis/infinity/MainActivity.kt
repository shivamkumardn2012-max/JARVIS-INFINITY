package com.jarvis.infinity

import android.app.Activity
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.graphics.Color
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private var tts: TextToSpeech? = null
    private lateinit var output: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = tts?.setLanguage(Locale("hi", "IN"))
                if (result == TextToSpeech.LANG_MISSING_DATA ||
                    result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.language = Locale.US
                }
            }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 48, 28, 28)
            setBackgroundColor(Color.rgb(12, 18, 35))
        }

        val title = TextView(this).apply {
            text = "JARVIS INFINITY"
            textSize = 28f
            setTextColor(Color.CYAN)
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "Your Personal Assistant"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        val input = EditText(this).apply {
            hint = "Type a command..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            setSingleLine(true)
        }

        output = TextView(this).apply {
            text = "Hello! Main JARVIS hoon. Help likhkar supported commands dekho."
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(8, 28, 8, 28)
        }

        val button = Button(this).apply {
            text = "EXECUTE"
            setOnClickListener {
                val command = input.text.toString().trim()
                if (command.isNotEmpty()) handleCommand(command)
            }
        }

        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(input)
        layout.addView(button)
        layout.addView(output)
        setContentView(layout)
    }

    private fun handleCommand(raw: String) {
        val command = raw.lowercase(Locale.ROOT)
        val reply: String

        when {
            command in listOf("hi", "hello", "hey", "नमस्ते", "हेलो") ->
                reply = "Namaste! Main JARVIS INFINITY hoon. Aapki kya madad karun?"

            command.contains("time") || command.contains("समय") ->
                reply = "Abhi samay hai " + SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())

            command.contains("date") || command.contains("तारीख") ->
                reply = "Aaj ki tareekh hai " + SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date())

            command == "help" || command.contains("commands") || command.contains("मदद") ->
                reply = "Abhi main ye commands samajh sakta hoon: hello, time, date, open settings, open youtube, open google."

            command.contains("open settings") || command.contains("सेटिंग") -> {
                reply = "Settings khol raha hoon."
                output.text = reply
                speak(reply)
                try {
                    startActivity(Intent(Settings.ACTION_SETTINGS))
                } catch (_: Exception) {
                    output.text = "Settings open nahi ho payi."
                }
                return
            }

            command.contains("open youtube") || command.contains("youtube kholo") -> {
                reply = "YouTube khol raha hoon."
                output.text = reply
                speak(reply)
                openWebPage("https://www.youtube.com")
                return
            }

            command.contains("open google") || command.contains("google kholo") -> {
                reply = "Google khol raha hoon."
                output.text = reply
                speak(reply)
                openWebPage("https://www.google.com")
                return
            }

            else -> reply = "Maaf kijiye, ye command abhi mujhe samajh nahi aayi. Supported commands dekhne ke liye Help likhiye."
        }

        output.text = reply
        speak(reply)
    }

    private fun openWebPage(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            output.text = "Link open nahi ho paya."
        }
    }

    private fun speak(message: String) {
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }
}
