package com.mahar.s9ailivetracker

import android.app.*
import android.app.Activity
import android.content.*
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

class ScreenMonitorService : Service() {
    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null
    private val handler = Handler(Looper.getMainLooper())
    private val ocr by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    private var lastSeen = ""
    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val channel = "s9_tracker"
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(channel, "S9 Tracker", NotificationManager.IMPORTANCE_LOW))
        }
        val notification = Notification.Builder(this, channel).setContentTitle("S9 AI Live Tracker")
            .setContentText("गेम स्क्रीन पढ़ रहा है").setSmallIcon(android.R.drawable.ic_menu_view).build()
        startForeground(8, notification)
        val code = intent?.getIntExtra("code", Activity.RESULT_CANCELED) ?: return START_NOT_STICKY
        @Suppress("DEPRECATION") val data = intent.getParcelableExtra<Intent>("data") ?: return START_NOT_STICKY
        val mgr = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = mgr.getMediaProjection(code, data)
        projection?.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { stopSelf() }
        }, handler)
        startReading()
        return START_NOT_STICKY
    }

    private fun startReading() {
        val dm = resources.displayMetrics
        reader = ImageReader.newInstance(dm.widthPixels, dm.heightPixels, PixelFormat.RGBA_8888, 2)
        display = projection?.createVirtualDisplay("S9", dm.widthPixels, dm.heightPixels, dm.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader!!.surface, null, handler)
        reader?.setOnImageAvailableListener({ r ->
            val image = r.acquireLatestImage() ?: return@setOnImageAvailableListener
            try {
                val p = image.planes[0]; val buf = p.buffer
                val bmp = Bitmap.createBitmap(image.width, image.height, Bitmap.Config.ARGB_8888)
                bmp.copyPixelsFromBuffer(buf); image.close()
                ocr.process(InputImage.fromBitmap(bmp, 0)).addOnSuccessListener { result ->
                    val id = Regex("\\b\\d{6,}\\b").find(result.text)?.value
                    val mult = Regex("\\b(\\d+(?:\\.\\d+)?)\\s*[xX]\\b").find(result.text)?.groupValues?.get(1)
                    if (id != null && mult != null) {
                        val row = "$id — ${mult}x"
                        if (row != lastSeen) {
                            lastSeen = row
                            val prefs = getSharedPreferences("history", MODE_PRIVATE)
                            val old = prefs.getString("rows", "") ?: ""
                            prefs.edit().putString("rows", (row + "\n" + old).lines().distinct().take(200).joinToString("\n")).apply()
                            sendBroadcast(Intent("com.mahar.s9ailivetracker.ROW").setPackage(packageName).putExtra("row", row))
                        }
                    }
                }.addOnCompleteListener { bmp.recycle() }
            } catch (_: Exception) { image.close() }
        }, handler)
    }
    override fun onDestroy() {
        reader?.setOnImageAvailableListener(null, null); display?.release(); reader?.close()
        projection?.stop(); ocr.close(); super.onDestroy()
    }
}
