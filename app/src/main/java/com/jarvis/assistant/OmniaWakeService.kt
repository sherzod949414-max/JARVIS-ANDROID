package com.jarvis.assistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import java.util.Locale

/** Opt-in foreground microphone service. Wake detection is local to Android speech recognition. */
class OmniaWakeService : Service(), RecognitionListener {
    companion object {
        const val EXTRA_COMMAND = "omnia_wake_command"
        private const val CHANNEL_ID = "omnia_wake"
        private const val NOTIFICATION_ID = 3180
        private const val TAG = "OmniaWakeService"
    }
    private var recognizer: SpeechRecognizer? = null
    private var restarting = false

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Fon tinglash faol • “OMNIA” deb ayting"))
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { stopSelf(); return }
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).also { it.setRecognitionListener(this) }
        startRecognition()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "OMNIA fon ovozi", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "OMNIA uyg‘otish so‘zini aniqlash" })
        }
    }

    private fun buildNotification(message: String): Notification {
        val open = Intent(this, OmniaActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(this, 3180, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID)
            else Notification.Builder(this)
        return builder.setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("OMNIA • Fon ovozi").setContentText(message)
            .setContentIntent(pending).setOngoing(true).build()
    }

    private fun startRecognition() {
        if (restarting || recognizer == null) return
        restarting = true
        try {
            val speech = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "uz-UZ")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            recognizer?.startListening(speech)
        } catch (e: Exception) {
            Log.w(TAG, "Speech recognition could not start", e)
            scheduleRestart()
        } finally { restarting = false }
    }

    private fun scheduleRestart() {
        android.os.Handler(mainLooper).postDelayed({ if (recognizer != null) startRecognition() }, 1400L)
    }

    override fun onReadyForSpeech(params: android.os.Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onError(error: Int) { scheduleRestart() }
    override fun onPartialResults(partialResults: android.os.Bundle?) {}
    override fun onEvent(eventType: Int, params: android.os.Bundle?) {}

    override fun onResults(results: android.os.Bundle?) {
        val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
        val index = heard.lowercase(Locale.ROOT).indexOf("omnia")
        if (index >= 0) {
            val command = heard.substring(index + "omnia".length).trim().trim(',', '.', ' ', ':', '-')
            val launch = Intent(this, OmniaActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_COMMAND, command)
            }
            val pending = PendingIntent.getActivity(this, 3181, launch,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val notification = Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("OMNIA uyg‘otish so‘zini aniqladi")
                .setContentText(if (command.isBlank()) "Ilovani ochish uchun bosing" else command.take(100))
                .setContentIntent(pending).setAutoCancel(true).build()
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID + 1, notification)
        }
        scheduleRestart()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (recognizer == null && SpeechRecognizer.isRecognitionAvailable(this)) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this).also { it.setRecognitionListener(this) }
            startRecognition()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
        getSharedPreferences("omnia", MODE_PRIVATE).edit().putBoolean("wake_enabled", false).apply()
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}