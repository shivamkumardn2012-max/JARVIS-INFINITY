package com.jarvis.infinity

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.graphics.Color
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private lateinit var output: TextView
    private lateinit var input: EditText

    companion object {
        private const val REQUEST_MIC = 200
        private const val REQUEST_SPEECH = 201
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val hindi = tts?.setLanguage(Locale("hi", "IN"))
                if (hindi == TextToSpeech.LANG_MISSING_DATA ||
                    hindi == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale.US)
                }
                ttsReady = true
                speak("Namaste! Main JARVIS INFINITY hoon.")
            } else {
                Toast.makeText(this, "Text to speech engine start nahi hua. Phone ki Text-to-speech settings check karein.", Toast.LENGTH_LONG).show()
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
            text = "Voice Assistant • Hindi / English"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        input = EditText(this).apply {
            hint = "Type a command..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            setSingleLine(true)
        }

        output = TextView(this).apply {
            text = "Namaste! Main JARVIS hoon. Bolo ya command type karo."
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(8, 28, 8, 28)
        }

        val micButton = Button(this).apply {
            text = "🎤 SPEAK TO JARVIS"
            setOnClickListener { startVoiceInput() }
        }

        val button = Button(this).apply {
            text = "EXECUTE"
            setOnClickListener {
                val command = input.text.toString().trim()
                if (command.isNotEmpty()) handleCommand(command)
            }
        }

        val testVoiceButton = Button(this).apply {
            text = "🔊 TEST VOICE"
            setOnClickListener { speak("Namaste! JARVIS INFINITY ki voice kaam kar rahi hai.") }
        }

        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(micButton)
        layout.addView(input)
        layout.addView(button)
        layout.addView(testVoiceButton)
        layout.addView(output)
        setContentView(layout)
    }

    private fun startVoiceInput() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_MIC)
            return
        }
        launchSpeechRecognition()
    }

    private fun launchSpeechRecognition() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "JARVIS ko command boliye")
            }
            startActivityForResult(intent, REQUEST_SPEECH)
        } catch (_: Exception) {
            output.text = "Is device par voice recognition service available nahi hai."
            speak("Voice recognition service available nahi hai.")
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_MIC) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                launchSpeechRecognition()
            } else {
                output.text = "Voice input ke liye microphone permission zaroori hai."
            }
        }
    }

    @Deprecated("Deprecated in Android, retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_SPEECH && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                input.setText(spoken)
                handleCommand(spoken)
            } else {
                output.text = "Awaaz samajh nahi aayi. Dobara boliye."
            }
        }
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
        if (ttsReady) {
            tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
        } else {
            output.text = "$message\n\nVoice engine abhi ready nahi hai. TEST VOICE dabakar dobara try karein."
        }
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }
}
