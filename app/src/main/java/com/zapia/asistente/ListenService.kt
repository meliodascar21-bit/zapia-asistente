package com.zapia.asistente

import android.app.*
import android.content.Intent
import android.os.*
import android.speech.*
import android.speech.tts.TextToSpeech
import java.text.Normalizer
import java.util.Locale

class ListenService : Service(), RecognitionListener {
    private lateinit var rec: SpeechRecognizer
    private lateinit var tts: TextToSpeech
    private val h = Handler(Looper.getMainLooper())
    private val wake = "zapia"
    private var running = true

    override fun onBind(i: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        val ch = "zapia"
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(ch, "Jarvis escuchando", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, ch).setContentTitle("Jarvis te escucha")
            .setContentText("Di \"Jarvis\" + una orden").setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
        startForeground(1, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        tts = TextToSpeech(this) { tts.language = Locale("es", "MX") }
        rec = SpeechRecognizer.createSpeechRecognizer(this)
        rec.setRecognitionListener(this)
        listen()
    }

    private fun listen() {
        if (!running) return
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX")
        }
        rec.startListening(i)
    }

    private fun norm(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")

    override fun onResults(r: Bundle?) {
        val text = r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (text != null) {
            val t = norm(text)
            val m = Regex("(jarvis|yarvis|jarbis|jarvi|yarbis|jarvez|harvis|jarvins|charvis|yarvi|jarbi)").find(t)
            if (m != null) handle(t.substring(m.range.last + 1).trim())
        }
        h.postDelayed({ listen() }, 400)
    }

    private fun handle(cmd: String) {
        if (cmd.isEmpty()) { say("Dime"); return }
        val m = Regex("^(abre|abrir|abreme|inicia|lanza)\\s+(la |el |las |los )?(app |aplicacion )?(de )?(.+)$").find(cmd)
        if (m != null) {
            val name = m.groupValues[5].trim()
            val pm = packageManager
            val apps = pm.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            val hit = apps.firstOrNull { norm(it.loadLabel(pm).toString()).contains(name) }
            if (hit != null) {
                val li = pm.getLaunchIntentForPackage(hit.activityInfo.packageName)
                li?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                say("Abriendo ${hit.loadLabel(pm)}")
                startActivity(li)
            } else say("No encontré $name")
        } else if (cmd.contains("hora")) {
            say("Son las " + java.text.SimpleDateFormat("h:mm a", Locale("es", "MX")).format(java.util.Date()))
        } else {
            // Cualquier otra cosa: abre WhatsApp para preguntarle a Zapia
            say("Abriendo Zapia")
            val li = packageManager.getLaunchIntentForPackage("com.zapia.app")
                ?: packageManager.getLaunchIntentForPackage("com.whatsapp")
            li?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); if (li != null) startActivity(li)
        }
    }

    private fun say(s: String) { tts.speak(s, TextToSpeech.QUEUE_FLUSH, null, "z") }

    override fun onError(e: Int) { h.postDelayed({ listen() }, 800) }
    override fun onReadyForSpeech(p: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(v: Float) {}
    override fun onBufferReceived(b: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onPartialResults(p: Bundle?) {}
    override fun onEvent(t: Int, p: Bundle?) {}

    override fun onDestroy() { running = false; rec.destroy(); tts.shutdown(); super.onDestroy() }
}
