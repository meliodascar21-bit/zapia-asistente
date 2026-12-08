package com.zapia.asistente

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var key: EditText
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val prefs = getSharedPreferences("p", Context.MODE_PRIVATE)
        val l = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 96, 48, 48) }
        l.addView(TextView(this).apply {
            text = "Jarvis Asistente\n\n1) Pega tu AccessKey de Picovoice (gratis en console.picovoice.ai).\n2) Toca Activar.\n3) Di \"Jarvis\" y luego tu orden, desde cualquier lugar."
            textSize = 16f
        })
        key = EditText(this).apply { hint = "AccessKey de Picovoice"; setText(prefs.getString("key", "")) }
        l.addView(key)
        l.addView(Button(this).apply {
            text = "Activar"
            setOnClickListener {
                prefs.edit().putString("key", key.text.toString().trim()).apply()
                requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS), 1)
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                } else start()
            }
        })
        l.addView(Button(this).apply {
            text = "Desactivar"
            setOnClickListener { stopService(Intent(this@MainActivity, ListenService::class.java)) }
        })
        setContentView(l)
    }
    override fun onRequestPermissionsResult(c: Int, p: Array<out String>, r: IntArray) {
        super.onRequestPermissionsResult(c, p, r)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == 0 && Settings.canDrawOverlays(this)) start()
    }
    private fun start() {
        val i = Intent(this, ListenService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
    }
}
