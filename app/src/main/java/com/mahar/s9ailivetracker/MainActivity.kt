package com.mahar.s9ailivetracker

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private lateinit var info: TextView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24,32,24,24) }
        box.addView(TextView(this).apply { text = "S9 AI LIVE TRACKER"; textSize = 24f })
        info = TextView(this).apply { text = "गेम हिस्ट्री स्क्रीन पर दिखाएँ"; textSize = 16f }
        box.addView(info)
        box.addView(Button(this).apply { text = "स्क्रीन मॉनिटरिंग शुरू करें"; setOnClickListener {
            val mgr = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            @Suppress("DEPRECATION") startActivityForResult(mgr.createScreenCaptureIntent(), 501)
        }})
        box.addView(Button(this).apply { text = "मॉनिटरिंग बंद करें"; setOnClickListener {
            stopService(Intent(this@MainActivity, ScreenMonitorService::class.java)); info.text = "बंद है"
        }})
        box.addView(TextView(this).apply { text = "यह ऐप केवल दिख रहे Game ID और multiplier पढ़ने की कोशिश करता है। यह अगला रिजल्ट निश्चित नहीं बता सकता और अपने आप बेट नहीं लगाता।" })
        setContentView(ScrollView(this).apply { addView(box) })
    }
    @Deprecated("Deprecated")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 501 && resultCode == Activity.RESULT_OK && data != null) {
            val i = Intent(this, ScreenMonitorService::class.java).putExtra("code", resultCode).putExtra("data", data)
            ContextCompat.startForegroundService(this, i)
            info.text = "मॉनिटरिंग चालू है। S9 Game की History खोलें।"
        }
    }
}
