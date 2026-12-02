package com.jarvis.infinity
import android.content.Context
import androidx.camera.core.ImageProxy
import androidx.camera.core.toBitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.ImageProcessingOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker

data class FingerFrame(val gesture: String?, val indexX: Float, val indexY: Float)

class FingerGestureDetector(context: Context) {
    private val appContext = context.applicationContext
    private var landmarker: HandLandmarker? = null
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
            FingerFrame(classify(points), points[8].x().coerceIn(0f, 1f), points[8].y().coerceIn(0f, 1f))
        } finally { bitmap.recycle() }
    }
    private fun classify(p: List<com.google.mediapipe.tasks.components.containers.NormalizedLandmark>): String? {
        if (p.size < 21) return null
        val i=p[8].y()<p[6].y(); val m=p[12].y()<p[10].y()
        val r=p[16].y()<p[14].y(); val y=p[20].y()<p[18].y()
        val t=kotlin.math.abs(p[4].x()-p[2].x())>0.065f
        val n=listOf(i,m,r,y,t).count { it }
        return when { n==0->"FIST"; n==1&&i->"ONE_FINGER"; n==2&&i&&m->"TWO_FINGERS"
            n==3&&i&&m&&r->"THREE_FINGERS"; n==4&&i&&m&&r&&y->"FOUR_FINGERS"
            n>=5->"OPEN_HAND"; else->null }
    }
    fun close() { landmarker?.close(); landmarker=null }
}
