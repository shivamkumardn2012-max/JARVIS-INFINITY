package com.jarvis.infinity

import android.Manifest
import android.content.pm.PackageManager

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import com.google.mlkit.vision.pose.PoseLandmark
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class GestureBackgroundService : Service(), LifecycleOwner {
    companion object {
        const val ACTION_STOP = "com.jarvis.infinity.STOP_GESTURE_BACKGROUND"
        private const val CHANNEL = "jarvis_background_gesture"
        private const val NOTIFICATION_ID = 4201
    }

    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private val frameInFlight = AtomicBoolean(false)
    @Volatile private var lastFrameAt = 0L
    @Volatile private var cameraStarted = false
    private var cameraProvider: ProcessCameraProvider? = null
    private val faceDetector by lazy {
        FaceDetection.getClient(FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL).build())
    }
    private val poseDetector by lazy {
        PoseDetection.getClient(PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE).build())
    }
    private val fingerDetector by lazy { FingerGestureDetector(this) }
    @Volatile private var lastAction = ""
    @Volatile private var lastActionAt = 0L
    @Volatile private var eyesWereClosed = false
    @Volatile private var eyesClosedAt = 0L
    @Volatile private var gesturesPaused = false

    override fun onCreate() {
        super.onCreate()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        createChannel()
        startAsForeground()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        if (!cameraStarted) {
            if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                updateStatusNotification("Camera permission missing. Open JARVIS and grant Camera permission.")
                stopSelf()
                return START_NOT_STICKY
            }
            cameraStarted = true
            startCameraAnalysis()
        }
        return START_STICKY
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL, "JARVIS background gestures", NotificationManager.IMPORTANCE_LOW)
            channel.description = "Visible while camera-based hand and face gesture control is active"
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun startAsForeground() {
        val stopIntent = Intent(this, GestureBackgroundService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(this, 4202, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("JARVIS gesture control is active")
            .setContentText("Camera is processing gestures on-device. Tap Stop to turn it off.")
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "Stop gestures", stopPending)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA)
        } else if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateStatusNotification(message: String) {
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("JARVIS gesture control")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setOngoing(true)
            .build()
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
    }

    private fun startCameraAnalysis() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider
                val analysis = ImageAnalysis.Builder()
                    .setTargetResolution(Size(480, 360))
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(cameraExecutor) { proxy -> analyze(proxy) }
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, analysis)
            } catch (error: Exception) {
                cameraStarted = false
                updateStatusNotification("Camera could not start: " + (error.message ?: "unknown error") + ". Reopen Gesture Mode.")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun analyze(proxy: androidx.camera.core.ImageProxy) {
        // Cap inference near five frames/second to reduce CPU load and lag on low-memory tablets.
        val frameNow = android.os.SystemClock.elapsedRealtime()
        if (frameNow - lastFrameAt < 200L) { proxy.close(); return }
        lastFrameAt = frameNow
        // Drop frames while ML Kit/MediaPipe is still processing the previous one.
        if (!frameInFlight.compareAndSet(false, true)) {
            proxy.close()
            return
        }
        val media = proxy.image
        if (media == null) {
            proxy.close()
            frameInFlight.set(false)
            return
        }
        val fingerGesture = try { fingerDetector.detect(proxy) } catch (_: Exception) { null }
        val image = try { InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees) }
            catch (_: Exception) {
                proxy.close()
                frameInFlight.set(false)
                return
            }
        val faceTask = try { faceDetector.process(image) } catch (_: Exception) {
            proxy.close()
            frameInFlight.set(false)
            return
        }
        val poseTask = try { poseDetector.process(image) } catch (_: Exception) {
            proxy.close()
            frameInFlight.set(false)
            return
        }
        com.google.android.gms.tasks.Tasks.whenAllComplete(faceTask, poseTask).addOnCompleteListener(cameraExecutor) {
            try {
                val faces = if (faceTask.isSuccessful) faceTask.result ?: emptyList() else emptyList()
                val pose = if (poseTask.isSuccessful) poseTask.result else null
                var gesture = ""
                var blinkDetected = false
                if (faces.isNotEmpty()) {
                    val face = faces[0]
                    if (face.headEulerAngleY > 25f) gesture = "Head turned LEFT"
                    else if (face.headEulerAngleY < -25f) gesture = "Head turned RIGHT"
                    else if (face.headEulerAngleX > 20f) gesture = "Head tilted DOWN"
                    else if (face.headEulerAngleX < -20f) gesture = "Head tilted UP"
                    val leftEye = face.leftEyeOpenProbability
                    val rightEye = face.rightEyeOpenProbability
                    if (leftEye != null && rightEye != null) {
                        val eyesClosedNow = leftEye < 0.22f && rightEye < 0.22f
                        val eyeNow = System.currentTimeMillis()
                        if (eyesClosedNow && !eyesWereClosed) eyesClosedAt = eyeNow
                        if (!eyesClosedNow && eyesWereClosed && eyesClosedAt > 0L) {
                            val closedFor = eyeNow - eyesClosedAt
                            blinkDetected = closedFor in 60L..500L
                            eyesClosedAt = 0L
                        }
                        eyesWereClosed = eyesClosedNow
                    }
                    val smile = face.smilingProbability
                    if (smile != null && smile > 0.78f) gesture = "SMILE_FACE"
                }
                var bothHandsRaised = false
                if (pose != null) {
                    val lw = pose.getPoseLandmark(PoseLandmark.LEFT_WRIST)
                    val ls = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)
                    val rw = pose.getPoseLandmark(PoseLandmark.RIGHT_WRIST)
                    val rs = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER)
                    bothHandsRaised = lw != null && ls != null && rw != null && rs != null &&
                        lw.position.y < ls.position.y - 45f && rw.position.y < rs.position.y - 45f
                    if (bothHandsRaised) gesture = "BOTH HANDS RAISED"
                    else if (lw != null && ls != null && lw.position.y < ls.position.y - 45f) gesture = "LEFT HAND RAISED"
                    else if (rw != null && rs != null && rw.position.y < rs.position.y - 45f) gesture = "RIGHT HAND RAISED"
                }
                // Raising both hands is not a stop command; keep the camera service alive.
                // The user can stop background gestures explicitly from its notification.
                val defaultFingerAction = when (fingerGesture) {
                    "ONE_FINGER" -> "tap center"
                    "TWO_FINGERS" -> "back"
                    "TWO_FINGER_SWIPE_LEFT" -> "swipe left"
                    "TWO_FINGER_SWIPE_RIGHT" -> "swipe right"
                    "THREE_FINGERS" -> "home"
                    "FOUR_FINGERS" -> "scroll down"
                    "OPEN_HAND" -> "resume gestures"
                    "HAND_SCROLL_UP" -> "scroll up"
                    "HAND_SCROLL_DOWN" -> "scroll down"
                    "FIST" -> "pause gestures"
                    "PINCH" -> "zoom in"
                    "PINCH_IN" -> "zoom out"
                    "PINCH_OUT" -> "zoom in"
                    "THUMBS_UP" -> "volume up"
                    "THUMBS_DOWN" -> "volume down"
                    "WAVE" -> "notifications"
                    "WAVE_RIGHT", "WAVE_LEFT" -> ""
                    else -> ""
                }
                val fingerAction = if (fingerGesture != null) GestureSettings.resolve(this, fingerGesture, defaultFingerAction) else ""
                val faceDefault = when {
                    blinkDetected -> "tap center"
                    gesture == "SMILE_FACE" -> "media play/pause"
                    gesture == "Head turned LEFT" -> "back"
                    gesture == "Head turned RIGHT" -> "recent apps"
                    gesture == "Head tilted UP" -> "scroll up"
                    gesture == "Head tilted DOWN" -> "scroll down"
                    gesture == "LEFT HAND RAISED" -> "scroll up"
                    gesture == "RIGHT HAND RAISED" -> "scroll down"
                    else -> ""
                }
                val faceKey = if (blinkDetected) "Both eyes blink detected" else gesture
                val faceAction = if (faceDefault.isNotEmpty() && faceKey.isNotEmpty()) GestureSettings.resolve(this, faceKey, faceDefault) else ""
                // A fist pauses gesture actions without killing the background service.
                // An open palm resumes them.
                val action = if (fingerAction.isNotEmpty()) fingerAction else faceAction
                if (action == "pause gestures" || fingerGesture == "FIST") {
                    gesturesPaused = true
                    return@addOnCompleteListener
                }
                if (action == "resume gestures" || fingerGesture == "OPEN_HAND") {
                    gesturesPaused = false
                    if (action == "resume gestures") return@addOnCompleteListener
                }
                if (gesturesPaused) return@addOnCompleteListener
                if (action.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    if (action != lastAction || now - lastActionAt > 2200L) {
                        lastAction = action
                        lastActionAt = now
                        VoiceControlAccessibilityService.instance?.performVoiceCommand(action)
                    }
                }
            } catch (_: Exception) {
                // Ignore a single bad frame; the next camera frame will be analyzed.
            } finally {
                proxy.close()
                frameInFlight.set(false)
            }
        }
    }

    override fun onDestroy() {
        try { cameraProvider?.unbindAll() } catch (_: Exception) { }
        try { faceDetector.close(); poseDetector.close(); fingerDetector.close() } catch (_: Exception) { }
        cameraExecutor.shutdown()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
