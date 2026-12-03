package com.jarvis.infinity

import android.content.Context
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.ImageProcessingOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import kotlin.math.abs

data class FingerFrame(val gesture: String?, val indexX: Float, val indexY: Float)

class FingerGestureDetector(context: Context) {
    private val appContext = context.applicationContext
    private var landmarker: HandLandmarker? = null
    private var previousPalmX = -1f
    private var previousWaveDirection = 0
    private var waveDirectionChanges = 0
    private var lastWaveAt = 0L
    private var previousTwoFingerX = -1f
    private var lastTwoFingerSwipeAt = 0L
    private var previousPinchDistance = -1f
    private var lastPinchGestureAt = 0L
    private var previousPalmY = -1f
    private var lastHandScrollAt = 0L
    private fun detector(): HandLandmarker {
        return landmarker ?: HandLandmarker.createFromOptions(appContext,
            HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath("hand_landmarker.task").build())
                .setRunningMode(RunningMode.IMAGE).setNumHands(2)
                .setMinHandDetectionConfidence(0.55f).setMinHandPresenceConfidence(0.55f)
                .setMinTrackingConfidence(0.5f).build()).also { landmarker = it }
    }
    fun detect(proxy: ImageProxy): String? = detectFrame(proxy)?.gesture
    fun detectFrame(proxy: ImageProxy): FingerFrame? {
        val bitmap = proxy.toBitmap()
        return try {
            val mpImage = BitmapImageBuilder(bitmap).build()
            val rotation = ImageProcessingOptions.builder().setRotationDegrees(proxy.imageInfo.rotationDegrees).build()
            val points = detector().detect(mpImage, rotation).landmarks().firstOrNull() ?: return null
            if (points.size < 21) return null
            val pinchDx = points[4].x() - points[8].x()
            val pinchDy = points[4].y() - points[8].y()
            val pinchDistance = kotlin.math.sqrt(pinchDx * pinchDx + pinchDy * pinchDy)
            var gesture = classify(points)
            val pinchDelta = if (previousPinchDistance >= 0f) pinchDistance - previousPinchDistance else 0f
            val pinchNow = System.currentTimeMillis()
            if (pinchNow - lastPinchGestureAt > 700L && abs(pinchDelta) > 0.018f && pinchDistance < 0.18f) {
                gesture = if (pinchDelta > 0f) "PINCH_OUT" else "PINCH_IN"
                lastPinchGestureAt = pinchNow
            }
            previousPinchDistance = pinchDistance
            if (gesture == "OPEN_HAND") {
                val palmY = points[0].y()
                val verticalDelta = if (previousPalmY >= 0f) palmY - previousPalmY else 0f
                val scrollNow = System.currentTimeMillis()
                if (abs(verticalDelta) > 0.055f && scrollNow - lastHandScrollAt > 850L) {
                    gesture = if (verticalDelta > 0f) "HAND_SCROLL_DOWN" else "HAND_SCROLL_UP"
                    lastHandScrollAt = scrollNow
                    previousPalmY = -1f
                } else previousPalmY = palmY
            } else previousPalmY = -1f
            if (gesture == "TWO_FINGERS") {
                val x = points[8].x()
                val delta = if (previousTwoFingerX >= 0f) x - previousTwoFingerX else 0f
                val now = System.currentTimeMillis()
                if (abs(delta) > 0.085f && now - lastTwoFingerSwipeAt > 900L) {
                    gesture = if (delta > 0f) "TWO_FINGER_SWIPE_RIGHT" else "TWO_FINGER_SWIPE_LEFT"
                    lastTwoFingerSwipeAt = now
                }
                previousTwoFingerX = x
            } else {
                previousTwoFingerX = -1f
            }
            val palmX = points[0].x()
            if (gesture == "OPEN_HAND") {
                if (previousPalmX >= 0f) {
                    val delta = palmX - previousPalmX
                    val direction = when { delta > 0.045f -> 1; delta < -0.045f -> -1; else -> 0 }
                    if (direction != 0) {
                        if (previousWaveDirection != 0 && direction != previousWaveDirection) waveDirectionChanges++
                        previousWaveDirection = direction
                        val now = System.currentTimeMillis()
                        if (waveDirectionChanges >= 2 && now - lastWaveAt > 1800L) {
                            gesture = if (direction > 0) "WAVE_RIGHT" else "WAVE_LEFT"
                            lastWaveAt = now
                            waveDirectionChanges = 0
                        }
                    }
                }
                previousPalmX = palmX
            } else {
                previousPalmX = -1f
                previousWaveDirection = 0
                waveDirectionChanges = 0
            }
            FingerFrame(gesture, points[8].x().coerceIn(0f, 1f), points[8].y().coerceIn(0f, 1f))
        } finally { bitmap.recycle() }
    }
    private fun classify(p: List<com.google.mediapipe.tasks.components.containers.NormalizedLandmark>): String? {
        if (p.size < 21) return null
        fun distance(a: Int, b: Int): Float {
            val dx = p[a].x() - p[b].x()
            val dy = p[a].y() - p[b].y()
            return kotlin.math.sqrt(dx * dx + dy * dy)
        }
        // Compare each fingertip with its own middle joint relative to the wrist.
        // This is more tolerant of hand rotation than checking only vertical Y coordinates.
        val wrist = 0
        val index = distance(8, wrist) > distance(6, wrist) * 1.10f
        val middle = distance(12, wrist) > distance(10, wrist) * 1.10f
        val ring = distance(16, wrist) > distance(14, wrist) * 1.10f
        val pinky = distance(20, wrist) > distance(18, wrist) * 1.10f
        val thumbExtended = distance(4, wrist) > distance(3, wrist) * 1.12f
        val palmScale = distance(0, 9).coerceAtLeast(0.01f)
        val pinchDistance = distance(4, 8)
        if (pinchDistance < palmScale * 0.42f) return "PINCH"
        val othersFolded = !index && !middle && !ring && !pinky
        if (othersFolded && thumbExtended && p[4].y() < p[3].y()) return "THUMBS_UP"
        if (othersFolded && thumbExtended && p[4].y() > p[3].y()) return "THUMBS_DOWN"
        val count = listOf(index, middle, ring, pinky, thumbExtended).count { it }
        return when {
            count == 0 -> "FIST"
            count == 1 && index -> "ONE_FINGER"
            count == 2 && index && middle -> "TWO_FINGERS"
            count == 3 && index && middle && ring -> "THREE_FINGERS"
            count == 4 && index && middle && ring && pinky -> "FOUR_FINGERS"
            count == 5 -> "OPEN_HAND"
            else -> null
        }
    }
    fun close() { landmarker?.close(); landmarker = null }
}
