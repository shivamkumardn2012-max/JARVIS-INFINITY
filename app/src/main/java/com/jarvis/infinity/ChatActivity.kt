package com.jarvis.infinity

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class ChatActivity : Activity() {
    private lateinit var messages: LinearLayout
    private lateinit var prompt: EditText
    private lateinit var modeLabel: TextView
    private var selectedMode = "Gemini"
    private val bg = Color.rgb(11, 16, 31)
    private val card = Color.rgb(24, 32, 52)
    private val accent = Color.rgb(94, 170, 255)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildChat()
        addMessage("JARVIS", "Namaste! Main JARVIS INFINITY hoon. Gemini aur ChatGPT style interface ready hai. AI answers ke liye API connection agle step mein add hoga.", false)
    }

    private fun buildChat() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 14)
            setBackgroundColor(bg)
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        titleBox.addView(TextView(this).apply { text = "JARVIS INFINITY"; textSize = 22f; setTextColor(Color.WHITE); setTypeface(null, 1) })
        titleBox.addView(TextView(this).apply { text = "AI CONVERSATION"; textSize = 11f; setTextColor(Color.LTGRAY) })
        val newChat = Button(this).apply { text = "＋ New"; setOnClickListener { messages.removeAllViews(); addMessage("JARVIS", "New chat shuru ho gayi. Aap kya poochna chahte hain?", false) } }
        top.addView(titleBox)
        top.addView(newChat)
        root.addView(top)

        val modes = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 12, 0, 12) }
        val gemini = Button(this).apply { text = "✦ Gemini"; setOnClickListener { setMode("Gemini") } }
        val chatgpt = Button(this).apply { text = "◉ ChatGPT"; setOnClickListener { setMode("ChatGPT") } }
        modes.addView(gemini, LinearLayout.LayoutParams(0, -2, 1f))
        modes.addView(chatgpt, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(modes)
        modeLabel = TextView(this).apply { text = "Selected AI: Gemini"; textSize = 12f; setTextColor(accent); setPadding(4, 0, 4, 10) }
        root.addView(modeLabel)

        val scroll = ScrollView(this).apply { isFillViewport = true }
        messages = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(2, 6, 2, 12) }
        scroll.addView(messages)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val suggestions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Explain a topic", "Write a message", "Brainstorm ideas").forEach { label ->
            val b = Button(this).apply {
                text = label
                textSize = 10f
                setOnClickListener { prompt.setText(label) }
            }
            suggestions.addView(b, LinearLayout.LayoutParams(0, -2, 1f))
        }
        root.addView(suggestions)

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 8, 0, 0)
        }
        prompt = EditText(this).apply {
            hint = "Message JARVIS..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            setPadding(14, 8, 14, 8)
            setBackgroundColor(card)
            minLines = 1
            maxLines = 4
        }
        val mic = Button(this).apply { text = "🎙"; setOnClickListener { startVoice() } }
        val send = Button(this).apply { text = "➤"; setOnClickListener { sendMessage() } }
        composer.addView(prompt, LinearLayout.LayoutParams(0, -2, 1f))
        composer.addView(mic)
        composer.addView(send)
        root.addView(composer)
        setContentView(root)
    }

    private fun setMode(mode: String) {
        selectedMode = mode
        modeLabel.text = "Selected AI: $mode  •  API connection not added yet"
        Toast.makeText(this, "$mode mode selected", Toast.LENGTH_SHORT).show()
    }

    private fun sendMessage() {
        val text = prompt.text.toString().trim()
        if (text.isEmpty()) return
        addMessage("YOU", text, true)
        prompt.text.clear()
        addMessage("JARVIS • $selectedMode", "Aapka message receive ho gaya. $selectedMode ka real AI response paane ke liye secure API connection configure karna baaki hai.", false)
    }

    private fun addMessage(sender: String, body: String, fromUser: Boolean) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14, 10, 14, 10)
            setBackgroundColor(if (fromUser) Color.rgb(32, 64, 98) else card)
        }
        val label = TextView(this).apply { text = sender; textSize = 11f; setTextColor(accent); setTypeface(null, 1) }
        val content = TextView(this).apply { text = body; textSize = 15f; setTextColor(Color.WHITE); setPadding(0, 5, 0, 0) }
        box.addView(label)
        box.addView(content)
        val params = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 6, 0, 10) }
        messages.addView(box, params)
    }

    private fun startVoice() {
        try {
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Apna message boliye")
            }
            startActivityForResult(i, 71)
        } catch (_: Exception) {
            Toast.makeText(this, "Voice recognition available nahi hai.", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Deprecated Android callback retained for compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 71 && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) { prompt.setText(spoken); sendMessage() }
        }
    }
}
