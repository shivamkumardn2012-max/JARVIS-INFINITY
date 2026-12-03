package com.jarvis.infinity

import android.Manifest
import androidx.activity.ComponentActivity
import android.content.pm.PackageManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Size
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Button
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import com.google.mlkit.vision.pose.PoseLandmark
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class GestureActivity : ComponentActivity() {
    private lateinit var previewView: PreviewView
    private lateinit var status: TextView
    private lateinit var detail: TextView
    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private val frameInFlight = AtomicBoolean(false)
    private var lastFrameAt = 0L
    private var lastGesture = ""
    private var lastGestureAt = 0L
    private var eyesWereClosed = false
    private var eyesClosedAt = 0L
    private var backgroundStarted = false
    private var gesturesPaused = false
    private var airMouseEnabled = false
    private var airMouseX = -1f
    private var airMouseY = -1f
    private var airMouseSince = 0L
    private var lastAirClick = 0L
    private val fingerDetector by lazy { FingerGestureDetector(this) }
    private val faceDetector by lazy {
        FaceDetection.getClient(FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL).build())
    }
    private val poseDetector by lazy {
        PoseDetection.getClient(PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE).build())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(10, 16, 30))
            setPadding(12, 16, 12, 12)
        }
        val title = TextView(this).apply {
            text = "JARVIS • GESTURE CONTROL"
            textSize = 21f
            setTextColor(Color.CYAN)
            gravity = Gravity.CENTER
        }
        previewView = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
        status = TextView(this).apply {
            text = "Camera start ho rahi hai..."
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(8, 16, 8, 8)
        }
        detail = TextView(this).apply {
            text = "Haath camera ke saamne rakhein ya head ko left/right ghumayein."
            textSize = 14f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(8, 8, 8, 8)
        }
        val airMouse = Button(this).apply {
            text = "AIR MOUSE: OFF"
            setOnClickListener {
                airMouseEnabled = !airMouseEnabled
                airMouseX = -1f; airMouseY = -1f; airMouseSince = 0L
                text = if (airMouseEnabled) "AIR MOUSE: ON • Hold index finger still to click" else "AIR MOUSE: OFF"
                status.text = if (airMouseEnabled) "Air Mouse on • Accessibility permission needed for taps" else "Air Mouse off"
            }
        }
        val studio = Button(this).apply {
            text = "CUSTOM GESTURE STUDIO"
            setOnClickListener { startActivity(Intent(this@GestureActivity, GestureStudioActivity::class.java)) }
        }
        val background = Button(this).apply {
            text = "RUN GESTURES IN BACKGROUND"
            setOnClickListener {
                if (VoiceControlAccessibilityService.instance == null) {
                    status.text = "Pehle Voice Access Control accessibility permission enable karein."
                    startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    return@setOnClickListener
                }
                try {
                    ProcessCameraProvider.getInstance(this@GestureActivity).get().unbindAll()
                    backgroundStarted = true
                    val serviceIntent = Intent(this@GestureActivity, GestureBackgroundService::class.java)
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) startForegroundService(serviceIntent)
                    else startService(serviceIntent)
                    status.text = "Background gesture mode started. Notification se Stop kar sakte hain."
                    finish()
                } catch (e: Exception) {
                    status.text = "Background gesture start nahi hua: " + (e.message ?: "error")
                }
            }
        }
        val close = Button(this).apply { text = "CLOSE GESTURE MODE"; setOnClickListener { finish() } }
        root.addView(title)
        root.addView(previewView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (240 * resources.displayMetrics.density).toInt()))
        root.addView(status)
        root.addView(detail)
        root.addView(airMouse)
        root.addView(studio)
        root.addView(background)
        root.addView(close)
        val scrollView = ScrollView(this).apply {
            isFillViewport = true
            addView(root, android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
        setContentView(scrollView)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else requestPermissions(arrayOf(Manifest.permission.CAMERA), 301)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 301 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) startCamera()
        else if (requestCode == 301) status.text = "Camera permission nahi mili."
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            val provider = providerFuture.get()
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val analysis = ImageAnalysis.Builder().setTargetResolution(Size(480, 360))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            analysis.setAnalyzer(cameraExecutor) { proxy -> analyzeFrame(proxy) }
            try {
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis)
                runOnUiThread { status.text = "Gesture mode active • Camera ready" }
            } catch (e: Exception) {
                runOnUiThread { status.text = "Camera start nahi hui: " + (e.message ?: "error") }
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun analyzeFrame(proxy: androidx.camera.core.ImageProxy) {
        // Limit ML inference to about five frames/second to reduce heat, lag and memory pressure on entry-level tablets.
        val frameNow = android.os.SystemClock.elapsedRealtime()
        if (frameNow - lastFrameAt < 200L) { proxy.close(); return }
        lastFrameAt = frameNow
        // Only keep one frame in ML processing at a time; never build a camera-frame backlog.
        if (!frameInFlight.compareAndSet(false, true)) {
            proxy.close()
            return
        }
        val mediaImage = proxy.image
        if (mediaImage == null) {
            proxy.close()
            frameInFlight.set(false)
            return
        }
        val fingerFrame = try { fingerDetector.detectFrame(proxy) } catch (_: Exception) { null }
        val fingerGesture = fingerFrame?.gesture
        val image = try { InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees) }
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
                var faceText = "Face: not detected"
                var gesture = ""
                if (faces.isNotEmpty()) {
                    val face = faces[0]
                    faceText = "Face detected • Head angle: ${face.headEulerAngleY.toInt()}°"
                    if (face.headEulerAngleY > 20f) gesture = "Head turned LEFT"
                    else if (face.headEulerAngleY < -20f) gesture = "Head turned RIGHT"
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
                            if (closedFor in 60L..500L) gesture = "Both eyes blink detected"
                            eyesClosedAt = 0L
                        }
                        eyesWereClosed = eyesClosedNow
                    }
                    val smile = face.smilingProbability
                    if (smile != null && smile > 0.78f) gesture = "SMILE_FACE"
                }
                var handText = fingerGesture?.let { "Finger gesture: $it" } ?: "Finger: show your hand clearly"
                var bothHandsRaised = false
                if (pose != null) {
                    val lw = pose.getPoseLandmark(PoseLandmark.LEFT_WRIST)
                    val ls = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)
                    val rw = pose.getPoseLandmark(PoseLandmark.RIGHT_WRIST)
                    val rs = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER)
                    bothHandsRaised = lw != null && ls != null && rw != null && rs != null &&
                        lw.position.y < ls.position.y - 30f && rw.position.y < rs.position.y - 30f
                    if (bothHandsRaised) {
                        gesture = "BOTH HANDS RAISED"; handText = "Both hands raised • no action assigned"
                    } else if (lw != null && ls != null && lw.position.y < ls.position.y - 30f) {
                        gesture = "LEFT HAND RAISED"; handText = "Hand gesture detected"
                    } else if (rw != null && rs != null && rw.position.y < rs.position.y - 30f) {
                        gesture = "RIGHT HAND RAISED"; handText = "Hand gesture detected"
                    }
                }
                val g = gesture
                val f = faceText
                val h = handText
                runOnUiThread {
                    detail.text = "$f\n$h"
                    if (g.isNotEmpty() || fingerGesture != null) {
                        status.text = "Detected: $g"
                        val now = System.currentTimeMillis()
                        if (airMouseEnabled && fingerGesture == "ONE_FINGER" && fingerFrame != null) {
                            updateAirMouse(fingerFrame.indexX, fingerFrame.indexY)
                        } else {
                            airMouseX = -1f
                            airMouseY = -1f
                            airMouseSince = 0L
                        }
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
                        val fingerAction = if (fingerGesture != null) GestureSettings.resolve(this@GestureActivity, fingerGesture, defaultFingerAction) else ""
                        val faceDefaultAction = when (g) {
                            "Head turned LEFT" -> "back"
                            "Head turned RIGHT" -> "recent apps"
                            "Head tilted UP" -> "scroll up"
                            "Head tilted DOWN" -> "scroll down"
                            "Both eyes blink detected" -> "tap center"
                            "SMILE_FACE" -> "media play/pause"
                            else -> ""
                        }
                        val faceAction = if (faceDefaultAction.isNotEmpty()) GestureSettings.resolve(this@GestureActivity, g, faceDefaultAction) else ""
                        val eventKey = if (fingerAction.isNotEmpty()) fingerGesture.orEmpty() else if (faceAction.isNotEmpty()) g else g
                        if (eventKey.isNotEmpty() && (eventKey != lastGesture || now - lastGestureAt > 1800L)) {
                            lastGesture = eventKey
                            lastGestureAt = now
                            val action = if (airMouseEnabled && fingerGesture == "ONE_FINGER") "" else if (fingerAction.isNotEmpty()) fingerAction else if (faceAction.isNotEmpty()) faceAction else when (g) {
                                "LEFT HAND RAISED" -> "scroll up"
                                "RIGHT HAND RAISED" -> "scroll down"
                                else -> ""
                            }
                            if (action == "pause gestures" || fingerGesture == "FIST") {
                                gesturesPaused = true
                                status.text = "Gestures paused • Open palm to resume"
                            } else if (action == "resume gestures" || fingerGesture == "OPEN_HAND") {
                                gesturesPaused = false
                                status.text = "Gestures resumed"
                            } else if (gesturesPaused) {
                                status.text = "Gestures paused • Open palm to resume"
                            } else if (action.isNotEmpty()) {
                                val service = VoiceControlAccessibilityService.instance
                                val completed = service?.performVoiceCommand(action) == true
                                status.text = if (completed) "Detected: $g • Action: $action"
                                    else "Detected: $g • Enable Voice Access Control to run $action"
                            }
                        }
                    } else status.text = "Gesture mode active • Show a gesture"
                }
            } catch (_: Exception) {
                runOnUiThread { status.text = "Gesture processing error. Camera ko stable rakhein." }
            } finally { proxy.close(); frameInFlight.set(false) }
        }
    }

    private fun updateAirMouse(nx: Float, ny: Float) {
        val now = System.currentTimeMillis()
        val sx = (1f - nx) * resources.displayMetrics.widthPixels
        val sy = ny * resources.displayMetrics.heightPixels
        if (airMouseX < 0f || kotlin.math.abs(sx-airMouseX) > resources.displayMetrics.widthPixels*0.025f ||
            kotlin.math.abs(sy-airMouseY) > resources.displayMetrics.heightPixels*0.025f) {
            airMouseX=sx; airMouseY=sy; airMouseSince=now
        } else if (now-airMouseSince >= 850L && now-lastAirClick >= 1400L) {
            if (VoiceControlAccessibilityService.instance?.tapAt(sx,sy)==true) {
                lastAirClick=now; airMouseSince=now
                status.text = "Air Mouse • Tap at ${sx.toInt()}, ${sy.toInt()}"
            } else {
                status.text = "Air Mouse: pehle Accessibility Control enable karein"
                airMouseSince=now
            }
        }
    }

    override fun onDestroy() {
        if (!backgroundStarted) {
            try { ProcessCameraProvider.getInstance(this).get().unbindAll() } catch (_: Exception) { }
        }
        faceDetector.close()
        poseDetector.close()
        fingerDetector.close()
        cameraExecutor.shutdown()
        super.onDestroy()
    }
}
