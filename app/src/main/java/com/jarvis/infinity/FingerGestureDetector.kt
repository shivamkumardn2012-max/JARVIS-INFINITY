package com.jarvis.infinity

import android.content.Context
import androidx.camera.core.ImageProxy
import androidx.camera.core.toBitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.ImageProcessingOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker

/**
 * On-device finger pose recognition. Returns stable gesture labels; actions are
 * deliberately handled by the calling screen/service.
 */
class FingerGestureDetector(context: Context) {
    private val appContext = context.applicationContext
    private var landmarker: HandLandmarker? = null

    private fun detector(): HandLandmarker {
        return landmarker ?: HandLandmarker.createFromOptions(
            appContext,
            HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath("hand_landmarker.task").build())
                .setRunningMode(RunningMode.IMAGE)
                .setNumHands(2)
                .setMinHandDetectionConfidence(0.55f)
                .setMinHandPresenceConfidence(0.55f)
                .setMinTrackingConfidence(0.5f)
                .build()
        ).also { landmarker = it }
    }

    fun detect(proxy: ImageProxy): String? {
        val bitmap = proxy.toBitmap()
        return try {
            val mpImage = BitmapImageBuilder(bitmap).build()
            val rotation = ImageProcessingOptions.builder()
                .setRotationDegrees(proxy.imageInfo.rotationDegrees)
                .build()
            val hands = detector().detect(mpImage, rotation).landmarks()
            if (hands.isEmpty()) return null
            classify(hands[0])
        } finally {
            bitmap.recycle()
        }
    }

    private fun classify(points: List<com.google.mediapipe.tasks.components.containers.NormalizedLandmark>): String? {
        if (points.size < 21) return null
        // Finger tips are above their middle joints when extended in the camera view.
        val index = points[8].y() < points[6].y()
        val middle = points[12].y() < points[10].y()
        val ring = points[16].y() < points[14].y()
        val pinky = points[20].y() < points[18].y()
        val thumb = kotlin.math.abs(points[4].x() - points[2].x()) > 0.065f
        val count = listOf(index, middle, ring, pinky, thumb).count { it }
        return when {
            count == 0 -> "FIST"
            count == 1 && index -> "ONE_FINGER"
            count == 2 && index && middle -> "TWO_FINGERS"
            count == 3 && index && middle && ring -> "THREE_FINGERS"
            count == 4 && index && middle && ring && pinky -> "FOUR_FINGERS"
            count >= 5 -> "OPEN_HAND"
            else -> null
        }
    }

    fun close() {
        landmarker?.close()
        landmarker = null
    }
}
