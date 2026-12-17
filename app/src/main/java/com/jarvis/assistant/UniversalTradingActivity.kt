package com.jarvis.assistant

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.max

/**
 * On-device multi-asset technical scanner.
 * Quotes are public Yahoo Finance reference data, NOT AMarkets executable quotes.
 * This screen never sends or places trading orders.
 */
class UniversalTradingActivity : Activity() {
    private val worker = Executors.newFixedThreadPool(4)
    private lateinit var results: TextView
    private lateinit var scan: Button
    private lateinit var symbolsInput: EditText
    // Yahoo Finance ticker equivalents for instruments visible in the user's AMarkets screenshots.
    // These are reference-data symbols, not guaranteed broker symbol/feed identifiers.
    private val defaults = listOf(
        "AUDCAD=X", "AUDCHF=X", "AUDJPY=X", "AUDNZD=X", "AUDUSD=X", "CADCHF=X",
        "XAUUSD=X", "XAGUSD=X", "HG=F", "PL=F",
        "EURUSD=X", "GBPUSD=X", "USDJPY=X", "USDCAD=X",
        "GC=F", "SI=F", "CL=F", "NG=F",
        "^GSPC", "^NDX", "^DJI", "^FTSE", "^GDAXI",
        "BTC-USD", "ETH-USD", "SOL-USD",
        "AAPL", "MSFT", "NVDA", "TSLA", "AMZN"
    )

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun panel() = android.graphics.drawable.GradientDrawable().apply {
        setColor(Color.rgb(25, 17, 38)); cornerRadius = dp(18).toFloat()
        setStroke(dp(1), Color.rgb(87, 61, 116))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(8, 6, 16))
            setPadding(dp(16), dp(14), dp(16), dp(12))
        }
        val header = TextView(this).apply {
            text = "XADICHA  /  UNIVERSAL MARKET SCANNER"
            textSize = 19f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(196, 160, 255))
            setPadding(0, dp(8), 0, dp(6))
        }
        root.addView(header)
        val warning = TextView(this).apply {
            text = "SIGNAL ONLY • ORDER OCHMAYDI • DEMO/TAHLIL UCHUN"
            textSize = 10f; setTextColor(Color.rgb(224, 191, 255))
            setPadding(0, 0, 0, dp(12))
        }
        root.addView(warning)

        val inputCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = panel()
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        inputCard.addView(TextView(this).apply {
            text = "INSTRUMENTLAR (Yahoo Finance tickerlari)"
            textSize = 11f; setTextColor(Color.LTGRAY)
        })
        symbolsInput = EditText(this).apply {
            setText(defaults.joinToString(", "))
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            textSize = 12f; minLines = 3; maxLines = 5
            setPadding(dp(8), dp(8), dp(8), dp(8))
            hint = "Masalan: EURUSD=X, GC=F, BTC-USD"
        }
        inputCard.addView(symbolsInput)
        root.addView(inputCard)

        scan = Button(this).apply {
            text = "BARCHA INSTRUMENTLARNI TAHLIL QILISH"
            isAllCaps = false; textSize = 12f
            setTextColor(Color.rgb(24, 12, 39))
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(119, 69, 185), Color.rgb(205, 177, 255))
            ).apply { cornerRadius = dp(14).toFloat() }
            setOnClickListener { startScan() }
        }
        root.addView(scan, LinearLayout.LayoutParams(-1, dp(52)).apply {
            topMargin = dp(12); bottomMargin = dp(12)
        })

        val scroll = ScrollView(this)
        results = TextView(this).apply {
            text = "Tayyor. Instrumentlarni tekshirib, TAHLIL tugmasini bosing."
            textSize = 13f; setTextColor(Color.rgb(235, 226, 247))
            setLineSpacing(dp(4).toFloat(), 1f)
            background = panel()
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        scroll.addView(results)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(TextView(this).apply {
            text = "Manba: Yahoo Finance ommaviy ma'lumotlari. Bu AMarkets kotirovkasi emas; broker symbol suffixlari va narxlari farq qilishi mumkin. Har bir ticker manbada mavjud bo'lishi shart. BUY/SELL signal foyda kafolati emas."
            textSize = 10f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(164, 146, 185)); setPadding(dp(4), dp(10), dp(4), 0)
        })
        setContentView(root)
    }

    private data class Signal(
        val symbol: String, val direction: String, val price: Double,
        val stop: Double, val target: Double, val rsi: Double,
        val emaFast: Double, val emaSlow: Double
    )

    private fun download(symbol: String): Signal? {
        val encoded = URLEncoder.encode(symbol.trim(), "UTF-8")
        val url = URL("https://query1.finance.yahoo.com/v8/finance/chart/$encoded?range=3mo&interval=1d")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"; connectTimeout = 10000; readTimeout = 15000
            setRequestProperty("User-Agent", "Mozilla/5.0 XADICHA-Android")
        }
        val raw = try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream.bufferedReader().use { it.readText() }
            if (code !in 200..299) throw Exception("HTTP $code")
            body
        } finally { conn.disconnect() }

        val root = JSONObject(raw).getJSONObject("chart")
        val error = root.opt("error")
        if (error != null && error != JSONObject.NULL) throw Exception("ticker topilmadi")
        val result = root.getJSONArray("result").optJSONObject(0) ?: return null
        val quote = result.getJSONObject("indicators").getJSONArray("quote").getJSONObject(0)
        val closesJson = quote.getJSONArray("close")
        val highsJson = quote.getJSONArray("high")
        val lowsJson = quote.getJSONArray("low")
        val closes = ArrayList<Double>()
        val highs = ArrayList<Double>()
        val lows = ArrayList<Double>()
        for (i in 0 until closesJson.length()) {
            if (closesJson.isNull(i) || highsJson.isNull(i) || lowsJson.isNull(i)) continue
            closes.add(closesJson.getDouble(i))
            highs.add(highsJson.getDouble(i))
            lows.add(lowsJson.getDouble(i))
        }
        if (closes.size < 55) return null

        fun ema(values: List<Double>, period: Int): Double {
            val k = 2.0 / (period + 1.0)
            var value = values.take(period).average()
            for (i in period until values.size) value = values[i] * k + value * (1.0 - k)
            return value
        }
        val fast = ema(closes, 20)
        val slow = ema(closes, 50)
        val changes = (1 until closes.size).map { closes[it] - closes[it - 1] }
        val gains = changes.takeLast(14).map { max(it, 0.0) }.average()
        val losses = changes.takeLast(14).map { max(-it, 0.0) }.average()
        val rsi = if (losses == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + gains / losses))
        val ranges = (1 until closes.size).map { i ->
            max(highs[i] - lows[i], max(abs(highs[i] - closes[i - 1]), abs(lows[i] - closes[i - 1])))
        }
        val atr = ranges.takeLast(14).average()
        val price = closes.last()
        if (atr <= 0.0 || !atr.isFinite()) return null
        val bullish = fast > slow && price > fast && rsi in 50.0..70.0
        val bearish = fast < slow && price < fast && rsi in 30.0..50.0
        val direction = when {
            bullish -> "BUY"
            bearish -> "SELL"
            else -> "WAIT"
        }
        val stop = when (direction) {
            "BUY" -> price - 1.5 * atr
            "SELL" -> price + 1.5 * atr
            else -> 0.0
        }
        val target = when (direction) {
            "BUY" -> price + 2.0 * atr
            "SELL" -> price - 2.0 * atr
            else -> 0.0
        }
        return Signal(symbol, direction, price, stop, target, rsi, fast, slow)
    }

    private fun fmt(value: Double): String = String.format(java.util.Locale.US, "%.5f", value)

    private fun startScan() {
        val symbols = symbolsInput.text.toString().split(",", "\\n", ";")
            .map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct().take(80)
        if (symbols.isEmpty()) {
            results.text = "Kamida bitta instrument tickerini kiriting."
            return
        }
        scan.isEnabled = false
        results.text = "0 / ${symbols.size} • Bozor ma'lumotlari olinmoqda…"
        val tasks = symbols.map { symbol ->
            worker.submit<Signal?> {
                try { download(symbol) } catch (e: Exception) {
                    android.util.Log.w("XADICHA_MARKET", "$symbol: ${e.message}")
                    null
                }
            }
        }
        Thread {
            val rows = tasks.mapIndexed { index, future ->
                val item = try { future.get() } catch (_: Exception) { null }
                runOnUiThread { results.text = "Tahlil: ${index + 1} / ${symbols.size}" }
                item
            }
            val valid = rows.filterNotNull()
            val display = buildString {
                append("XADICHA • MULTI-ASSET SCAN\n")
                append("So‘raldi: ${symbols.size} • Ma'lumot olindi: ${valid.size}\n\n")
                if (valid.isEmpty()) append("Ma'lumot kelmadi. Internet yoki ticker nomini tekshiring.\n")
                valid.forEach { s ->
                    append(when (s.direction) { "BUY" -> "🟢 "; "SELL" -> "🔴 "; else -> "⚪ " })
                    append("${s.symbol}  |  ${s.direction}\n")
                    append("Narx: ${fmt(s.price)}  •  RSI: ${fmt(s.rsi)}\n")
                    if (s.direction != "WAIT") {
                        append("SL: ${fmt(s.stop)}  •  TP: ${fmt(s.target)}\n")
                    }
                    append("EMA20: ${fmt(s.emaFast)}  •  EMA50: ${fmt(s.emaSlow)}\n\n")
                }
                append("Signal faqat kunlik grafik indikatorlariga asoslangan. Order yuborilmaydi.")
            }
            runOnUiThread {
                results.text = display
                scan.isEnabled = true
            }
        }.start()
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }
}
