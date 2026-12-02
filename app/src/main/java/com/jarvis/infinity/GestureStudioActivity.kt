package com.jarvis.infinity

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

class GestureStudioActivity : Activity() {
    private val gestures = listOf(
        "ONE_FINGER" to "One finger",
        "TWO_FINGERS" to "Two fingers",
        "TWO_FINGER_SWIPE_LEFT" to "Two-finger swipe left",
        "TWO_FINGER_SWIPE_RIGHT" to "Two-finger swipe right",
        "THREE_FINGERS" to "Three fingers",
        "FOUR_FINGERS" to "Four fingers",
        "OPEN_HAND" to "Open hand",
        "HAND_SCROLL_UP" to "Hand move up (scroll)",
        "HAND_SCROLL_DOWN" to "Hand move down (scroll)",
        "FIST" to "Fist",
        "PINCH" to "Pinch (thumb + index)",
        "PINCH_IN" to "Pinch inward (zoom out)",
        "PINCH_OUT" to "Pinch outward (zoom in)",
        "THUMBS_UP" to "Thumbs up",
        "THUMBS_DOWN" to "Thumbs down",
        "WAVE" to "Wave hand",
        "WAVE_RIGHT" to "Wave right (answer call)",
        "WAVE_LEFT" to "Wave left (reject call)",
        "SMILE_FACE" to "Smile",
        "Both eyes blink detected" to "Both eyes blink",
        "Head turned LEFT" to "Head left",
        "Head turned RIGHT" to "Head right",
        "Head tilted UP" to "Head tilted up",
        "Head tilted DOWN" to "Head tilted down"
    )
    private val choices = listOf(
        "Default", "Tap center", "Back", "Home", "Scroll up", "Scroll down",
        "Recent apps", "Notifications", "Quick settings", "Screenshot",
        "Volume up", "Volume down", "Zoom in", "Zoom out", "Swipe left", "Swipe right", "Media play/pause", "Pause gestures", "Disable"
    )
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 20, 18, 20)
            setBackgroundColor(Color.rgb(10, 16, 30))
        }
        root.addView(TextView(this).apply {
            text = "JARVIS • CUSTOM GESTURE STUDIO"
            textSize = 21f
            setTextColor(Color.CYAN)
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "Har gesture ke liye apna action chunein. Recognition lighting aur camera angle par depend karega."
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(4, 12, 4, 14)
        })
        val controls = mutableMapOf<String, Spinner>()
        gestures.forEach { (key, label) ->
            root.addView(TextView(this).apply {
                text = label
                textSize = 16f
                setTextColor(Color.WHITE)
                setPadding(0, 10, 0, 3)
            })
            val spinner = Spinner(this)
            spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, choices)
            spinner.setSelection(choices.indexOf(GestureSettings.get(this, key)).coerceAtLeast(0))
            root.addView(spinner)
            controls[key] = spinner
        }
        root.addView(Button(this).apply {
            text = "SAVE GESTURE SETTINGS"
            setOnClickListener {
                controls.forEach { (key, spinner) ->
                    GestureSettings.save(this@GestureStudioActivity, key, spinner.selectedItem.toString())
                }
                Toast.makeText(this@GestureStudioActivity, "Gesture settings saved", Toast.LENGTH_SHORT).show()
                finish()
            }
        })
        root.addView(Button(this).apply { text = "CLOSE"; setOnClickListener { finish() } })
        setContentView(root)
    }
}
