package com.jarvis.assistant

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import android.text.InputType
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.concurrent.thread

class OmniaActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var feed: LinearLayout
    private lateinit var input: EditText
    private lateinit var status: TextView
    private lateinit var prefs: android.content.SharedPreferences
    private var tts: TextToSpeech? = null
    private val navy = Color.rgb(10, 16, 31)
    private val panel = Color.rgb(22, 32, 53)
    private val cyan = Color.rgb(74, 220, 235)
    private val white = Color.rgb(238, 245, 255)
    private val apiBase get() = prefs.getString("api_base", "")!!.trim().trimEnd('/')

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("omnia", MODE_PRIVATE)
        tts = TextToSpeech(this, this)
        buildUi()
        addMessage("OMNIA", "Salom. Men OMNIA — shaxsiy AI yordamchingizman. Savol bering yoki vazifa bering. Ovoz, xotira, reja va internet qidiruvi bo‘limlari tayyor.", false)
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 12)
            setBackgroundColor(navy)
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val title = TextView(this).apply {
            text = "OMNIA  ◉"; textSize = 28f; setTextColor(cyan)
            typeface = Typeface.DEFAULT_BOLD
        }
        status = TextView(this).apply {
            text = "PERSONAL AI • ONLINE READY"; textSize = 11f; setTextColor(Color.LTGRAY)
        }
        header.addView(title)
        header.addView(status)
        root.addView(header)

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 14, 0, 10) }
        actionButton(actions, "Ovoz", ::listen)
        actionButton(actions, "Reja", { sendSpecial("Ushbu maqsadim uchun aniq bosqichma-bosqich reja tuz: ") })
        actionButton(actions, "Qidiruv", { webSearch() })
        actionButton(actions, "Sozlama", { configureApi() })
        root.addView(actions)

        val scroll = ScrollView(this).apply { fillViewport = true }
        feed = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 8, 0, 8) }
        scroll.addView(feed)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val composer = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        input = EditText(this).apply {
            hint = "OMNIA ga topshiriq bering…"; setHintTextColor(Color.GRAY)
            setTextColor(white); textSize = 16f; setSingleLine(false)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setPadding(14, 12, 14, 12); setBackgroundColor(panel)
        }
        composer.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        val send = Button(this).apply { text = "YUBOR"; setTextColor(navy); setBackgroundColor(cyan); setOnClickListener { sendMessage() } }
        composer.addView(send)
        root.addView(composer)
        setContentView(root)
    }

    private fun actionButton(parent: LinearLayout, label: String, action: () -> Unit) {
        val b = Button(this).apply {
            text = label; textSize = 10f; setTextColor(cyan)
            setOnClickListener { action() }
        }
        parent.addView(b, LinearLayout.LayoutParams(0, -2, 1f))
    }

    private fun addMessage(who: String, text: String, user: Boolean) {
        runOnUiThread {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(14, 10, 14, 10)
                setBackgroundColor(if (user) Color.rgb(25, 57, 75) else panel)
            }
            val label = TextView(this).apply {
                this.text = who; textSize = 11f; setTextColor(cyan); typeface = Typeface.DEFAULT_BOLD
            }
            val body = TextView(this).apply {
                this.text = text; textSize = 15f; setTextColor(white); setPadding(0, 5, 0, 0)
            }
            card.addView(label); card.addView(body)
            val lp = LinearLayout.LayoutParams(-1, -2); lp.setMargins(0, 5, 0, 8)
            feed.addView(card, lp)
        }
    }

    private fun sendMessage() {
        val text = input.text.toString().trim()
        if (text.isEmpty()) return
        input.setText("")
        addMessage("SIZ", text, true)
        prefs.edit().putString("last_prompt", text).apply()
        askCore(text)
    }

    private fun sendSpecial(prefix: String) {
        input.setText(prefix)
        input.requestFocus()
    }

    private fun askCore(prompt: String) {
        if (apiBase.isBlank()) {
            addMessage("OMNIA", "AI server hali ulanmagan. ⚙ Sozlama orqali OMNIA server manzilini kiriting. Hozircha internet qidiruvi va telefondagi ovoz funksiyalaridan foydalanishingiz mumkin.", false)
            return
        }
        status.text = "OMNIA IS THINKING…"
        thread {
            try {
                val conn = (URL("$apiBase/chat").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 15000; readTimeout = 60000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
                val body = JSONObject().put("message", prompt)
                    .put("user_id", "android-owner").toString()
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val response = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(response)
                val answer = json.optString("answer", json.optString("response", json.optString("reply", response)))
                addMessage("OMNIA", answer, false)
                tts?.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "omnia-reply")
                runOnUiThread { status.text = "PERSONAL AI • READY" }
            } catch (e: Exception) {
                addMessage("OMNIA", "Server bilan bog‘lanishda xatolik: ${e.message}. Server manzili va internetni tekshiring.", false)
                runOnUiThread { status.text = "SERVER CONNECTION NEEDED" }
            }
        }
    }

    private fun configureApi() {
        val field = EditText(this).apply {
            hint = "https://sizning-omnia-serveringiz.onrender.com"
            setText(apiBase)
            inputType = InputType.TYPE_TEXT_VARIATION_URI
        }
        AlertDialogBuilder.show(this, field) {
            prefs.edit().putString("api_base", field.text.toString().trim()).apply()
            status.text = if (apiBase.isBlank()) "SERVER NOT CONNECTED" else "SERVER ADDRESS SAVED"
            Toast.makeText(this, "Server manzili saqlandi", Toast.LENGTH_SHORT).show()
        }
    }

    private fun listen() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Bu telefonda ovoz tanish mavjud emas", Toast.LENGTH_LONG).show(); return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "uz-UZ")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "OMNIA ga gapiring")
        }
        try { startActivityForResult(intent, 71) } catch (_: Exception) {
            Toast.makeText(this, "Ovozli kiritish ishga tushmadi", Toast.LENGTH_SHORT).show()
        }
    }

    @Deprecated("Deprecated by Android, retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 71 && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) { input.setText(spoken); sendMessage() }
        }
    }

    private fun webSearch() {
        val q = input.text.toString().trim().ifBlank { prefs.getString("last_prompt", "sun'iy intellekt yangiliklari") ?: "sun'iy intellekt" }
        startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/search?q=" + android.net.Uri.encode(q))))
    }

    override fun onInit(statusCode: Int) {
        if (statusCode == TextToSpeech.SUCCESS) tts?.language = Locale("uz", "UZ")
    }

    override fun onDestroy() {
        tts?.stop(); tts?.shutdown()
        super.onDestroy()
    }
}

private object AlertDialogBuilder {
    fun show(activity: Activity, field: EditText, save: () -> Unit) {
        android.app.AlertDialog.Builder(activity)
            .setTitle("OMNIA server sozlamasi")
            .setMessage("AI javoblari uchun ishlayotgan OMNIA API manzilini kiriting.")
            .setView(field)
            .setPositiveButton("Saqlash") { _, _ -> save() }
            .setNegativeButton("Bekor qilish", null)
            .show()
    }
}
