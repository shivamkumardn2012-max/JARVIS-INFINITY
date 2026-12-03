package com.jarvis.infinity

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class HelpActivity : Activity() {
    private val ink = Color.WHITE
    private val muted = Color.LTGRAY
    private val cyan = Color.CYAN

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 24, 22, 28)
            setBackgroundColor(Color.rgb(12, 18, 35))
        }
        val title = TextView(this).apply {
            text = "JARVIS INFINITY • HELP & GUIDE"
            textSize = 23f
            setTextColor(cyan)
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 18)
        }
        root.addView(title)
        addSection(root, "शुरुआत कैसे करें | GETTING STARTED",
            "1. ENABLE HEY JARVIS + FLOATING BUTTON दबाएँ और microphone permission दें। Floating button के लिए Android का Display over other apps permission भी allow करें।\n" +
            "2. Voice language button से Hindi या English चुनें। एक बार में चुनी हुई भाषा में बोलें।\n" +
            "3. दूसरे apps को navigate/tap/scroll करने के लिए ENABLE VOICE ACCESS CONTROL खोलें और JARVIS INFINITY service को ON करें। यह powerful permission है; इसे तभी दें जब आप screen content access की बात समझते हों।\n" +
            "4. Camera gestures के लिए HAND + FACE GESTURE MODE खोलें और camera permission दें।")
        addSection(root, "आवाज़ से कंट्रोल | VOICE COMMANDS",
            "Navigation: “Back” / “पीछे जाओ”; “Home” / “होम”; “Recent apps”; “Show notifications”; “Quick settings”.\n" +
            "Screen: “Scroll up” / “ऊपर स्क्रॉल”; “Scroll down” / “नीचे स्क्रॉल”; “Swipe left/right”; “Screenshot” / “स्क्रीनशॉट”.\n" +
            "Touch & text: “Tap [visible item]”, “Click [visible item]”, “Type [text]”. On-screen item names and app layouts के अनुसार accuracy बदल सकती है।\n" +
            "Device: “Volume up/down”; “Zoom in/out”; “Media play/pause”; “Brightness up/down” या “ब्राइटनेस बढ़ाओ/कम करो”.\n" +
            "Apps: “Open YouTube”, “Open Settings”, “Open [installed app name]” या “[app name] kholo”. सभी apps के नाम हर device पर resolve हों, यह guaranteed नहीं है।\n" +
            "Assistant: “Hey JARVIS”, “time/समय”, “date/तारीख”, “help/मदद”. Mic button दबाकर भी command बोल सकते हैं।")
        addSection(root, "हाथ और उँगली के इशारे | HAND & FINGER GESTURES",
            "One finger — Tap center (air-mouse mode में pointer control भी हो सकता है)।\n" +
            "Two fingers — Back.\n" +
            "Two-finger swipe left/right — Swipe left/right.\n" +
            "Three fingers — Home.\n" +
            "Four fingers — Scroll down.\n" +
            "Open hand / Wave — Notifications.\n" +
            "Hand move up/down — Scroll up/down.\n" +
            "Fist — Pause gesture mode.\n" +
            "Pinch / Pinch inward / Pinch outward — Zoom in/out actions.\n" +
            "Thumbs up/down — Volume up/down.\n" +
            "हर gesture की action बदलने के लिए CUSTOM GESTURE STUDIO खोलें, gesture के सामने action चुनें और Save करें। कुछ gestures camera angle, lighting और hand visibility पर निर्भर करते हैं।")
        addSection(root, "चेहरा और आँखें | FACE & EYE GESTURES",
            "Head turned LEFT — Back.\n" +
            "Head turned RIGHT — Recent apps.\n" +
            "Head tilted UP/DOWN — Scroll up/down.\n" +
            "Both eyes blink — Tap center.\n" +
            "Smile — Media play/pause.\n" +
            "Face/eye detection के लिए चेहरा camera में साफ दिखना चाहिए, रोशनी ठीक होनी चाहिए और camera स्थिर रखें। फिलहाल अलग-अलग left/right wink का दावा नहीं है।")
        addSection(root, "कस्टम कंट्रोल | CUSTOM CONTROLS",
            "CUSTOM GESTURE STUDIO में हर listed gesture के सामने अलग action चुना जा सकता है। Default चुनने पर app का default action लागू होता है; Disable चुनने पर उस gesture का action बंद होता है। Save दबाना न भूलें।\n" +
            "MY CUSTOM VOICE COMMANDS से अपनी phrase के साथ उपलब्ध actions की automation बना सकते हैं।")
        addSection(root, "बैकग्राउंड और STOP | BACKGROUND & STOP",
            "Hey JARVIS background listening के लिए foreground notification दिख सकती है। Floating button/voice wake feature Android version, battery settings और manufacturer restrictions से प्रभावित हो सकता है।\n" +
            "STOP BACKGROUND ASSISTANT केवल voice listening बंद करता है। EMERGENCY STOP • ALL BACKGROUND MODES voice और camera gesture background services दोनों बंद करता है।\n" +
            "Android किसी दूसरे app को force-stop करने की अनुमति सामान्य apps को नहीं देता। JARVIS app को Home पर भेज सकता है, लेकिन उसे force-close नहीं कर सकता।")
        addSection(root, "समस्या ठीक करें | TROUBLESHOOTING",
            "Voice नहीं सुन रहा: microphone permission जाँचें, Voice language चुनें, mic button से test करें और Android speech recognition service उपलब्ध रखें।\n" +
            "दूसरे app में tap/scroll नहीं: Accessibility settings में JARVIS INFINITY service ON है या नहीं जाँचें।\n" +
            "Gesture नहीं पहचान रहा: camera permission जाँचें, चेहरा/हाथ frame में रखें, रोशनी बढ़ाएँ और एक बार में एक gesture करें।\n" +
            "Background में बंद हो जाता है: notification देखें; device की battery/background restrictions जाँचें। Android कुछ स्थितियों में background service रोक सकता है।\n" +
            "Privacy: microphone, camera, overlay और Accessibility permissions केवल जरूरी होने पर दें। किसी को OTP, password या private screen access न दें।")
        val back = Button(this).apply {
            text = "BACK TO JARVIS"
            setOnClickListener { finish() }
        }
        root.addView(back)
        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
    }

    private fun addSection(root: LinearLayout, heading: String, body: String) {
        val h = TextView(this).apply {
            text = heading
            textSize = 18f
            setTextColor(cyan)
            setPadding(0, 18, 0, 7)
        }
        val b = TextView(this).apply {
            text = body
            textSize = 15f
            setTextColor(ink)
            setLineSpacing(5f, 1.08f)
            setPadding(2, 0, 2, 8)
        }
        root.addView(h)
        root.addView(b)
    }
}
