package com.zapia.asistente
import android.app.*
import android.content.*
import android.media.*
import android.os.*
import android.speech.*
import android.speech.tts.TextToSpeech
import ai.picovoice.porcupine.*
import java.text.Normalizer
import java.util.Locale
class ListenService : Service(), RecognitionListener {
var pv: PorcupineManager? = null
var rec: SpeechRecognizer? = null
lateinit var tts: TextToSpeech
val h = Handler(Looper.getMainLooper())
override fun onBind(i: Intent?) = null
override fun onCreate() {
super.onCreate()
getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("j", "Jarvis", 2))
val n = Notification.Builder(this, "j").setContentTitle("Jarvis esta activo").setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
startForeground(1, n, 128)
tts = TextToSpeech(this) { tts.language = Locale("es", "MX") }
val k = getSharedPreferences("p", 0).getString("key", "") ?: ""
try {
pv = PorcupineManager.Builder().setAccessKey(k).setKeyword(Porcupine.BuiltInKeyword.JARVIS).setSensitivity(0.7f).build(this) { h.post { wake() } }
pv?.start()
} catch (e: Exception) { say("Error con la clave"); stopSelf() }
}
fun wake() {
pv?.stop()
try { ToneGenerator(3, 80).startTone(ToneGenerator.TONE_PROP_BEEP, 150) } catch (e: Exception) {}
h.postDelayed({
rec?.destroy()
rec = SpeechRecognizer.createSpeechRecognizer(this)
rec?.setRecognitionListener(this)
rec?.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, "free_form").putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX"))
}, 250)
}
fun back() {
rec?.destroy(); rec = null
h.postDelayed({ try { pv?.start() } catch (e: Exception) {} }, 600)
}
fun nm(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
override fun onResults(r: Bundle?) {
r?.getStringArrayList("results_recognition")?.firstOrNull()?.let { run(nm(it).trim()) }
back()
}
override fun onError(e: Int) { back() }
fun run(c: String) {
val m = Regex("^(abre|abrir|abreme|inicia|lanza|ejecuta)\\s+(la |el |las |los )?(app |aplicacion )?(de )?(.+)$").find(c)
if (m != null) {
val q = m.groupValues[5].trim()
val pm = packageManager
val a = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
val x = a.firstOrNull { nm(it.loadLabel(pm).toString()).contains(q) } ?: a.firstOrNull { q.contains(nm(it.loadLabel(pm).toString())) }
if (x != null) {
val li = pm.getLaunchIntentForPackage(x.activityInfo.packageName)
say("Abriendo " + x.loadLabel(pm))
if (li != null) startActivity(li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
} else say("No encontre $q")
} else if (c.contains("hora")) say("Son las " + java.text.SimpleDateFormat("h:mm a", Locale("es", "MX")).format(java.util.Date()))
else if (c.isNotEmpty()) {
say("Abriendo WhatsApp")
packageManager.getLaunchIntentForPackage("com.whatsapp")?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
}
fun say(s: String) { tts.speak(s, 0, null, "z") }
override fun onReadyForSpeech(p: Bundle?) {}
override fun onBeginningOfSpeech() {}
override fun onRmsChanged(v: Float) {}
override fun onBufferReceived(b: ByteArray?) {}
override fun onEndOfSpeech() {}
override fun onPartialResults(p: Bundle?) {}
override fun onEvent(t: Int, p: Bundle?) {}
override fun onDestroy() {
try { pv?.stop(); pv?.delete() } catch (e: Exception) {}
rec?.destroy(); tts.shutdown(); super.onDestroy()
}
}
