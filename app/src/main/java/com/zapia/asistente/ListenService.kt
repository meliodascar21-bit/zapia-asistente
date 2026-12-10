package com.zapia.asistente
import android.app.*
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.*
import android.speech.*
import android.speech.tts.TextToSpeech
import ai.picovoice.porcupine.Porcupine
import ai.picovoice.porcupine.PorcupineManager
import java.text.Normalizer
import java.util.Locale

class ListenService : Service(), RecognitionListener {
    private var porcupine: PorcupineManager? = null
    private var rec: SpeechRecognizer? = null
    private lateinit var tts: TextToSpeech
    private val h = Handler(Looper.getMainLooper())

    override fun onBind(i: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        val ch = "jarvis"
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(ch, "Jarvis", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, ch).setContentTitle("Jarvis esta activo")
            .setContentText("Di Jarvis y tu orden").setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
        startForeground(1, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        tts = TextToSpeech(this) { tts.language = Locale("es", "MX") }
        val key = getSharedPreferences("p", Context.MODE_PRIVATE).getString("key", "") ?: ""
        try {
            porcupine = PorcupineManager.Builder()
                .setAccessKey(key)
                .setKeyword(Porcupine.BuiltInKeyword.JARVIS)
                .setSensitivity(0.7f)
                .build(this) { h.post { onWake() } }
            porcupine?.start()
        } catch (e: Exception) {
            say("Error con la clave de Picovoice")
            stopSelf()
        }
    }

    private fun onWake() {
        porcupine?.stop()
        try { ToneGenerator(AudioManager.STREAM_MUSIC, 80).startTone(ToneGenerator.TONE_PROP_BEEP, 150) } catch (e: Exception) {}
        h.postDelayed({
            rec?.destroy()
            rec = SpeechRecognizer.createSpeechRecognizer(this)
            rec?.setRecognitionListener(this)
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX")
            }
            rec?.startListening(i)
        }, 250)
    }

    private fun resume() {
        rec?.destroy(); rec = null
        h.postDelayed({ try { porcupine?.start() } catch (e: Exception) {} }, 600)
    }

    private fun norm(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")

    override fun onResults(r: Bundle?) {
        val text = r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (text != null) handle(norm(text).trim())
        resume()
    }
    override fun onError(e: Int) { resume() }

    private fun handle(cmd: String) {
        val m = Regex("^(abre|abrir|abreme|inicia|lanza|ejecuta)\\s+(la |el |las |los )?(app |aplicacion )?(de )?(.+)$").find(cmd)
        if (m != null) {
            val name = m.groupValues[5].trim()
            val pm = packageManager
            val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            val hit = apps.firstOrNull { norm(it.loadLabel(pm).toString()).contains(name) }
                ?: apps.firstOrNull { name.contains(norm(it.loadLabel(pm).toString())) }
            if (hit != null) {
                val li = pm.getLaunchIntentForPackage(hit.activityInfo.packageName)
                li?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                say("Abriendo " + hit.loadLabel(pm))
                if (li != null) startActivity(li)
            } else say("No encontre $name")
        } else if (cmd.contains("hora")) {
            say("Son las " + java.text.SimpleDateFormat("h:mm a", Locale("es", "MX")).format(java.util.Date()))
        } else if (cmd.isNotEmpty()) {
            say("Abriendo Zapia")
            val li = packageManager.getLaunchIntentForPackage("com.whatsapp")
            li?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); if (li != null) startActivity(li)
        }
    }

    private fun say(s: String) { tts.speak(s, TextToSpeech.QUEUE_FLUSH, null, "z") }

    override fun onReadyForSpeech(p: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(v: Float) {}
    override fun onBufferReceived(b: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onPartialResults(p: Bundle?) {}
    override fun onEvent(t: Int, p: Bundle?) {}

    override fun onDestroy() {
        try { porcupine?.stop(); porcupine?.delete() } catch (e: Exception) {}
        rec?.destroy(); tts.shutdown(); super.onDestroy()
    }
}
