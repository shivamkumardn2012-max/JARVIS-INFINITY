package com.jarvis.infinity

import android.app.Activity
import android.app.AlertDialog
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

object PrivacyDisclosure {
    private const val PREFS = "jarvis_privacy_consent"

    fun hasConsent(activity: Activity, feature: String): Boolean =
        activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE).getBoolean("consent_" + feature, false)

    fun requireConsent(activity: Activity, feature: String, title: String, details: String, onAccepted: () -> Unit) {
        if (hasConsent(activity, feature)) {
            onAccepted()
            return
        }
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 16, 24, 8)
        }
        val explanation = TextView(activity).apply {
            text = details
            textSize = 15f
        }
        content.addView(explanation)
        val check = CheckBox(activity).apply {
            text = "I have read this and agree to enable this feature."
            isChecked = false
        }
        content.addView(check)
        val scroll = ScrollView(activity).apply { addView(content) }
        val dialog = AlertDialog.Builder(activity)
            .setTitle(title)
            .setView(scroll)
            .setNegativeButton("Not now", null)
            .setPositiveButton("Agree & continue", null)
            .create()
        dialog.setOnShowListener {
            val positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            positive.isEnabled = false
            check.setOnCheckedChangeListener { _, checked -> positive.isEnabled = checked }
            positive.setOnClickListener {
                activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE)
                    .edit().putBoolean("consent_" + feature, true).apply()
                dialog.dismiss()
                onAccepted()
            }
        }
        dialog.show()
    }
}
