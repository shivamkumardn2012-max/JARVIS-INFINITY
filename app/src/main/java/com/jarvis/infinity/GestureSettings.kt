package com.jarvis.infinity

import android.content.Context

object GestureSettings {
    private const val PREFS = "jarvis_gesture_mappings"
    fun resolve(context: Context, gesture: String, fallback: String): String {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(gesture, "Default") ?: "Default"
        return when (saved) {
            "Tap center" -> "tap center"
            "Back" -> "back"
            "Home" -> "home"
            "Scroll up" -> "scroll up"
            "Scroll down" -> "scroll down"
            "Recent apps" -> "recent apps"
            "Notifications" -> "notifications"
            "Quick settings" -> "quick settings"
            "Screenshot" -> "screenshot"
            "Volume up" -> "volume up"
            "Volume down" -> "volume down"
            "Zoom in" -> "zoom in"
            "Zoom out" -> "zoom out"
            "Swipe left" -> "swipe left"
            "Swipe right" -> "swipe right"
            "Media play/pause" -> "media play/pause"
            "Pause gestures" -> "pause gestures"
            "Disable" -> ""
            else -> fallback
        }
    }
    fun save(context: Context, gesture: String, action: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(gesture, action).apply()
    }
    fun get(context: Context, gesture: String): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(gesture, "Default") ?: "Default"
}
