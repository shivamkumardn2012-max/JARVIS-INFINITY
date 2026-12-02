package com.jarvis.infinity

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.security.KeyStore
import java.util.Locale
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class ChatActivity : Activity() {
    private lateinit var messages: LinearLayout
    private lateinit var prompt: EditText
    private lateinit var modeLabel: TextView
    private lateinit var sendButton: Button
    private lateinit var memoryButton: Button
    private val memoryPrefs by lazy { getSharedPreferences("jarvis_ai_memory_settings", MODE_PRIVATE) }
    private var selectedMode = "Gemini"
    private val executor = Executors.newSingleThreadExecutor()
    private var tts: TextToSpeech? = null
    private var lastAnswer = ""
    private val bg = Color.rgb(11, 16, 31)
    private val card = Color.rgb(24, 32, 52)
    private val accent = Color.rgb(94, 170, 255)
    private val prefs by lazy { getSharedPreferences("jarvis_ai_secure", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildChat()
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val lang = getSharedPreferences("jarvis_voice", MODE_PRIVATE).getString("language", "en-IN")
                tts?.language = if (lang == "hi-IN") Locale("hi", "IN") else Locale.US
            }
        }
        addMessage("JARVIS", "Namaste! Gemini aur ChatGPT dono modes available hain. Settings mein apni API key secure tarike se save karein. API usage par provider ke charges/limits lag sakte hain.", false)
        if (intent.getBooleanExtra(MainActivity.EXTRA_START_VOICE, false)) {
            window.decorView.post { startVoice() }
        }
    }

    private fun buildChat() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 14)
            setBackgroundColor(bg)
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val titleBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        titleBox.addView(TextView(this).apply { text = "JARVIS INFINITY"; textSize = 22f; setTextColor(Color.WHITE); setTypeface(null, 1) })
        titleBox.addView(TextView(this).apply { text = "AI CONVERSATION"; textSize = 11f; setTextColor(Color.LTGRAY) })
        val controls = Button(this).apply {
            text = "Controls"
            setOnClickListener {
                startActivity(Intent(this@ChatActivity, MainActivity::class.java).putExtra(MainActivity.EXTRA_SHOW_CONTROLS, true))
            }
        }
        val settings = Button(this).apply { text = "⚙ API Keys"; setOnClickListener { showApiSettings() } }
        memoryButton = Button(this).apply { setOnClickListener { showMemorySettings() } }
        refreshMemoryButton()
        val newChat = Button(this).apply { text = "＋ New"; setOnClickListener { messages.removeAllViews(); addMessage("JARVIS", "New chat shuru ho gayi.", false) } }
        top.addView(titleBox); top.addView(controls); top.addView(settings); top.addView(memoryButton); top.addView(newChat); root.addView(top)

        val modes = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 12, 0, 12) }
        modes.addView(Button(this).apply { text = "✦ Gemini"; setOnClickListener { setMode("Gemini") } }, LinearLayout.LayoutParams(0, -2, 1f))
        modes.addView(Button(this).apply { text = "◉ ChatGPT"; setOnClickListener { setMode("ChatGPT") } }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(modes)
        modeLabel = TextView(this).apply { textSize = 12f; setTextColor(accent); setPadding(4, 0, 4, 10) }
        root.addView(modeLabel); updateModeLabel()

        val scroll = ScrollView(this).apply { isFillViewport = true }
        messages = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(2, 6, 2, 12) }
        scroll.addView(messages); root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val composer = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 8, 0, 0) }
        prompt = EditText(this).apply {
            hint = "Message JARVIS..."; setTextColor(Color.WHITE); setHintTextColor(Color.LTGRAY)
            setPadding(14, 8, 14, 8); setBackgroundColor(card); minLines = 1; maxLines = 4
        }
        val mic = Button(this).apply { text = "🎙"; setOnClickListener { startVoice() } }
        val speak = Button(this).apply { text = "🔊"; setOnClickListener {
            if (lastAnswer.isBlank()) Toast.makeText(this@ChatActivity, "Pehle JARVIS se ek jawab lein.", Toast.LENGTH_SHORT).show()
            else {
                val lang = getSharedPreferences("jarvis_voice", MODE_PRIVATE).getString("language", "en-IN")
                tts?.language = if (lang == "hi-IN") Locale("hi", "IN") else Locale.US
                tts?.speak(lastAnswer, TextToSpeech.QUEUE_FLUSH, null, "jarvis_ai_answer")
            }
        } }
        sendButton = Button(this).apply { text = "➤"; setOnClickListener { sendMessage() } }
        composer.addView(prompt, LinearLayout.LayoutParams(0, -2, 1f)); composer.addView(mic); composer.addView(speak); composer.addView(sendButton)
        root.addView(composer); setContentView(root)
    }

    private fun setMode(mode: String) {
        selectedMode = mode; updateModeLabel()
        Toast.makeText(this, "$mode mode selected", Toast.LENGTH_SHORT).show()
    }

    private fun updateModeLabel() {
        val key = if (selectedMode == "Gemini") "gemini_key" else "openai_key"
        modeLabel.text = "Selected AI: $selectedMode  •  " + if (prefs.contains(key)) "API key saved" else "API key required (⚙ API Keys)"
    }

    private fun showApiSettings() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 8, 24, 0) }
        val gemini = EditText(this).apply {
            hint = "Gemini API key"; inputType = 129
            setText(decrypt(prefs.getString("gemini_key", null)))
        }
        val openai = EditText(this).apply {
            hint = "OpenAI API key"; inputType = 129
            setText(decrypt(prefs.getString("openai_key", null)))
        }
        box.addView(TextView(this).apply { text = "Keys device par encrypted form mein save hongi. API key kisi ke saath share na karein."; setTextColor(Color.DKGRAY) })
        box.addView(gemini); box.addView(openai)
        AlertDialog.Builder(this).setTitle("AI API Settings").setView(box)
            .setPositiveButton("Save") { _, _ ->
                saveSecret("gemini_key", gemini.text.toString().trim())
                saveSecret("openai_key", openai.text.toString().trim())
                updateModeLabel()
                Toast.makeText(this, "API settings saved on this device.", Toast.LENGTH_LONG).show()
            }
            .setNeutralButton("Clear keys") { _, _ ->
                prefs.edit().remove("gemini_key").remove("openai_key").apply()
                updateModeLabel()
                Toast.makeText(this, "Saved API keys cleared.", Toast.LENGTH_SHORT).show()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun saveSecret(name: String, value: String) {
        if (value.isBlank()) { prefs.edit().remove(name).apply(); return }
        val encrypted = encrypt(value) ?: throw IllegalStateException("Secure storage unavailable")
        prefs.edit().putString(name, encrypted).apply()
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun secretKey(): SecretKey {
        val store = keyStore()
        val existing = store.getKey("jarvis_ai_aes", null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance("AES", "AndroidKeyStore")
        generator.init(android.security.keystore.KeyGenParameterSpec.Builder(
            "jarvis_ai_aes",
            android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return generator.generateKey()
    }

    private fun encrypt(value: String): String? = try {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    } catch (_: Exception) { null }

    private fun decrypt(value: String?): String = try {
        if (value.isNullOrBlank()) "" else {
            val raw = Base64.decode(value, Base64.NO_WRAP)
            val iv = raw.copyOfRange(0, 12)
            val encrypted = raw.copyOfRange(12, raw.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }
    } catch (_: Exception) { "" }


    private fun refreshMemoryButton() {
        memoryButton.text = if (memoryPrefs.getBoolean("enabled", false)) "🧠 Memory ON" else "🧠 Memory OFF"
    }

    private fun showMemorySettings() {
        val enabled = memoryPrefs.getBoolean("enabled", false)
        val options = if (enabled) arrayOf("Disable memory", "Clear saved memory") else arrayOf("Enable memory")
        AlertDialog.Builder(this).setTitle("JARVIS AI Memory")
            .setMessage("Memory is stored on this device in encrypted form. When enabled, recent saved conversation context may be included in future AI requests. You can disable or clear it anytime.")
            .setItems(options) { _, which ->
                if (!enabled && which == 0) memoryPrefs.edit().putBoolean("enabled", true).apply()
                else if (enabled && which == 0) memoryPrefs.edit().putBoolean("enabled", false).apply()
                else if (enabled && which == 1) {
                    memoryPrefs.edit().remove("saved_context").apply()
                    Toast.makeText(this, "Saved AI memory cleared.", Toast.LENGTH_SHORT).show()
                }
                refreshMemoryButton()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun readMemoryContext(): String {
        if (!memoryPrefs.getBoolean("enabled", false)) return ""
        val encrypted = memoryPrefs.getString("saved_context", null) ?: return ""
        return try {
            val array = JSONArray(decrypt(encrypted))
            val lines = mutableListOf<String>()
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                lines.add("User: " + item.optString("q") + "\\nJARVIS: " + item.optString("a"))
            }
            lines.joinToString("\\n")
        } catch (_: Exception) { "" }
    }

    private fun saveMemoryExchange(question: String, answer: String) {
        if (!memoryPrefs.getBoolean("enabled", false)) return
        try {
            val old = memoryPrefs.getString("saved_context", null)
            val array = if (old.isNullOrBlank()) JSONArray() else JSONArray(decrypt(old))
            array.put(JSONObject().put("q", question.take(500)).put("a", answer.take(900)))
            val trimmed = JSONArray()
            for (i in (array.length() - 8).coerceAtLeast(0) until array.length()) trimmed.put(array.getJSONObject(i))
            encrypt(trimmed.toString())?.let { memoryPrefs.edit().putString("saved_context", it).apply() }
        } catch (_: Exception) { }
    }

    private fun sendMessage() {
        if (!PrivacyDisclosure.hasConsent(this, "ai_cloud")) {
            PrivacyDisclosure.requireConsent(this, "ai_cloud", "AI provider data sharing", "When you send a message using Gemini or ChatGPT mode, the text you type is sent over the internet to the selected provider, Google Gemini or OpenAI, using the API key saved on this device. The provider processes the prompt under its own terms and privacy policy. Do not send passwords, private documents, personal identifiers or other sensitive information. API usage may incur charges.") { sendMessage() }
            return
        }
        val question = prompt.text.toString().trim()
        if (question.isEmpty()) return
        val keyName = if (selectedMode == "Gemini") "gemini_key" else "openai_key"
        val apiKey = decrypt(prefs.getString(keyName, null))
        addMessage("YOU", question, true); prompt.text.clear()
        if (apiKey.isBlank()) {
            addMessage("JARVIS", "Pehle ⚙ API Keys mein $selectedMode key save karein. API keys parent/guardian ki madad se official provider account se hi lein.", false)
            return
        }
        sendButton.isEnabled = false
        addMessage("JARVIS", "$selectedMode se jawab la raha hoon…", false)
        val memoryContext = readMemoryContext()
        val requestQuestion = if (memoryContext.isBlank()) question else "Relevant saved context:\\n" + memoryContext + "\\nCurrent question: " + question
        executor.execute {
            val answer = try {
                if (selectedMode == "Gemini") callGemini(apiKey, requestQuestion) else callOpenAi(apiKey, requestQuestion)
            } catch (e: Exception) {
                "Connection/API error: " + (e.message ?: "Unknown error") + ". Key, internet aur provider limits check karein."
            }
            saveMemoryExchange(question, answer)
            runOnUiThread {
                if (!isFinishing) {
                    val last = messages.getChildAt(messages.childCount - 1) as? LinearLayout
                    val body = last?.getChildAt(1) as? TextView
                    lastAnswer = answer
                    if (body != null && body.text.toString().contains("jawab la raha")) body.text = answer
                    else addMessage("JARVIS • $selectedMode", answer, false)
                    sendButton.isEnabled = true
                }
            }
        }
    }

    private fun callGemini(key: String, question: String): String {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=" + java.net.URLEncoder.encode(key, "UTF-8"))
        val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", question)))))
        val response = request(url, body, null)
        val candidates = response.optJSONArray("candidates")
        return candidates?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optString("text")
            ?: response.optJSONObject("error")?.optString("message") ?: "Gemini se readable response nahi mila."
    }

    private fun callOpenAi(key: String, question: String): String {
        val url = URL("https://api.openai.com/v1/chat/completions")
        val body = JSONObject().put("model", "gpt-4o-mini").put("messages", JSONArray()
            .put(JSONObject().put("role", "system").put("content", "You are JARVIS INFINITY, a helpful assistant. Reply clearly and safely."))
            .put(JSONObject().put("role", "user").put("content", question)))
        val response = request(url, body, key)
        return response.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
            ?: response.optJSONObject("error")?.optString("message") ?: "OpenAI se readable response nahi mila."
    }

    private fun request(url: URL, body: JSONObject, bearer: String?): JSONObject {
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 20000; readTimeout = 30000; doOutput = true
            setRequestProperty("Content-Type", "application/json")
            if (bearer != null) setRequestProperty("Authorization", "Bearer $bearer")
        }
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: "{}"
            val json = JSONObject(text)
            if (code !in 200..299) throw IllegalStateException(json.optJSONObject("error")?.optString("message") ?: "HTTP $code")
            return json
        } finally { connection.disconnect() }
    }

    private fun addMessage(sender: String, body: String, fromUser: Boolean) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(14, 10, 14, 10); setBackgroundColor(if (fromUser) Color.rgb(32, 64, 98) else card) }
        box.addView(TextView(this).apply { text = sender; textSize = 11f; setTextColor(accent); setTypeface(null, 1) })
        box.addView(TextView(this).apply { text = body; textSize = 15f; setTextColor(Color.WHITE); setPadding(0, 5, 0, 0) })
        messages.addView(box, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 6, 0, 10) })
    }

    override fun onDestroy() {
        tts?.shutdown()
        executor.shutdown()
        super.onDestroy()
    }

    private fun startVoice() {
        if (!PrivacyDisclosure.hasConsent(this, "speech_recognition")) {
            PrivacyDisclosure.requireConsent(
                this,
                "speech_recognition",
                "Speech recognition data sharing",
                "When you tap the microphone or start voice input, JARVIS asks Android's speech-recognition service to process the audio and return recognized text. That service may be provided by Google or another device provider and may process audio under its own terms and privacy policy. Do not speak passwords, payment details or other sensitive information. You can choose Not now to cancel."
            ) { startVoice() }
            return
        }
        try {
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                val language = getSharedPreferences("jarvis_voice", MODE_PRIVATE).getString("language", "en-IN") ?: "en-IN"
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your message in English")
            }
            startActivityForResult(i, 71)
        } catch (_: Exception) { Toast.makeText(this, "Voice recognition available nahi hai.", Toast.LENGTH_LONG).show() }
    }

    @Deprecated("Deprecated Android callback retained for compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 71 && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                val command = spoken.trim()
                val normalized = command.lowercase(Locale.ROOT)
                val deviceCommandPrefixes = listOf(
                    "back", "go back", "home", "go home", "go to home screen",
                    "recent apps", "show recent apps", "open recent apps",
                    "notifications", "show notifications", "open notifications",
                    "quick settings", "open quick settings", "show quick settings",
                    "lock screen", "lock phone", "screenshot", "take screenshot",
                    "scroll down", "page down", "scroll up", "page up",
                    "swipe up", "swipe down", "swipe left", "swipe right",
                    "tap ", "click ", "type ", "volume up", "volume down",
                    "increase volume", "decrease volume", "mute", "unmute"
                )
                val looksLikeDeviceCommand = deviceCommandPrefixes.any {
                    normalized == it || (it.endsWith(" ") && normalized.startsWith(it))
                }
                if (looksLikeDeviceCommand) {
                    val service = VoiceControlAccessibilityService.instance
                    val executed = service?.performVoiceCommand(command) == true
                    addMessage("JARVIS • DEVICE CONTROL",
                        if (executed) "Command executed: $command"
                        else "Command nahi chala. Check karein ki JARVIS Accessibility Service ON hai aur current screen us action ko support karti hai.",
                        false)
                } else {
                    prompt.setText(command)
                    sendMessage()
                }
            }
        }
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }
}
