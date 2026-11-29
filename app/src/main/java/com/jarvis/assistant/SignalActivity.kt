package com.jarvis.assistant

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.max

class SignalActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private val prefs by lazy { getSharedPreferences("mt5_signals", MODE_PRIVATE) }
    private lateinit var output: TextView
    private lateinit var symbols: EditText
    private lateinit var apiKey: EditText
    private lateinit var startEquity: EditText
    private lateinit var currentEquity: EditText
    private lateinit var timeframe: Spinner
    private lateinit var scanButton: Button

    private val frames = listOf(
        "M1" to "1min", "M5" to "5min", "M15" to "15min", "M30" to "30min",
        "H1" to "1h", "H4" to "4h", "D1" to "1day", "W1" to "1week", "MN1" to "1month"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 24, 22, 20)
            setBackgroundColor(Color.rgb(13, 22, 35))
        }
        fun label(value: String) = TextView(this).apply {
            text = value; textSize = 14f; setTextColor(Color.rgb(221, 233, 247))
            setPadding(0, 12, 0, 5)
        }
        val heading = TextView(this).apply {
            text = "AMARKETS MT5 • SIGNAL ROBOT"
            textSize = 21f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(75, 211, 255)); setPadding(0, 4, 0, 12)
        }
        root.addView(heading)
        root.addView(label("Instrumentlar (Twelve Data formatida, vergul bilan)"))
        symbols = EditText(this).apply {
            setSingleLine(false); minLines = 2
            setText(prefs.getString("symbols", "XAU/USD, EUR/USD, GBP/USD, BTC/USD"))
            setTextColor(Color.WHITE); setHintTextColor(Color.LTGRAY)
        }
        root.addView(symbols)
        root.addView(label("Timeframe"))
        timeframe = Spinner(this).apply {
            adapter = ArrayAdapter(this@SignalActivity, android.R.layout.simple_spinner_dropdown_item, frames.map { it.first })
            val saved = prefs.getString("frame", "M15")
            setSelection(frames.indexOfFirst { it.first == saved }.coerceAtLeast(0))
        }
        root.addView(timeframe)
        root.addView(label("Twelve Data API kaliti"))
        apiKey = EditText(this).apply {
            inputType = 129; setText(prefs.getString("api_key", ""))
            setTextColor(Color.WHITE)
        }
        root.addView(apiKey)
        root.addView(label("Kun boshidagi equity (hisob valyutasida)"))
        startEquity = EditText(this).apply {
            inputType = 8194; setText(prefs.getString("start_equity", ""))
            setTextColor(Color.WHITE); hint = "Masalan: 1000"
        }
        root.addView(startEquity)
        root.addView(label("Hozirgi equity (qo‘lda yangilang)"))
        currentEquity = EditText(this).apply {
            inputType = 8194; setText(prefs.getString("current_equity", ""))
            setTextColor(Color.WHITE); hint = "Masalan: 980"
        }
        root.addView(currentEquity)
        scanButton = Button(this).apply {
            text = "SIGNALLARNI TEKSHIRISH"
            setOnClickListener { scanMarkets() }
        }
        root.addView(scanButton)
        output = TextView(this).apply {
            text = "Tayyor. API kalitini kiriting va instrumentlarni tanlang."
            textSize = 14f; setTextColor(Color.WHITE); setPadding(0, 16, 0, 12)
        }
        val scroll = ScrollView(this).apply { addView(output) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val footer = TextView(this).apply {
            text = "FAQAT SIGNAL • BITIMNI O‘ZINGIZ OCHASIZ • AVTOSAVDO YO‘Q"
            textSize = 11f; gravity = Gravity.CENTER; setTextColor(Color.rgb(255, 195, 90))
        }
        root.addView(footer)
        setContentView(root)
    }

    private data class Candle(val open: Double, val high: Double, val low: Double, val close: Double)

    private fun scanMarkets() {
        val key = apiKey.text.toString().trim()
        val instruments = symbols.text.toString().split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val frame = frames[timeframe.selectedItemPosition]
        val dayStart = startEquity.text.toString().toDoubleOrNull()
        val nowEquity = currentEquity.text.toString().toDoubleOrNull()
        if (key.isBlank()) { output.text = "Twelve Data API kalitini kiriting."; return }
        if (instruments.isEmpty()) { output.text = "Kamida bitta instrument kiriting."; return }
        if (dayStart == null || dayStart <= 0 || nowEquity == null || nowEquity < 0) {
            output.text = "5% kunlik limitni tekshirish uchun kun boshidagi va hozirgi equity qiymatini kiriting."
            return
        }
        prefs.edit().putString("api_key", key).putString("symbols", symbols.text.toString())
            .putString("frame", frame.first).putString("start_equity", dayStart.toString())
            .putString("current_equity", nowEquity.toString()).apply()

        val lossPct = ((dayStart - nowEquity) / dayStart * 100.0).coerceAtLeast(0.0)
        if (lossPct >= 5.0) {
            output.text = "⛔ KUNLIK LIMITGA YETDI\nZarar: %.2f%%\n5%% limitdan oshdi. Yangi signal olishni to‘xtating.".format(Locale.US, lossPct)
            return
        }
        scanButton.isEnabled = false
        output.text = "Bozor ma’lumotlari olinmoqda…"
        worker.execute {
            val results = mutableListOf<String>()
            for (symbol in instruments.take(8)) {
                try {
                    results.add(analyze(symbol, frame.second, key, frame.first))
                } catch (e: Exception) {
                    results.add("$symbol • Ma’lumot olinmadi: ${e.message ?: "ulanish xatosi"}")
                }
            }
            runOnUiThread {
                scanButton.isEnabled = true
                output.text = "AMARKETS MT5 SIGNAL MONITOR\nTF: ${frame.first}\nKunlik equity pasayishi: %.2f%% (limit 5%%)\n\n".format(Locale.US, lossPct) +
                    results.joinToString("\n\n") +
                    "\n\nEslatma: narxlar tashqi Twelve Data manbasidan. AMarkets kotirovkasi bilan farq qilishi mumkin. Signal kafolat emas; order ochilmaydi."
            }
        }
    }

    private fun analyze(symbol: String, interval: String, key: String, frameName: String): String {
        val encodedSymbol = URLEncoder.encode(symbol, "UTF-8")
        val url = URL("https://api.twelvedata.com/time_series?symbol=$encodedSymbol&interval=$interval&outputsize=80&apikey=${URLEncoder.encode(key, "UTF-8")}")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"; connectTimeout = 15000; readTimeout = 15000
        }
        val body = try {
            val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            stream.bufferedReader().use { it.readText() }
        } finally { connection.disconnect() }
        val json = JSONObject(body)
        if (json.has("status") && json.optString("status") == "error") {
            return "$symbol • API: ${json.optString("message", "xatolik")}"
        }
        val values = json.optJSONArray("values") ?: return "$symbol • Shamlar topilmadi"
        val candles = mutableListOf<Candle>()
        for (i in values.length() - 1 downTo 0) {
            val item = values.getJSONObject(i)
            candles.add(Candle(item.getString("open").toDouble(), item.getString("high").toDouble(),
                item.getString("low").toDouble(), item.getString("close").toDouble()))
        }
        if (candles.size < 30) return "$symbol • Signal uchun shamlar yetarli emas"
        val closes = candles.map { it.close }
        val emaFast = ema(closes, 9)
        val emaSlow = ema(closes, 21)
        val atr = atr(candles, 14)
        val last = candles.last()
        val bodySize = abs(last.close - last.open)
        val rsi = rsi(closes, 14)
        if (atr <= 0.0) return "$symbol • ATR hisoblanmadi"
        val impulse = bodySize >= atr * 1.1
        val buy = emaFast > emaSlow && last.close > last.open && impulse && rsi >= 55.0
        val sell = emaFast < emaSlow && last.close < last.open && impulse && rsi <= 45.0
        val direction = when { buy -> "BUY"; sell -> "SELL"; else -> "KUTISH" }
        if (direction == "KUTISH") return "$symbol • $frameName: KUTISH\nNarx: ${fmt(last.close)} | RSI: ${fmt(rsi)} | Impuls: ${if (impulse) "bor" else "yo‘q"}"
        val entry = last.close
        val stop = if (buy) entry - atr * 1.5 else entry + atr * 1.5
        val target = if (buy) entry + atr * 3.0 else entry - atr * 3.0
        return "🔔 $direction • $symbol • $frameName\nEntry: ${fmt(entry)}\nSL: ${fmt(stop)}\nTP: ${fmt(target)}\nRSI: ${fmt(rsi)} • Risk/Reward: 1:2"
    }

    private fun ema(values: List<Double>, period: Int): Double {
        val alpha = 2.0 / (period + 1.0)
        var value = values.take(period).average()
        for (v in values.drop(period)) value = alpha * v + (1.0 - alpha) * value
        return value
    }

    private fun atr(candles: List<Candle>, period: Int): Double {
        val ranges = candles.zipWithNext().map { (prev, cur) ->
            max(cur.high - cur.low, max(abs(cur.high - prev.close), abs(cur.low - prev.close)))
        }
        return ranges.takeLast(period).average()
    }

    private fun rsi(closes: List<Double>, period: Int): Double {
        val changes = closes.zipWithNext().map { it.second - it.first }.takeLast(period)
        val gains = changes.filter { it > 0 }.sum() / period
        val losses = -changes.filter { it < 0 }.sum() / period
        if (losses == 0.0) return 100.0
        val rs = gains / losses
        return 100.0 - (100.0 / (1.0 + rs))
    }

    private fun fmt(value: Double) = String.format(Locale.US, "%.5f", value)

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }
}
