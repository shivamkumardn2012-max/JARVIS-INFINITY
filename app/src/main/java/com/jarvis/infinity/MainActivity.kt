package com.jarvis.infinity

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.CheckBox
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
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
    private var pendingEnableAssistant = false

    companion object {
        private const val REQUEST_MIC = 200
        private const val REQUEST_SPEECH = 201
        private const val REQUEST_OVERLAY = 202
        const val EXTRA_START_VOICE = "start_voice"
        const val EXTRA_SHOW_CONTROLS = "show_controls"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = tts?.setLanguage(Locale("hi", "IN"))
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale.US)
                }
                ttsReady = true
                speak("Namaste! Main JARVIS INFINITY hoon.")
            } else {
                Toast.makeText(this, "Text-to-speech engine available nahi hai.", Toast.LENGTH_LONG).show()
            }
        }
        if (intent.getBooleanExtra(EXTRA_START_VOICE, false)) {
            window.decorView.post { startVoiceInput() }
        }
    }

    private fun buildScreen() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 36, 28, 28)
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
            text = "Namaste! Hey JARVIS enable karo ya mic button dabao."
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(8, 22, 8, 22)
        }
        val helpButton = Button(this).apply {
            text = "❔ HELP & USER GUIDE • हिंदी / ENGLISH"
            setOnClickListener { startActivity(Intent(this@MainActivity, HelpActivity::class.java)) }
        }
        val enableButton = Button(this).apply {
            text = "ENABLE HEY JARVIS + FLOATING BUTTON"
            setOnClickListener { PrivacyDisclosure.requireConsent(this@MainActivity, "background_mic", "Microphone & Hey JARVIS", "When enabled, JARVIS keeps a foreground microphone service active to listen for the phrase Hey JARVIS. Audio is handled by the Android speech-recognition service; recognition may be processed by your device or its configured provider. A persistent notification is shown. You can stop listening using STOP BACKGROUND ASSISTANT.") { enableBackgroundAssistant() } }
        }
        val languageButton = Button(this).apply {
            fun refresh() { text = "VOICE LANGUAGE: " + if (getSharedPreferences("jarvis_voice", MODE_PRIVATE).getString("language", "en-IN") == "hi-IN") "HINDI" else "ENGLISH" }
            refresh()
            setOnClickListener {
                val prefs = getSharedPreferences("jarvis_voice", MODE_PRIVATE)
                val next = if (prefs.getString("language", "en-IN") == "hi-IN") "en-IN" else "hi-IN"
                prefs.edit().putString("language", next).apply()
                refresh()
                Toast.makeText(this@MainActivity, "Voice language: " + if (next == "hi-IN") "Hindi" else "English", Toast.LENGTH_SHORT).show()
            }
        }
        val micButton = Button(this).apply {
            text = "🎤 SPEAK TO JARVIS"
            setOnClickListener { startVoiceInput() }
        }
        val executeButton = Button(this).apply {
            text = "EXECUTE"
            setOnClickListener {
                val command = input.text.toString().trim()
                if (command.isNotEmpty()) handleCommand(command)
            }
        }
        val gestureButton = Button(this).apply {
            text = "HAND + FACE GESTURE MODE"
            setOnClickListener { PrivacyDisclosure.requireConsent(this@MainActivity, "camera_gestures", "Camera & gesture processing", "Gesture mode uses the front camera to analyze face, head position, eye-blink signals and raised hands. The app uses on-device ML Kit analysis and does not intentionally upload camera frames. The camera may remain active while background gesture mode is running, with an Android foreground notification. You can stop it from its notification.") { startActivity(Intent(this@MainActivity, GestureActivity::class.java)) } }
        }
        val studioButton = Button(this).apply {
            text = "🎛️ CUSTOM GESTURE STUDIO"
            setOnClickListener { startActivity(Intent(this@MainActivity, GestureStudioActivity::class.java)) }
        }
        val screenReadButton = Button(this).apply {
            text = "👁️ READ WHAT IS ON SCREEN"
            setOnClickListener {
                val summary = VoiceControlAccessibilityService.instance?.readVisibleScreen()
                    ?: "Pehle ENABLE VOICE ACCESS CONTROL permission enable karein."
                output.text = summary
                speak(summary)
            }
        }
        val accessibilityButton = Button(this).apply {
            text = "ENABLE VOICE ACCESS CONTROL"
            setOnClickListener { PrivacyDisclosure.requireConsent(this@MainActivity, "accessibility", "Accessibility control permission", "If you enable JARVIS Accessibility Service in Android Settings, it can inspect visible on-screen interface text and interactive controls to find items you ask it to tap or type into, and can perform navigation gestures such as Back, Home, scrolling and swipes. This may expose sensitive information currently visible on your screen to the service. This app does not intentionally send screen content to its AI servers. Enable it only if you understand and want these controls; you can turn it off in Android Accessibility settings.") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } }
        }
        val customCommandsButton = Button(this).apply {
            text = "⚙ MY CUSTOM VOICE COMMANDS"
            setOnClickListener { showCustomCommandDialog() }
        }
        val testButton = Button(this).apply {
            text = "🔊 TEST VOICE"
            setOnClickListener { speak("Namaste! JARVIS INFINITY ki voice kaam kar rahi hai.") }
        }
        val deviceStatusButton = Button(this).apply {
            text = "🔋 BATTERY & NETWORK STATUS"
            setOnClickListener { showDeviceStatus() }
        }
        val emergencyStopButton = Button(this).apply {
            text = "🛑 EMERGENCY STOP • ALL BACKGROUND MODES"
            setOnClickListener {
                stopService(Intent(this@MainActivity, VoiceAssistantService::class.java))
                stopService(Intent(this@MainActivity, GestureBackgroundService::class.java))
                output.text = "Emergency Stop: background voice aur camera gesture services band kar di gayi hain."
                speak("Emergency stop. Background controls stopped.")
            }
        }
        val stopButton = Button(this).apply {
            text = "STOP BACKGROUND ASSISTANT"
            setOnClickListener {
                stopService(Intent(this@MainActivity, VoiceAssistantService::class.java))
                output.text = "Background assistant band kar diya gaya."
                speak("Background assistant band kar diya.")
            }
        }
        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(helpButton)
        layout.addView(enableButton)
        layout.addView(languageButton)
        layout.addView(micButton)
        layout.addView(input)
        layout.addView(executeButton)
        layout.addView(gestureButton)
        layout.addView(studioButton)
        layout.addView(screenReadButton)
        layout.addView(accessibilityButton)
        layout.addView(customCommandsButton)
        layout.addView(testButton)
        layout.addView(deviceStatusButton)
        layout.addView(emergencyStopButton)
        layout.addView(stopButton)
        layout.addView(output)
        val scrollView = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = android.view.View.OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(layout, android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
        setContentView(scrollView)
    }

    private fun enableBackgroundAssistant() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingEnableAssistant = true
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_MIC)
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            output.text = "Floating button ke liye 'Display over other apps' permission allow karein."
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            startActivityForResult(intent, REQUEST_OVERLAY)
            return
        }
        startVoiceService()
    }

    private fun startVoiceService() {
        try {
            val serviceIntent = Intent(this, VoiceAssistantService::class.java)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) startForegroundService(serviceIntent) else startService(serviceIntent)
            output.text = "Hey JARVIS aur floating button start ho rahe hain. Notification visible rahegi."
            speak("Hey JARVIS assistant ready hai.")
        } catch (e: Exception) {
            output.text = "Assistant start nahi hua: " + (e.message ?: "unknown error")
        }
    }

    private fun startVoiceInput() {
        if (!PrivacyDisclosure.hasConsent(this, "speech_input")) {
            PrivacyDisclosure.requireConsent(this, "speech_input", "Speech recognition", "When you use the microphone button, your speech is sent to the Android speech-recognition service to convert it into text. The recognition provider may process audio according to its own privacy terms. JARVIS receives the recognized text to carry out your command.") { launchSpeechRecognition() }
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingEnableAssistant = false
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_MIC)
            return
        }
        launchSpeechRecognition()
    }

    private fun launchSpeechRecognition() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                val language = getSharedPreferences("jarvis_voice", MODE_PRIVATE).getString("language", "en-IN") ?: "en-IN"
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language)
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
                if (pendingEnableAssistant) enableBackgroundAssistant() else launchSpeechRecognition()
                pendingEnableAssistant = false
            } else {
                output.text = "Microphone permission ke bina voice activation kaam nahi karega."
            }
        }
    }

    @Deprecated("Deprecated in Android, retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_OVERLAY) {
            if (Settings.canDrawOverlays(this)) startVoiceService()
            else output.text = "Floating button ke liye overlay permission allow nahi hui."
        } else if (requestCode == REQUEST_SPEECH && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                input.setText(spoken)
                handleCommand(spoken)
                if (VoiceAssistantService.running) {
                    startService(Intent(this, VoiceAssistantService::class.java).setAction(VoiceAssistantService.ACTION_RESUME_WAKE))
                }
            } else output.text = "Awaaz samajh nahi aayi. Dobara boliye."
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_START_VOICE, false)) {
            window.decorView.post { startVoiceInput() }
        }
    }

    private fun handleCommand(raw: String) {
        val command = raw.lowercase(Locale.ROOT)
        if (command.contains("brightness") || command.contains("ब्राइटनेस")) {
            val increase = command.contains("up") || command.contains("increase") || command.contains("बढ़ाओ") || command.contains("ज्यादा")
            val decrease = command.contains("down") || command.contains("decrease") || command.contains("कम") || command.contains("घटाओ")
            if (increase || decrease) { changeBrightness(increase); return }
        }
        val customAction = getSharedPreferences("jarvis_custom_voice_commands", MODE_PRIVATE).getString(command, null)
        if (!customAction.isNullOrBlank()) {
            val actions = customAction.split("||").filter { it.isNotBlank() }
            var completed = 0
            actions.forEach { action ->
                val done = when (action) {
                    "brightness up" -> { changeBrightness(true); true }
                    "brightness down" -> { changeBrightness(false); true }
                    else -> VoiceControlAccessibilityService.instance?.performVoiceCommand(action) == true
                }
                if (done) completed++
            }
            output.text = "Automation '$command': $completed/" + actions.size + " actions accepted."
            speak(output.text.toString())
            return
        }
        val accessibilityHandled = VoiceControlAccessibilityService.instance?.performVoiceCommand(command)
        if (accessibilityHandled == true) {
            val confirmation = "Command execute kar di."
            output.text = confirmation
            speak(confirmation)
            return
        }
        val accessibilityCommand = listOf("back", "go back", "पीछे जाओ", "home", "go home", "होम", "recent apps", "show recent apps", "notifications", "show notifications", "quick settings", "scroll down", "scroll up", "swipe up", "swipe down", "swipe left", "swipe right", "screenshot", "take screenshot", "lock screen", "zoom in", "zoom out", "tap ", "click ", "type ")
        if (accessibilityCommand.any { command == it || (it.endsWith(" ") && command.startsWith(it)) }) {
            val message = "Pehle ENABLE VOICE ACCESS CONTROL dabakar JARVIS Accessibility permission enable karein."
            output.text = message
            speak(message)
            return
        }
        val openPrefix = listOf("open ", "launch ", "start ", "khol do ", "kholo ", "chalao ")
        val appQuery = openPrefix.firstOrNull { command.startsWith(it) }?.let { command.removePrefix(it).trim() }
            ?: if (command.endsWith(" kholo")) command.removeSuffix(" kholo").trim() else null
        if (!appQuery.isNullOrBlank() && appQuery !in listOf("settings", "youtube", "google")) {
            if (launchInstalledApp(appQuery)) {
                val message = "$appQuery khol raha hoon."
                output.text = message
                speak(message)
            } else {
                val message = "$appQuery naam ka app nahi mila. App ka sahi naam boliye."
                output.text = message
                speak(message)
            }
            return
        }
        if (command in listOf("close app", "close current app", "exit app", "app band karo", "band karo", "close this app")) {
            val service = VoiceControlAccessibilityService.instance
            val closed = service?.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME) == true
            val message = if (closed) "App screen se bahar aa gaya. Android app ko background mein rakh diya hai." else "Home action available nahi hai. Accessibility Service check karein."
            output.text = message
            speak(message)
            return
        }
        if (command.startsWith("close ") || command.startsWith("band karo ")) {
            val message = "JARVIS kisi doosre app ko force-stop nahi kar sakta. Main use Home screen par bhej sakta hoon; app background mein reh sakta hai."
            output.text = message
            speak(message)
            return
        }
        val reply = when {
            command.contains("hey jarvis") -> "Ji, main sun raha hoon. Aap kya karna chahte hain?"
            command in listOf("hi", "hello", "hey", "नमस्ते", "हेलो") -> "Namaste! Main JARVIS INFINITY hoon. Aapki kya madad karun?"
            command.contains("time") || command.contains("समय") -> "Abhi samay hai " + SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            command.contains("date") || command.contains("तारीख") -> "Aaj ki tareekh hai " + SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date())
            command == "help" || command.contains("commands") || command.contains("मदद") -> "Commands: hello, time, date, open settings, open youtube, open google."
            command.contains("open settings") || command.contains("सेटिंग") -> {
                val message = "Settings khol raha hoon."
                output.text = message
                speak(message)
                try { startActivity(Intent(Settings.ACTION_SETTINGS)) } catch (_: Exception) { output.text = "Settings open nahi ho payi." }
                return
            }
            command.contains("open youtube") || command.contains("youtube kholo") -> {
                val message = "YouTube khol raha hoon."
                output.text = message
                speak(message)
                openWebPage("https://www.youtube.com")
                return
            }
            command.contains("open google") || command.contains("google kholo") -> {
                val message = "Google khol raha hoon."
                output.text = message
                speak(message)
                openWebPage("https://www.google.com")
                return
            }
            else -> "Maaf kijiye, ye command abhi mujhe samajh nahi aayi. Help likhiye."
        }
        output.text = reply
        speak(reply)
    }


    private fun showCustomCommandDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 8, 20, 0) }
        val phrase = EditText(this).apply { hint = "Your phrase, e.g. start focus mode" }
        val actions = arrayOf("home", "back", "recent apps", "notifications", "quick settings", "screenshot", "scroll up", "scroll down", "swipe left", "swipe right", "volume up", "volume down", "media play/pause", "brightness up", "brightness down")
        val checks = actions.map { action -> CheckBox(this).apply { text = action; setTextColor(Color.DKGRAY); box.addView(this) } }
        box.addView(TextView(this).apply { text = "Say this phrase:"; setTextColor(Color.DKGRAY) }, 0)
        box.addView(phrase, 1)
        AlertDialog.Builder(this).setTitle("Create a smart automation").setView(box)
            .setPositiveButton("Save automation") { _, _ ->
                val key = phrase.text.toString().trim().lowercase(Locale.ROOT)
                val chosen = actions.filterIndexed { index, _ -> checks[index].isChecked }
                if (key.length >= 3 && chosen.isNotEmpty()) {
                    getSharedPreferences("jarvis_custom_voice_commands", MODE_PRIVATE).edit()
                        .putString(key, chosen.joinToString("||")).apply()
                    output.text = "Smart automation saved: $key"
                } else Toast.makeText(this, "Phrase aur kam se kam ek action chunein.", Toast.LENGTH_SHORT).show()
            }.setNeutralButton("Manage / Delete") { _, _ -> showSavedCustomCommands() }
            .setNegativeButton("Cancel", null).show()
    }

    private fun showSavedCustomCommands() {
        val prefs = getSharedPreferences("jarvis_custom_voice_commands", MODE_PRIVATE)
        val entries = prefs.all.keys.sorted()
        if (entries.isEmpty()) {
            Toast.makeText(this, "Abhi koi custom command saved nahi hai.", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this).setTitle("Saved custom commands")
            .setItems(entries.toTypedArray()) { _, which ->
                val key = entries[which]
                AlertDialog.Builder(this).setMessage("Delete command: $key?")
                    .setPositiveButton("Delete") { _, _ ->
                        prefs.edit().remove(key).apply()
                        output.text = "Custom command deleted."
                    }.setNegativeButton("Cancel", null).show()
            }.setNegativeButton("Close", null).show()
    }

    private fun changeBrightness(increase: Boolean) {
        if (!Settings.System.canWrite(this)) {
            output.text = "Brightness control ke liye Modify system settings permission allow karein."
            try { startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName"))) }
            catch (_: Exception) { output.text = "Brightness permission settings open nahi hui." }
            return
        }
        try {
            val current = Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
            val next = (current + if (increase) 25 else -25).coerceIn(10, 255)
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, next)
            output.text = "Screen brightness " + ((next * 100) / 255) + "% set kar di."
            speak("Brightness updated.")
        } catch (_: Exception) { output.text = "Is device par system brightness change nahi ho payi." }
    }

    private fun showDeviceStatus() {
        val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val percent = if (level >= 0 && scale > 0) (level * 100 / scale) else -1
        val manager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = manager.activeNetwork
        val caps = if (network != null) manager.getNetworkCapabilities(network) else null
        val connection = when {
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "Wi-Fi"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "Mobile data"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "Ethernet"
            else -> "Offline / unknown"
        }
        output.text = "Battery: " + (if (percent >= 0) "$percent%" else "Unavailable") + "\nNetwork: " + connection
    }

    private fun launchInstalledApp(query: String): Boolean {
        val normalized = query.lowercase(Locale.ROOT).trim()
        return try {
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val apps = packageManager.queryIntentActivities(launcherIntent, 0)
            val match = apps.firstOrNull {
                it.loadLabel(packageManager).toString().lowercase(Locale.ROOT) == normalized
            } ?: apps.firstOrNull {
                it.loadLabel(packageManager).toString().lowercase(Locale.ROOT).contains(normalized)
            }
            val launch = match?.activityInfo?.let {
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setClassName(it.packageName, it.name)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            } ?: return false
            startActivity(launch)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun openWebPage(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: Exception) { output.text = "Link open nahi ho paya." }
    }

    private fun speak(message: String) {
        if (ttsReady) tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
        else output.text = "$message\nVoice engine abhi ready nahi hai."
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }
}
