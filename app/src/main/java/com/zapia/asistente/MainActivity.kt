package com.zapia.asistente

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val l = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 96, 48, 48) }
        l.addView(TextView(this).apply {
            text = "Zapia Asistente\n\nActívalo y di \"Zapia, abre WhatsApp\" desde cualquier lugar."
            textSize = 18f
        })
        l.addView(Button(this).apply {
            text = "Activar"
            setOnClickListener {
                val perms = arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
                requestPermissions(perms, 1)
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
    override fun onResume() {
        super.onResume()
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == 0 && Settings.canDrawOverlays(this)) start()
    }
    private fun start() {
        val i = Intent(this, ListenService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
    }
}
