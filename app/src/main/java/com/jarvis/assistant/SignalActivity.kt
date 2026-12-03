package com.jarvis.assistant

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.max

class SignalActivity : Activity() {
    private val pool = Executors.newFixedThreadPool(8)
    private lateinit var output: TextView
    private lateinit var scanButton: Button
    private lateinit var timeframe: Spinner
    private val intervals = listOf("5m", "15m", "30m", "1h", "4h", "1d")

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun card(c: Int = Color.rgb(13, 29, 46)) =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(c); cornerRadius = dp(18).toFloat()
            setStroke(dp(1), Color.rgb(43, 61, 82))
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(7, 16, 29))
        }
        val scroll = ScrollView(this)
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(24))
        }
        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = card(Color.rgb(10, 27, 43))
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }
        header.addView(TextView(this).apply {
            text = "SIGNAL.AI  /  BINANCE FUTURES"
            textSize = 10f; letterSpacing = .12f
            setTextColor(Color.rgb(65, 211, 190))
        })
        header.addView(TextView(this).apply {
            text = "Futures Scanner"
            textSize = 28f; setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(Color.WHITE); setPadding(0, dp(8), 0, dp(4))
        })
        header.addView(TextView(this).apply {
            text = "USDT-M perpetual • EMA • RSI • MACD • ATR"
            textSize = 13f; setTextColor(Color.rgb(158, 178, 200))
        })
        header.addView(TextView(this).apply {
            text = "● PUBLIC MARKET DATA • SIGNAL ONLY • NO ORDERS"
            textSize = 10f; setTextColor(Color.rgb(255, 190, 92))
            setPadding(0, dp(14), 0, 0)
        })
        body.addView(header)

        val settings = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = card()
            setPadding(dp(16), dp(8), dp(16), dp(16))
        }
        settings.addView(TextView(this).apply {
            text = "TIMEFRAME"; textSize = 11f; setTextColor(Color.rgb(137, 161, 187))
            setPadding(0, dp(8), 0, dp(6))
        })
        timeframe = Spinner(this).apply {
            adapter = ArrayAdapter(this@SignalActivity,
                android.R.layout.simple_spinner_dropdown_item, intervals)
            setSelection(1)
        }
        settings.addView(timeframe, LinearLayout.LayoutParams(-1, dp(48)))
        body.addView(settings, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })

        scanButton = Button(this).apply {
            text = "BINANCE’DAGI BARCHA FUTURES’NI SKANERLASH"
            textSize = 12f; setTextColor(Color.rgb(5, 24, 34))
            setTypeface(null, android.graphics.Typeface.BOLD)
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(68, 224, 192), Color.rgb(73, 185, 231))
            ).apply { cornerRadius = dp(14).toFloat() }
            setOnClickListener { startScan() }
        }
        body.addView(scanButton, LinearLayout.LayoutParams(-1, dp(56)).apply {
            topMargin = dp(14); bottomMargin = dp(14)
        })

        val result = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = card()
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        result.addView(TextView(this).apply {
            text = "LIVE SIGNAL FEED"; textSize = 11f; letterSpacing = .1f
            setTextColor(Color.rgb(65, 211, 190))
        })
        output = TextView(this).apply {
            text = "Tayyor. Skanerlash tugmasini bosing. Internet kerak."
            textSize = 14f; setTextColor(Color.rgb(225, 235, 245))
            setPadding(0, dp(12), 0, 0); setLineSpacing(dp(4).toFloat(), 1f)
        }
        result.addView(output)
        body.addView(result)
        body.addView(TextView(this).apply {
            text = "Narxlar Binance Futures’dan olinadi. Signal narxi kafolatlangan bajarilish narxi emas. Ilova order ochmaydi; real savdo va API kalitlari ushbu versiyada yoqilmagan."
            textSize = 10f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(130, 150, 172)); setPadding(0, dp(16), 0, 0)
        })
        setContentView(root)
    }

    private fun getJson(path: String): String {
        val conn = (URL("https://fapi.binance.com$path").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"; connectTimeout = 12000; readTimeout = 15000
            setRequestProperty("User-Agent", "SIGNAL.AI-Android")
        }
        return try {
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val text = stream.bufferedReader().use { it.readText() }
            if (conn.responseCode !in 200..299) throw Exception("Binance HTTP ${conn.responseCode}: $text")
            text
        } finally { conn.disconnect() }
    }

    private data class Result(val symbol: String, val side: String, val entry: Double,
        val sl: Double, val tp1: Double, val tp2: Double, val rsi: Double, val score: Int, val volume: Double)

    private fun startScan() {
        val interval = intervals[timeframe.selectedItemPosition]
        scanButton.isEnabled = false
        output.text = "Binance Futures instrumentlari olinmoqda…"
        Thread {
            try {
                val info = JSONObject(getJson("/fapi/v1/exchangeInfo"))
                val tickers = JSONArray(getJson("/fapi/v1/ticker/24hr"))
                val volumeMap = HashMap<String, Double>()
                for (i in 0 until tickers.length()) {
                    val t = tickers.getJSONObject(i)
                    volumeMap[t.getString("symbol")] = t.optString("quoteVolume", "0").toDoubleOrNull() ?: 0.0
                }
                val symbols = mutableListOf<Pair<String, Double>>()
                val list = info.getJSONArray("symbols")
                for (i in 0 until list.length()) {
                    val s = list.getJSONObject(i)
                    val symbol = s.optString("symbol")
                    val volume = volumeMap[symbol] ?: 0.0
                    if (s.optString("status") == "TRADING" &&
                        s.optString("contractType") == "PERPETUAL" &&
                        s.optString("quoteAsset") == "USDT" && volume >= 100000.0) {
                        symbols.add(symbol to volume)
                    }
                }
                symbols.sortByDescending { it.second }
                runOnUiThread { output.text = "Topilgan instrumentlar: ${symbols.size}. Shamlar tahlil qilinmoqda…" }
                val completed = AtomicInteger(0)
                val futures = symbols.map { pair ->
                    pool.submit<Result?> {
                        try { analyze(pair.first, pair.second, interval) }
                        catch (_: Exception) { null }
                        finally {
                            val n = completed.incrementAndGet()
                            if (n % 20 == 0) runOnUiThread {
                                output.text = "Tahlil: $n / ${symbols.size} instrument…"
                            }
                        }
                    }
                }
                val found = futures.mapNotNull { it.get() }.sortedByDescending { it.score }
                val display = buildString {
                    append("BINANCE USDⓈ-M FUTURES • $interval\n")
                    append("Skanerlangan: ${symbols.size} ta faol USDT perpetual\n")
                    append("Signal topildi: ${found.size} ta\n")
                    append("24h hajm filtri: 100,000 USDT dan yuqori\n\n")
                    if (found.isEmpty()) append("Hozircha kuchli signal yo‘q. KUTISH.")
                    found.take(35).forEach { r ->
                        append(if (r.side == "LONG") "🟢 " else "🔴 ")
                        append("${r.side}  ${r.symbol}  • ${r.score}/6\n")
                        append("Entry: ${fmt(r.entry)}\nSL: ${fmt(r.sl)}\n")
                        append("TP1: ${fmt(r.tp1)}\nTP2: ${fmt(r.tp2)}\n")
                        append("RSI: ${fmt(r.rsi)} • 24h: ${fmt(r.volume / 1_000_000)}M USDT\n\n")
                    }
                    append("\nEslatma: bu faqat tahlil signali. Avtomatik order yuborilmaydi.")
                }
                runOnUiThread { output.text = display; scanButton.isEnabled = true }
            } catch (e: Exception) {
                runOnUiThread {
                    output.text = "XATOLIK: ${e.message ?: "Binance bilan aloqa yo‘q"}"
                    scanButton.isEnabled = true
                }
            }
        }.start()
    }

    private fun analyze(symbol: String, volume: Double, interval: String): Result? {
        val raw = JSONArray(getJson("/fapi/v1/klines?symbol=$symbol&interval=$interval&limit=250"))
        if (raw.length() < 210) return null
        val close = ArrayList<Double>(); val high = ArrayList<Double>(); val low = ArrayList<Double>()
        val open = ArrayList<Double>()
        // Exclude the currently forming candle.
        for (i in 0 until raw.length() - 1) {
            val k = raw.getJSONArray(i)
            open.add(k.getString(1).toDouble()); high.add(k.getString(2).toDouble())
            low.add(k.getString(3).toDouble()); close.add(k.getString(4).toDouble())
        }
        val e9 = ema(close, 9); val e21 = ema(close, 21)
        val e50 = ema(close, 50); val e200 = ema(close, 200)
        val e12 = ema(close, 12); val e26 = ema(close, 26)
        val macd = close.indices.map { e12[it] - e26[it] }
        val macdSignal = ema(macd, 9)
        val histogram = macd.last() - macdSignal.last()
        val rsi = rsi(close, 14)
        val trs = (1 until close.size).map { i ->
            max(high[i] - low[i], max(abs(high[i] - close[i-1]), abs(low[i] - close[i-1])))
        }
        val atr = trs.takeLast(14).average()
        if (atr <= 0 || !atr.isFinite()) return null
        val price = close.last()
        val bullish = e9.last() > e21.last() && e21.last() > e50.last() &&
            e50.last() > e200.last() && price > e9.last()
        val bearish = e9.last() < e21.last() && e21.last() < e50.last() &&
            e50.last() < e200.last() && price < e9.last()
        val buyScore = listOf(bullish, rsi in 52.0..70.0, histogram > 0,
            close.last() > open.last(), price > e50.last(), e9.last() > e9[e9.size-2]).count { it }
        val sellScore = listOf(bearish, rsi in 30.0..48.0, histogram < 0,
            close.last() < open.last(), price < e50.last(), e9.last() < e9[e9.size-2]).count { it }
        return when {
            bullish && buyScore >= 5 && buyScore > sellScore -> {
                val sl = price - 1.5 * atr
                Result(symbol, "LONG", price, sl, price + 1.5 * atr, price + 2.0 * atr, rsi, buyScore, volume)
            }
            bearish && sellScore >= 5 && sellScore > buyScore -> {
                val sl = price + 1.5 * atr
                Result(symbol, "SHORT", price, sl, price - 1.5 * atr, price - 2.0 * atr, rsi, sellScore, volume)
            }
            else -> null
        }
    }

    private fun ema(values: List<Double>, period: Int): List<Double> {
        val alpha = 2.0 / (period + 1.0)
        val out = MutableList(values.size) { 0.0 }
        var v = values.take(period).average()
        for (i in values.indices) {
            if (i < period) out[i] = v
            else { v = alpha * values[i] + (1 - alpha) * v; out[i] = v }
        }
        return out
    }

    private fun rsi(values: List<Double>, period: Int): Double {
        val changes = values.zipWithNext().takeLast(period).map { it.second - it.first }
        val gain = changes.filter { it > 0 }.sum() / period
        val loss = -changes.filter { it < 0 }.sum() / period
        if (loss == 0.0) return 100.0
        val rs = gain / loss
        return 100.0 - 100.0 / (1.0 + rs)
    }

    private fun fmt(v: Double): String = when {
        v >= 1000 -> String.format(Locale.US, "%.2f", v)
        v >= 1 -> String.format(Locale.US, "%.4f", v)
        else -> String.format(Locale.US, "%.7f", v)
    }

    override fun onDestroy() {
        pool.shutdownNow()
        super.onDestroy()
    }
}
