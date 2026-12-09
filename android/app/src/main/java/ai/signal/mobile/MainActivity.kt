package ai.signal.mobile

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.OutputStreamWriter
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private lateinit var api: EditText
    private lateinit var prompt: EditText
    private lateinit var output: TextView
    private lateinit var status: TextView
    private lateinit var connect: Button
    private lateinit var agents: Button
    private lateinit var send: Button
    private lateinit var batchTest: Button
    private lateinit var batchStatus: Button
    private lateinit var batchResults: Button
    private var activeBatchId: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(9, 15, 29)
        window.navigationBarColor = Color.rgb(9, 15, 29)
        val prefs = getSharedPreferences("omnia", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 26, 22, 22)
            setBackgroundColor(Color.rgb(9, 15, 29))
        }
        fun text(value: String, size: Float, color: Int = Color.WHITE) = TextView(this).apply {
            this.text = value
            textSize = size
            setTextColor(color)
            setPadding(0, 8, 0, 8)
        }
        fun field(hintText: String, multi: Boolean = false) = EditText(this).apply {
            hint = hintText
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            textSize = 15f
            setSingleLine(!multi)
            if (multi) minLines = 3
            setPadding(14, 10, 14, 10)
            setBackgroundColor(Color.rgb(25, 35, 53))
        }
        root.addView(text("OMNIA", 30f))
        root.addView(text("PERSONAL AI • ANDROID CLIENT", 12f, Color.LTGRAY))
        status = text("Holat: server manzili kiritilmagan", 14f, Color.YELLOW)
        root.addView(status)
        api = field("Backend HTTPS manzili, masalan https://api.example.com")
        api.setText(prefs.getString("api_base", ""))
        root.addView(api)
        connect = Button(this).apply { text = "SERVERNI TEKSHIRISH" }
        root.addView(connect)
        agents = Button(this).apply { text = "AGENTLAR KATALOGI (100K, sahifalab)" }
        root.addView(agents)
        root.addView(text("OMNIA bilan suhbat", 19f))
        prompt = field("Savolingizni yozing...", true)
        root.addView(prompt)
        send = Button(this).apply { text = "YUBORISH" }
        root.addView(send)
        batchTest = Button(this).apply { text = "1 000 MUTAXASSISNI SINASH" }
        root.addView(batchTest)
        batchStatus = Button(this).apply { text = "SINOV NATIJASINI TEKSHIRISH" }
        root.addView(batchStatus)
        batchResults = Button(this).apply { text = "MUTAXASSIS JAVOBLARINI KO‘RISH" }
        root.addView(batchResults)
        output = text("Javoblar shu yerda ko‘rinadi.", 15f, Color.rgb(220, 230, 245))
        val panel = ScrollView(this).apply {
            addView(output)
            setBackgroundColor(Color.rgb(17, 26, 42))
        }
        root.addView(panel, LinearLayout.LayoutParams(-1, 0, 1f))
        root.gravity = Gravity.TOP
        setContentView(ScrollView(this).apply { addView(root) })

        activeBatchId = prefs.getString("active_batch_id", "") ?: ""
        batchTest.setOnClickListener {
            val base = baseUrl() ?: return@setOnClickListener
            prefs.edit().putString("api_base", base).apply()
            val task = "Siz o‘z sohangiz bo‘yicha mutaxassissiz. O‘z sohangizdagi oddiy bir muammoni tanlang, sababini tushuntiring, amaliy yechimni bosqichma-bosqich taklif qiling va natijani qanday tekshirishni yozing. Javobni sodda, tabiiy, grammatik jihatdan to‘g‘ri o‘zbek tilida, lotin yozuvida bering. Keraksiz ruscha va inglizcha so‘zlarni ishlatmang. Bilmagan ma’lumotingizni o‘ylab topmang."
            val payload = JSONObject().put("task", task).put("limit", 1000).toString()
            request("POST", "$base/specialists/batch/prepare", payload) { body ->
                val j = JSONObject(body)
                activeBatchId = j.optString("batch_id", "")
                prefs.edit().putString("active_batch_id", activeBatchId).apply()
                output.text = "1 000 mutaxassis uchun sinov navbatga qo‘yildi.\nBatch: $activeBatchId\n" + body
            }
        }
        batchStatus.setOnClickListener {
            val base = baseUrl() ?: return@setOnClickListener
            if (activeBatchId.isBlank()) { output.text = "Avval 1 000 mutaxassis sinovini boshlang."; return@setOnClickListener }
            request("GET", "$base/specialists/batch/$activeBatchId", null) { body ->
                val j = JSONObject(body)
                output.text = "Sinov holati: $activeBatchId\nJami: ${j.optInt("total")}\n" +
                    "Bajarildi: ${j.optInt("completed")}\nXato: ${j.optInt("failed")}\n" +
                    "Navbatda: ${j.optInt("queued")}\n\n" + body
            }
        }
        batchResults.setOnClickListener {
            val base = baseUrl() ?: return@setOnClickListener
            if (activeBatchId.isBlank()) { output.text = "Avval 1 000 mutaxassis sinovini boshlang."; return@setOnClickListener }
            request("GET", "$base/specialists/batch/$activeBatchId/results?offset=0&limit=10", null) { body ->
                output.text = "Sinov javoblaridan dastlabki 10 tasi. Ular alohida ko‘rib chiqilishi kerak; javob olindi degani sifatli deb baholandi degani emas.\\n\\n" + body
            }
        }
        connect.setOnClickListener {
            val base = baseUrl() ?: return@setOnClickListener
            prefs.edit().putString("api_base", base).apply()
            request("GET", "$base/health", null) { body ->
                val j = JSONObject(body)
                status.text = "Server: ${j.optString("service", "OMNIA")} • AI: " +
                    if (j.optBoolean("ai_connected")) "ulangan" else "API kalit sozlanmagan"
                output.text = body
            }
        }
        agents.setOnClickListener {
            val base = baseUrl() ?: return@setOnClickListener
            prefs.edit().putString("api_base", base).apply()
            request("GET", "$base/agent-registry?offset=0&limit=30", null) { body ->
                val j = JSONObject(body)
                val list = j.optJSONArray("profiles") ?: j.optJSONArray("agents")
                output.text = "OMNIA-100K\nJami: ${j.optInt("generated_profile_count", j.optInt("total"))}\n" +
                    "Hozirgi sahifa: ${list?.length() ?: 0}\n\n" + body
            }
        }
        send.setOnClickListener {
            val base = baseUrl() ?: return@setOnClickListener
            val message = prompt.text.toString().trim()
            if (message.isEmpty()) { prompt.error = "Savol kiriting"; return@setOnClickListener }
            prefs.edit().putString("api_base", base).apply()
            val payload = JSONObject().put("message", message).put("remember", true)
                .put("agent", "general").put("module_ids", org.json.JSONArray()).toString()
            request("POST", "$base/chat", payload) { body ->
                output.text = JSONObject(body).optString("answer", body)
                prompt.setText("")
            }
        }
    }

    private fun baseUrl(): String? {
        val value = api.text.toString().trim().trimEnd('/')
        if (!value.startsWith("https://")) {
            api.error = "Xavfsizlik uchun HTTPS manzil kiriting"
            return null
        }
        return value
    }

    private fun request(method: String, url: String, body: String?, done: (String) -> Unit) {
        connect.isEnabled = false
        agents.isEnabled = false
        send.isEnabled = false
        status.text = "Server bilan bog‘lanmoqda…"
        io.execute {
            try {
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = 10000
                    readTimeout = 25000
                    setRequestProperty("Accept", "application/json")
                    if (body != null) {
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    }
                }
                if (body != null) OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { it.write(body) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: "HTTP $code"
                connection.disconnect()
                main.post {
                    connect.isEnabled = true
                    agents.isEnabled = true
                    send.isEnabled = true
                    if (code in 200..299) {
                        status.text = "Ulandi • HTTP $code"
                        done(response)
                    } else {
                        status.text = "Server xatosi • HTTP $code"
                        output.text = response
                    }
                }
            } catch (e: Exception) {
                main.post {
                    connect.isEnabled = true
                    agents.isEnabled = true
                    send.isEnabled = true
                    status.text = "Ulanish xatosi"
                    output.text = e.message ?: "Noma’lum tarmoq xatosi"
                }
            }
        }
    }

    override fun onDestroy() {
        io.shutdownNow()
        super.onDestroy()
    }
}
