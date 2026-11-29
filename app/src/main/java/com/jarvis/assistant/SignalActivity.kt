package com.jarvis.assistant

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class SignalActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private val prefs by lazy { getSharedPreferences("mt5_signals", MODE_PRIVATE) }
    private lateinit var output: TextView
    private lateinit var symbols: EditText
    private lateinit var apiKey: EditText
    private lateinit var equity: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            setBackgroundColor(0xFF101722.toInt())
        }
        fun label(value: String) = TextView(this).apply {
            text = value; textSize = 15f; setTextColor(0xFFEAF2FF.toInt())
            setPadding(0, 10, 0, 6)
        }
        val heading = TextView(this).apply {
            text = "AMARKETS MT5 • SIGNALS"; textSize = 22f
            gravity = Gravity.CENTER; setTextColor(0xFF65D9FF.toInt())
        }
        root.addView(heading)
        root.addView(label("Kuzatiladigan instrumentlar (vergul bilan)"))
        symbols = EditText(this).apply {
            setText(prefs.getString("symbols", "XAUUSD, EURUSD, GBPUSD, USDJPY"))
            setTextColor(-1); setHintTextColor(0xFF9FB2C8.toInt())
        }
        root.addView(symbols)
        root.addView(label("Twelve Data API kaliti (telefoningizda saqlanadi)"))
        apiKey = EditText(this).apply {
            inputType =  textInputTypePassword()
            setText(prefs.getString("api_key", "")); setTextColor(-1)
        }
        root.addView(apiKey)
        root.addView(label("Kun boshidagi hisob equity ($) — 5% limit nazorati uchun"))
        equity = EditText(this).apply {
            inputType = 8194
            setText(prefs.getString("day_equity", "")); setTextColor(-1)
        }
        root.addView(equity)
        val scan = Button(this).apply {
            text = "NARXLARNI TEKSHIRISH"
            setOnClickListener { scanQuotes() }
        }
        root.addView(scan)
        output = TextView(this).apply {
            text = "Hozircha signal yo‘q. API kalitini kiriting va narxlarni tekshiring."
            textSize = 15f; setTextColor(0xFFEAF2FF.toInt()); setPadding(0, 18, 0, 0)
        }
        val scroll = ScrollView(this).apply { addView(output) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun textInputTypePassword() = 129

    private fun scanQuotes() {
        val key = apiKey.text.toString().trim()
        val list = symbols.text.toString().split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val startEquity = equity.text.toString().toDoubleOrNull()
        if (key.isBlank()) { output.text = "Twelve Data API kaliti kerak. Uni ilova ichida kiriting."; return }
        if (list.isEmpty()) { output.text = "Kamida bitta instrument kiriting."; return }
        prefs.edit().putString("api_key", key).putString("symbols", symbols.text.toString())
            .putString("day_equity", equity.text.toString()).apply()
        output.text = "Narxlar olinmoqda…"
        worker.execute {
            val lines = mutableListOf<String>()
            for (symbol in list.take(8)) {
                try {
                    val url = URL("https://api.twelvedata.com/price?symbol=${symbol}&apikey=${key}")
                    val c = (url.openConnection() as HttpURLConnection).apply {
                        connectTimeout = 12000; readTimeout = 12000
                    }
                    val body = c.inputStream.bufferedReader().use { it.readText() }
                    c.disconnect()
                    val json = JSONObject(body)
                    val price = json.optString("price")
                    if (price.isNotBlank() && price != "null") lines.add("$symbol  •  $price  •  Faqat narx")
                    else lines.add("$symbol  •  Ma’lumot yo‘q: ${json.optString("message", "tekshiring")}")
                } catch (e: Exception) { lines.add("$symbol  •  Ulanish xatosi") }
            }
            runOnUiThread {
                val limit = if (startEquity != null && startEquity > 0) "\nKunlik 5% limit: ${"%.2f".format(startEquity * 0.05)} USD. Joriy equity qo‘lda kiritilmaguncha real zarar hisoblanmaydi." else "\nKunlik 5% limit: kun boshidagi equity qiymatini kiriting."
                output.text = lines.joinToString("\n") + limit +
                    "\n\nDIQQAT: bu dastlabki narx tekshiruvi. Hozircha BUY/SELL signali, MT5 hisobiga ulanish va barcha timeframe skaneri yoqilmagan."
            }
        }
    }

    override fun onDestroy() { worker.shutdownNow(); super.onDestroy() }
}