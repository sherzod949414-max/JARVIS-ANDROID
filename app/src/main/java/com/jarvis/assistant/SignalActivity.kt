package com.jarvis.assistant

import android.app.Activity
import android.os.Bundle
import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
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
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.ExistingPeriodicWorkPolicy
import java.util.concurrent.TimeUnit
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
    private lateinit var monitorButton: Button

    private val frames = listOf(
        "M1" to "1min", "M5" to "5min", "M15" to "15min", "M30" to "30min",
        "H1" to "1h", "H4" to "4h", "D1" to "1day", "W1" to "1week", "MN1" to "1month"
    )

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun panel(color: Int, radius: Int = 18): android.graphics.drawable.GradientDrawable =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), Color.rgb(43, 61, 82))
        }

    private fun makeLabel(value: String): TextView = TextView(this).apply {
        text = value.uppercase(Locale.getDefault())
        textSize = 11f
        letterSpacing = 0.08f
        setTextColor(Color.rgb(137, 161, 187))
        setPadding(0, dp(13), 0, dp(6))
    }

    private fun styleInput(view: EditText) {
        view.textSize = 15f
        view.setTextColor(Color.WHITE)
        view.setHintTextColor(Color.rgb(111, 132, 155))
        view.setPadding(dp(14), dp(12), dp(14), dp(12))
        view.background = panel(Color.rgb(17, 31, 48), 12)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(7, 16, 29))
        }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(20))
        }
        scroll.addView(content)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = panel(Color.rgb(10, 27, 43), 24)
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }
        val brand = TextView(this).apply {
            text = "SIGNAL.AI  /  SMART MARKET INTELLIGENCE"
            textSize = 10f; letterSpacing = 0.12f
            setTextColor(Color.rgb(65, 211, 190))
        }
        val heading = TextView(this).apply {
            text = "SIGNAL.AI\nTrading Intelligence"
            textSize = 27f; setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(Color.WHITE); setPadding(0, dp(8), 0, dp(4))
        }
        val subtitle = TextView(this).apply {
            text = "Trend • Momentum • Impulse confirmation"
            textSize = 13f; setTextColor(Color.rgb(158, 178, 200))
        }
        val pill = TextView(this).apply {
            text = "●  MARKET SCANNER  •  MT5 BRIDGE PENDING"
            textSize = 10f; letterSpacing = 0.06f
            setTextColor(Color.rgb(87, 220, 174))
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = panel(Color.rgb(18, 55, 53), 30)
        }
        top.addView(brand)
        top.addView(heading)
        top.addView(subtitle)
        val pillWrap = LinearLayout(this).apply {
            setPadding(0, dp(14), 0, 0)
            addView(pill)
        }
        top.addView(pillWrap)
        content.addView(top)

        // Configured safeguards summary; not live broker account data.
        val overview = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        fun overviewTile(label: String, value: String, accent: Int): LinearLayout =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = panel(Color.rgb(13, 29, 46), 16)
                setPadding(dp(12), dp(13), dp(8), dp(13))
                addView(TextView(this@SignalActivity).apply {
                    text = label; textSize = 9f; letterSpacing = 0.07f
                    setTextColor(Color.rgb(137, 161, 187))
                })
                addView(TextView(this@SignalActivity).apply {
                    text = value; textSize = 19f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                    setTextColor(accent); setPadding(0, dp(6), 0, 0)
                })
            }
        overview.addView(overviewTile("RISK / TRADE", "0.5%", Color.rgb(65, 211, 190)),
            LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(7) })
        overview.addView(overviewTile("DAILY STOP", "5%", Color.rgb(255, 190, 92)),
            LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(7) })
        overview.addView(overviewTile("MODE", "DEMO", Color.rgb(105, 185, 245)),
            LinearLayout.LayoutParams(0, -2, 1f))
        content.addView(overview, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

        val config = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = panel(Color.rgb(12, 25, 41), 20)
            setPadding(dp(16), dp(6), dp(16), dp(16))
        }
        config.addView(makeLabel("Bozor instrumentlari"))
        symbols = EditText(this).apply {
            setSingleLine(false); minLines = 2
            setText(prefs.getString("symbols", "XAU/USD, EUR/USD, GBP/USD, BTC/USD"))
            hint = "XAU/USD, EUR/USD..."
        }
        styleInput(symbols)
        config.addView(symbols)
        config.addView(makeLabel("Timeframe"))
        timeframe = Spinner(this).apply {
            adapter = ArrayAdapter(this@SignalActivity, android.R.layout.simple_spinner_dropdown_item, frames.map { it.first })
            val saved = prefs.getString("frame", "M15")
            setSelection(frames.indexOfFirst { it.first == saved }.coerceAtLeast(0))
            background = panel(Color.rgb(17, 31, 48), 12)
        }
        config.addView(timeframe, LinearLayout.LayoutParams(-1, dp(50)))
        config.addView(makeLabel("Twelve Data API kaliti"))
        apiKey = EditText(this).apply {
            inputType = 129
            setText(prefs.getString("api_key", ""))
            hint = "API key"
        }
        styleInput(apiKey)
        config.addView(apiKey)
        content.addView(config, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })

        val risk = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = panel(Color.rgb(12, 25, 41), 20)
            setPadding(dp(16), dp(6), dp(16), dp(16))
        }
        val riskTitle = TextView(this).apply {
            text = "RISK CONTROL"
            textSize = 11f; letterSpacing = 0.1f
            setTextColor(Color.rgb(255, 190, 92)); setPadding(0, dp(8), 0, dp(4))
        }
        risk.addView(riskTitle)
        risk.addView(makeLabel("Kun boshidagi equity"))
        startEquity = EditText(this).apply {
            inputType = 8194; setText(prefs.getString("start_equity", "")); hint = "Masalan: 1000"
        }
        styleInput(startEquity); risk.addView(startEquity)
        risk.addView(makeLabel("Hozirgi equity"))
        currentEquity = EditText(this).apply {
            inputType = 8194; setText(prefs.getString("current_equity", "")); hint = "Masalan: 980"
        }
        styleInput(currentEquity); risk.addView(currentEquity)
        val limit = TextView(this).apply {
            text = "KUNLIK MAKSIMAL ZARAR  •  5%"
            textSize = 11f; setTextColor(Color.rgb(255, 190, 92))
            setPadding(0, dp(12), 0, 0)
        }
        risk.addView(limit)
        content.addView(risk, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })

        scanButton = Button(this).apply {
            text = "SCAN MARKETS   →"
            textSize = 14f; letterSpacing = 0.06f
            setTextColor(Color.rgb(5, 24, 34))
            setTypeface(null, android.graphics.Typeface.BOLD)
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(68, 224, 192), Color.rgb(73, 185, 231))
            ).apply { cornerRadius = dp(15).toFloat() }
            setOnClickListener { scanMarkets() }
        }
        content.addView(scanButton, LinearLayout.LayoutParams(-1, dp(56)).apply {
            topMargin = dp(18); bottomMargin = dp(10)
        })

        monitorButton = Button(this).apply {
            text = if (prefs.getBoolean("background_monitor", false)) "FON KUZATUVINI TO‘XTATISH" else "FONDA AVTOMATIK KUZATISHNI YOQISH"
            textSize = 12f
            setTextColor(Color.WHITE)
            background = panel(Color.rgb(25, 53, 78), 14)
            setOnClickListener { toggleBackgroundMonitor() }
        }
        content.addView(monitorButton, LinearLayout.LayoutParams(-1, dp(52)).apply {
            bottomMargin = dp(16)
        })

        val resultCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = panel(Color.rgb(12, 25, 41), 20)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val resultHeading = TextView(this).apply {
            text = "SIGNAL FEED"
            textSize = 11f; letterSpacing = 0.1f
            setTextColor(Color.rgb(65, 211, 190))
        }
        resultCard.addView(resultHeading)
        output = TextView(this).apply {
            text = "Scanner tayyor. API kalitini kiriting va bozorni tekshiring."
            textSize = 14f; setTextColor(Color.rgb(225, 235, 245))
            setPadding(0, dp(12), 0, dp(4))
            setLineSpacing(dp(4).toFloat(), 1f)
        }
        resultCard.addView(output)
        content.addView(resultCard)

        val footer = TextView(this).apply {
            text = "MT5 AUTO-TRADE EA VPS’DA ISHLAYDI  •  APK BILAN VPS ALOQASI HALI ULANMAGAN"
            textSize = 9f; gravity = Gravity.CENTER
            letterSpacing = 0.04f; setTextColor(Color.rgb(111, 132, 155))
            setPadding(0, dp(18), 0, dp(8))
        }
        content.addView(footer)
        setContentView(page)
    }

    private fun saveMonitorSettings(): Boolean {
        val key = apiKey.text.toString().trim()
        val instruments = symbols.text.toString().split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (key.isBlank() || instruments.isEmpty()) {
            output.text = "Avtomatik kuzatuv uchun API kaliti va kamida bitta instrument kiriting."
            return false
        }
        prefs.edit().putString("api_key", key).putString("symbols", symbols.text.toString())
            .putString("frame", frames[timeframe.selectedItemPosition].first)
            .putString("start_equity", startEquity.text.toString())
            .putString("current_equity", currentEquity.text.toString()).apply()
        return true
    }

    private fun toggleBackgroundMonitor() {
        val wm = WorkManager.getInstance(this)
        if (prefs.getBoolean("background_monitor", false)) {
            wm.cancelUniqueWork("signalai_signal_monitor")
            prefs.edit().putBoolean("background_monitor", false).apply()
            monitorButton.text = "FONDA AVTOMATIK KUZATISHNI YOQISH"
            output.text = "Fon kuzatuvi to‘xtatildi."
            return
        }
        if (!saveMonitorSettings()) return
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 701)
        }
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val request = PeriodicWorkRequestBuilder<SignalMonitorWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints).build()
        wm.enqueueUniquePeriodicWork("signalai_signal_monitor", ExistingPeriodicWorkPolicy.UPDATE, request)
        prefs.edit().putBoolean("background_monitor", true).apply()
        monitorButton.text = "FON KUZATUVINI TO‘XTATISH"
        output.text = "Fon kuzatuvi yoqildi. Android imkoniyatiga ko‘ra taxminan har 15 daqiqada bozor tekshiriladi. Signal topilsa bildirishnoma keladi."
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
                output.text = "SIGNAL.AI MARKET SCANNER (Twelve Data feed)\nTF: ${frame.first}\nKunlik equity pasayishi: %.2f%% (limit 5%%)\n\n".format(Locale.US, lossPct) +
                    results.joinToString("\n\n") +
                    "\n\nEslatma: narxlar Twelve Data manbasidan; AMarkets MT5 kotirovkasidan farq qilishi mumkin. Bu skaner MT5 robotiga ulanmagan va order yubormaydi. Avtomatik savdo Windows VPS ichidagi MT5 EA orqali bajariladi."
            }
        }
    }

    private fun analyze(symbol: String, interval: String, key: String, frameName: String): String {
        val encodedSymbol = URLEncoder.encode(symbol, "UTF-8")
        val url = URL("https://api.twelvedata.com/time_series?symbol=$encodedSymbol&interval=$interval&outputsize=250&apikey=${URLEncoder.encode(key, "UTF-8")}")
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
        if (candles.size < 210) return "$symbol • Signal uchun shamlar yetarli emas"
        val closes = candles.map { it.close }
        val ema9 = ema(closes, 9)
        val ema21 = ema(closes, 21)
        val ema50 = ema(closes, 50)
        val ema200 = ema(closes, 200)
        val atr = atr(candles, 14)
        val last = candles.last()
        val rsiValue = rsi(closes, 14)
        if (atr <= 0.0) return "$symbol • ATR hisoblanmadi"
        val candleRange = (last.high - last.low).coerceAtLeast(0.0000001)
        val bodyRatio = abs(last.close - last.open) / candleRange
        val impulse = abs(last.close - last.open) >= atr * 0.8 && bodyRatio >= 0.60
        val macdLine = ema(closes, 12) - ema(closes, 26)
        val macdBull = macdLine > 0.0
        val macdBear = macdLine < 0.0
        val previous = candles.dropLast(1).takeLast(20)
        val breakoutUp = previous.isNotEmpty() && last.close > previous.maxOf { it.high }
        val breakoutDown = previous.isNotEmpty() && last.close < previous.minOf { it.low }
        val closeNearHigh = (last.close - last.low) / candleRange >= 0.70
        val closeNearLow = (last.high - last.close) / candleRange >= 0.70
        val buyTrend = ema9 > ema21 && ema21 > ema50 && last.close > ema50 && ema50 > ema200
        val sellTrend = ema9 < ema21 && ema21 < ema50 && last.close < ema50 && ema50 < ema200
        val buyScore = listOf(buyTrend, rsiValue in 52.0..70.0, macdBull, impulse && last.close > last.open, closeNearHigh, breakoutUp).count { it }
        val sellScore = listOf(sellTrend, rsiValue in 30.0..48.0, macdBear, impulse && last.close < last.open, closeNearLow, breakoutDown).count { it }
        val buy = buyTrend && buyScore >= 4
        val sell = sellTrend && sellScore >= 4
        val direction = when { buy -> "BUY"; sell -> "SELL"; else -> "KUTISH" }
        if (direction == "KUTISH") return "$symbol • $frameName: KUTISH\\nKuch: BUY $buyScore/6 | SELL $sellScore/6\\nRSI: ${fmt(rsiValue)} | Trend: ${if (ema9 > ema21) "UP" else "DOWN/FLAT"}"
        val entry = last.close
        val stop = if (buy) entry - atr * 1.5 else entry + atr * 1.5
        val risk = abs(entry - stop)
        val tp1 = if (buy) entry + risk else entry - risk
        val tp2 = if (buy) entry + risk * 2.0 else entry - risk * 2.0
        val tp3 = if (buy) entry + risk * 3.0 else entry - risk * 3.0
        val score = if (buy) buyScore else sellScore
        return "🔔 $direction • $symbol • $frameName\\nKuch: $score/6 • Trend tasdiqlandi\\nEntry: ${fmt(entry)}\\nSL: ${fmt(stop)}\\nTP1: ${fmt(tp1)}\\nTP2: ${fmt(tp2)}\\nTP3: ${fmt(tp3)}\\nRSI: ${fmt(rsiValue)} • Risk/Reward: 1:1 / 1:2 / 1:3"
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
