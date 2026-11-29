package com.jarvis.assistant

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs
import kotlin.math.max

class SignalMonitorWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("mt5_signals", Context.MODE_PRIVATE)
        val key = prefs.getString("api_key", "").orEmpty()
        val symbols = prefs.getString("symbols", "").orEmpty().split(",").map { it.trim() }.filter { it.isNotBlank() }.take(8)
        val frame = prefs.getString("frame", "M15") ?: "M15"
        if (key.isBlank() || symbols.isEmpty()) return Result.success()

        val start = prefs.getString("start_equity", "")?.toDoubleOrNull()
        val current = prefs.getString("current_equity", "")?.toDoubleOrNull()
        if (start != null && current != null && start > 0 && ((start - current) / start * 100.0) >= 5.0) {
            notify("YARASHBEK: kunlik limit", "Kunlik 5% zarar limiti kiritilgan equity bo‘yicha yetgan. Kuzatuv signallarni yubormadi.")
            return Result.success()
        }

        return try {
            val signals = symbols.mapNotNull { symbol ->
                try { scan(symbol, frame, key) } catch (_: Exception) { null }
            }
            if (signals.isNotEmpty()) notify("YARASHBEK • signal topildi", signals.joinToString("\n\n"))
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private data class Bar(val o: Double, val h: Double, val l: Double, val c: Double)

    private fun scan(symbol: String, frame: String, key: String): String? {
        val interval = mapOf("M1" to "1min", "M5" to "5min", "M15" to "15min", "M30" to "30min",
            "H1" to "1h", "H4" to "4h", "D1" to "1day", "W1" to "1week", "MN1" to "1month")[frame] ?: "15min"
        val u = "https://api.twelvedata.com/time_series?symbol=" + URLEncoder.encode(symbol, "UTF-8") +
            "&interval=" + interval + "&outputsize=80&apikey=" + URLEncoder.encode(key, "UTF-8")
        val conn = URL(u).openConnection() as HttpURLConnection
        conn.connectTimeout = 15000
        conn.readTimeout = 15000
        val body = try {
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            stream.bufferedReader().use { it.readText() }
        } finally { conn.disconnect() }
        val json = JSONObject(body)
        val values = json.optJSONArray("values") ?: return null
        val bars = (values.length() - 1 downTo 0).map { i ->
            val x = values.getJSONObject(i)
            Bar(x.getString("open").toDouble(), x.getString("high").toDouble(),
                x.getString("low").toDouble(), x.getString("close").toDouble())
        }
        if (bars.size < 30) return null
        val closes = bars.map { it.c }
        val fast = ema(closes, 9)
        val slow = ema(closes, 21)
        val ranges = bars.zipWithNext().map { (p, c) ->
            max(c.h - c.l, max(abs(c.h - p.c), abs(c.l - p.c)))
        }
        val atr = ranges.takeLast(14).average()
        val last = bars.last()
        val rsi = rsi(closes)
        val impulse = atr > 0 && abs(last.c - last.o) >= atr * 1.1
        val buy = fast > slow && last.c > last.o && impulse && rsi >= 55
        val sell = fast < slow && last.c < last.o && impulse && rsi <= 45
        if (!buy && !sell) return null
        val entry = last.c
        val sl = if (buy) entry - atr * 1.5 else entry + atr * 1.5
        val tp = if (buy) entry + atr * 3 else entry - atr * 3
        return (if (buy) "BUY" else "SELL") + " • " + symbol + " • " + frame +
            "\nEntry: " + fmt(entry) + "\nSL: " + fmt(sl) + "\nTP: " + fmt(tp)
    }

    private fun ema(v: List<Double>, period: Int): Double {
        val a = 2.0 / (period + 1.0)
        var x = v.take(period).average()
        for (n in v.drop(period)) x = a * n + (1 - a) * x
        return x
    }

    private fun rsi(v: List<Double>): Double {
        val d = v.zipWithNext().map { it.second - it.first }.takeLast(14)
        val gain = d.filter { it > 0 }.sum() / 14
        val loss = -d.filter { it < 0 }.sum() / 14
        if (loss == 0.0) return 100.0
        val rs = gain / loss
        return 100 - 100 / (1 + rs)
    }

    private fun fmt(v: Double) = String.format(java.util.Locale.US, "%.5f", v)

    private fun notify(title: String, message: String) {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "yarashbek_signals"
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(channelId, "Trading signals", NotificationManager.IMPORTANCE_HIGH))
        }
        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title).setContentText(message.take(120))
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).build()
        manager.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification)
    }
}
