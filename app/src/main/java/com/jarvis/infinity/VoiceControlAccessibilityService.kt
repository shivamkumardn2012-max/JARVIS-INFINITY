package com.jarvis.infinity

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.media.AudioManager
import android.view.KeyEvent

class VoiceControlAccessibilityService : AccessibilityService() {
    companion object {
        @Volatile var instance: VoiceControlAccessibilityService? = null
            private set
    }
    override fun onServiceConnected() { super.onServiceConnected(); instance = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) { }
    override fun onInterrupt() { }

    fun performVoiceCommand(raw: String): Boolean {
        val command = raw.trim().lowercase()
        return when {
            command in listOf("back", "go back", "go back one page", "पीछे जाओ", "वापस", "पीछे") -> performGlobalAction(GLOBAL_ACTION_BACK)
            command in listOf("home", "go home", "go to home screen", "होम", "होम स्क्रीन") -> performGlobalAction(GLOBAL_ACTION_HOME)
            command in listOf("recent apps", "show recent apps", "open recent apps", "recents", "हाल के ऐप") -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            command in listOf("notifications", "show notifications", "open notifications", "सूचनाएं खोलो") -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            command in listOf("quick settings", "open quick settings", "show quick settings", "क्विक सेटिंग्स") -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            command in listOf("lock screen", "lock phone") && Build.VERSION.SDK_INT >= 28 -> performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            command in listOf("screenshot", "take screenshot") && Build.VERSION.SDK_INT >= 28 -> performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            command in listOf("scroll down", "page down", "नीचे स्क्रॉल") -> scroll(true)
            command in listOf("scroll up", "page up", "ऊपर स्क्रॉल") -> scroll(false)
            command.startsWith("tap ") || command.startsWith("click ") -> clickText(command.substringAfter(" ").trim())
            command == "tap center" -> tapCenter()
            command in listOf("answer call", "receive call", "call answer", "कॉल उठाओ") -> clickAny(listOf("answer", "accept", "pick up"))
            command in listOf("reject call", "decline call", "end incoming call", "कॉल काटो") -> clickAny(listOf("decline", "reject", "dismiss"))
            command in listOf("what is on screen", "read screen", "screen summary") -> readVisibleScreen().isNotBlank()
            command.startsWith("type ") -> typeText(raw.trim().substringAfter(" ").trim())
            command in listOf("swipe up", "swipe down", "swipe left", "swipe right") -> swipe(command)
            command in listOf("zoom in", "pinch out", "ज़ूम इन") -> performZoom(true)
            command in listOf("zoom out", "pinch in", "ज़ूम आउट") -> performZoom(false)
            command in listOf("media play/pause", "play pause", "toggle playback", "music play pause") -> toggleMediaPlayback()
            command in listOf("volume up", "increase volume", "turn volume up", "आवाज बढ़ाओ") -> adjustVolume(AudioManager.ADJUST_RAISE)
            command in listOf("volume down", "decrease volume", "turn volume down", "आवाज कम करो") -> adjustVolume(AudioManager.ADJUST_LOWER)
            command in listOf("mute", "mute volume", "आवाज बंद करो") -> adjustVolume(AudioManager.ADJUST_MUTE)
            command in listOf("unmute", "आवाज चालू करो") -> adjustVolume(AudioManager.ADJUST_UNMUTE)
            else -> false
        }
    }
    fun readVisibleScreen(): String {
        val root=rootInActiveWindow ?: return "Screen content unavailable. Accessibility permission check karein."
        val labels=mutableListOf<String>()
        fun collect(node: AccessibilityNodeInfo?) {
            if (node==null || labels.size>=35) return
            val t=node.text?.toString()?.trim().orEmpty()
            val d=node.contentDescription?.toString()?.trim().orEmpty()
            if (t.isNotBlank() && t !in labels) labels.add(t)
            if (d.isNotBlank() && d !in labels) labels.add(d)
            for (i in 0 until node.childCount) collect(node.getChild(i))
        }
        collect(root)
        return if(labels.isEmpty()) "Is screen par readable text nahi mila." else "Screen par dikh raha text aur controls: "+labels.take(25).joinToString(", ")
    }
    fun tapAt(x: Float,y: Float): Boolean {
        if(Build.VERSION.SDK_INT<24) return false
        val sx=x.coerceIn(1f,resources.displayMetrics.widthPixels-1f)
        val sy=y.coerceIn(1f,resources.displayMetrics.heightPixels-1f)
        val path=Path().apply { moveTo(sx,sy) }
        val g=GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path,0,80)).build()
        return dispatchGesture(g,null,null)
    }
    private fun tapCenter(): Boolean {
        if (Build.VERSION.SDK_INT < 24) return false
        val w = resources.displayMetrics.widthPixels.toFloat()
        val h = resources.displayMetrics.heightPixels.toFloat()
        val path = Path().apply { moveTo(w * 0.5f, h * 0.5f) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 80))
            .build()
        return dispatchGesture(gesture, null, null)
    }
    private fun performZoom(zoomIn: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < 24) return false
        val w = resources.displayMetrics.widthPixels.toFloat()
        val h = resources.displayMetrics.heightPixels.toFloat()
        val cx = w * 0.5f; val cy = h * 0.5f
        val startOffset = if (zoomIn) 35f else 115f
        val endOffset = if (zoomIn) 115f else 35f
        val left = Path().apply { moveTo(cx - startOffset, cy); lineTo(cx - endOffset, cy) }
        val right = Path().apply { moveTo(cx + startOffset, cy); lineTo(cx + endOffset, cy) }
        val builder = GestureDescription.Builder()
        builder.addStroke(GestureDescription.StrokeDescription(left, 0, 350))
        builder.addStroke(GestureDescription.StrokeDescription(right, 0, 350))
        return dispatchGesture(builder.build(), null, null)
    }
    private fun toggleMediaPlayback(): Boolean {
        val audio = getSystemService(AUDIO_SERVICE) as AudioManager
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
        return true
    }
    private fun adjustVolume(direction: Int): Boolean {
        val audio = getSystemService(AUDIO_SERVICE) as AudioManager
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
        return true
    }
    private fun scroll(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val node = findScrollable(root) ?: root
        val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        return node.performAction(action)
    }
    private fun findScrollable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val found = node.getChild(i)?.let { findScrollable(it) }
            if (found != null) return found
        }
        return null
    }
    private fun clickText(label: String): Boolean {
        if (label.isBlank()) return false
        val root = rootInActiveWindow ?: return false
        val target = root.findAccessibilityNodeInfosByText(label).firstOrNull() ?: return false
        var node: AccessibilityNodeInfo? = target
        while (node != null) {
            if (node.isClickable) return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            node = node.parent
        }
        return false
    }
    private fun clickAny(labels: List<String>): Boolean {
        for (label in labels) if (clickText(label)) return true
        return false
    }
    private fun typeText(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        val args = android.os.Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) }
        return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }
    private fun swipe(direction: String): Boolean {
        if (Build.VERSION.SDK_INT < 24) return false
        val w = resources.displayMetrics.widthPixels.toFloat(); val h = resources.displayMetrics.heightPixels.toFloat()
        val coords = when (direction) {
            "swipe up" -> floatArrayOf(w*.5f,h*.8f,w*.5f,h*.25f)
            "swipe down" -> floatArrayOf(w*.5f,h*.25f,w*.5f,h*.8f)
            "swipe left" -> floatArrayOf(w*.85f,h*.5f,w*.15f,h*.5f)
            else -> floatArrayOf(w*.15f,h*.5f,w*.85f,h*.5f)
        }
        val path = Path().apply { moveTo(coords[0],coords[1]); lineTo(coords[2],coords[3]) }
        val gesture = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path,0,350)).build()
        dispatchGesture(gesture,null,null); return true
    }
    override fun onDestroy() { if (instance === this) instance = null; super.onDestroy() }
}