package com.jarvis.infinity

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import android.content.Context
import android.content.pm.ServiceInfo
import java.util.Locale

class VoiceAssistantService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var bubble: TextView? = null
    private var listening = false
    private var wakeTriggered = false
    private var restartAttempts = 0
    private lateinit var windowManager: WindowManager

    companion object {
        private const val CHANNEL_ID = "jarvis_background_voice"
        private const val NOTIFICATION_ID = 4102
        const val ACTION_RESUME_WAKE = "com.jarvis.infinity.RESUME_WAKE"
        @Volatile var running: Boolean = false
            private set
    }

    override fun onCreate() {
        super.onCreate()
        running = true
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        startAsForeground()
        showFloatingButton()
        startHotwordListening()
    }

    private fun startAsForeground() {
        val openIntent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(this, 0, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("JARVIS INFINITY active")
                .setContentText("Wake phrase 'Hey JARVIS' sun raha hai. Band karne ke liye app mein Stop dabayein.")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentIntent(pending)
                .setOngoing(true)
                .build()
        } else {
            Notification.Builder(this)
                .setContentTitle("JARVIS INFINITY active")
                .setContentText("Wake phrase 'Hey JARVIS' sun raha hai.")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setOngoing(true)
                .build()
        }
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "JARVIS background voice", NotificationManager.IMPORTANCE_LOW)
            channel.description = "Shows when JARVIS microphone wake-word detection is active"
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun showFloatingButton() {
        if (!Settings.canDrawOverlays(this) || bubble != null) return
        val size = (58 * resources.displayMetrics.density).toInt()
        val view = TextView(this).apply {
            text = "✦"
            textSize = 30f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            contentDescription = "JARVIS floating voice button. Tap to speak."
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(0, 220, 255), Color.rgb(28, 72, 190), Color.rgb(92, 35, 180))
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke((2 * resources.displayMetrics.density).toInt(), Color.rgb(150, 245, 255))
            }
            elevation = 18f
        }
        val params = WindowManager.LayoutParams(
            size,
            size,
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            x = 12
            y = 0
        }
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragged = false
        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = params.x
                    startY = params.y
                    dragged = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (kotlin.math.abs(dx) > 7 || kotlin.math.abs(dy) > 7) dragged = true
                    if (dragged) {
                        params.x = (startX - dx.toInt()).coerceAtLeast(0)
                        params.y = (startY + dy.toInt()).coerceAtLeast(0)
                        try { windowManager.updateViewLayout(view, params) } catch (_: Exception) { }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragged) {
                        view.performClick()
                        openVoiceScreen()
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> true
                else -> false
            }
        }
        view.setOnClickListener { openVoiceScreen() }
        try {
            windowManager.addView(view, params)
            bubble = view
        } catch (_: Exception) {
            Toast.makeText(this, "Floating button display nahi ho paya.", Toast.LENGTH_LONG).show()
        }
    }

    private fun openVoiceScreen() {
        stopRecognizer()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(MainActivity.EXTRA_START_VOICE, true)
        }
        startActivity(intent)
    }

    private fun startHotwordListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this) || listening || wakeTriggered) return
        try {
            // A recognizer instance is single-session on many Android speech providers.
            // Dispose the previous instance before opening the next listening session.
            try { recognizer?.cancel(); recognizer?.destroy() } catch (_: Exception) { }
            recognizer = null
            recognizer = SpeechRecognizer.createSpeechRecognizer(this)
            recognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: android.os.Bundle?) { }
                override fun onBeginningOfSpeech() { }
                override fun onRmsChanged(rmsdB: Float) { }
                override fun onBufferReceived(buffer: ByteArray?) { }
                override fun onEndOfSpeech() { }
                override fun onError(error: Int) {
                    listening = false
                    scheduleRestart()
                }
                override fun onResults(results: android.os.Bundle?) {
                    listening = false
                    val phrases = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val heard = phrases?.firstOrNull()?.lowercase(Locale.ROOT).orEmpty()
                    if (isWakePhrase(heard) && !wakeTriggered) {
                        restartAttempts = 0
                        wakeTriggered = true
                        openVoiceScreen()
                    } else {
                        restartAttempts = 0
                        scheduleRestart()
                    }
                }
                override fun onPartialResults(partialResults: android.os.Bundle?) {
                    val phrases = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val heard = phrases?.firstOrNull()?.lowercase(Locale.ROOT).orEmpty()
                    if (isWakePhrase(heard) && !wakeTriggered) {
                        restartAttempts = 0
                        wakeTriggered = true
                        openVoiceScreen()
                    }
                }
                override fun onEvent(eventType: Int, params: android.os.Bundle?) { }
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, getSharedPreferences("jarvis_voice", MODE_PRIVATE).getString("language", "en-IN") ?: "en-IN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            listening = true
            recognizer?.startListening(intent)
        } catch (_: Exception) {
            listening = false
            scheduleRestart()
        }
    }

    private fun isWakePhrase(heard: String): Boolean = listOf("hey jarvis", "हे जार्विस", "hey ja rvis", "hey jarvis ji").any { heard.contains(it) }

    private fun scheduleRestart() {
        handler.removeCallbacksAndMessages(null)
        listening = false
        // Release the old recognizer before retrying; some Android speech services
        // otherwise remain busy and silently reject the next startListening call.
        try { recognizer?.cancel(); recognizer?.destroy() } catch (_: Exception) { }
        recognizer = null
        restartAttempts = (restartAttempts + 1).coerceAtMost(4)
        val delayMs = (1200L shl (restartAttempts - 1)).coerceAtMost(10000L)
        handler.postDelayed({ startHotwordListening() }, delayMs)
    }

    private fun stopRecognizer() {
        handler.removeCallbacksAndMessages(null)
        listening = false
        try { recognizer?.cancel(); recognizer?.destroy() } catch (_: Exception) { }
        recognizer = null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_RESUME_WAKE) {
            wakeTriggered = false
            restartAttempts = 0
            stopRecognizer()
            startHotwordListening()
        } else if (!listening && !wakeTriggered) {
            startHotwordListening()
        }
        if (bubble == null) showFloatingButton()
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        stopRecognizer()
        try { bubble?.let { windowManager.removeView(it) } } catch (_: Exception) { }
        bubble = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
