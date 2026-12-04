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
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.RejectedExecutionException

class OmniaActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var feed: LinearLayout
    private lateinit var input: EditText
    private lateinit var status: TextView
    private lateinit var prefs: android.content.SharedPreferences
    private var tts: TextToSpeech? = null
    private var selectedAgent = "general"
    // Bounded background I/O keeps network work away from the UI thread.
    private val io = ThreadPoolExecutor(3, 3, 30L, TimeUnit.SECONDS,
        LinkedBlockingQueue(32), ThreadPoolExecutor.AbortPolicy())
    @Volatile private var activityDestroyed = false

    private fun runIo(task: () -> Unit) {
        try {
            io.execute { if (!activityDestroyed) task() }
        } catch (_: RejectedExecutionException) {
            runOnUiThread {
                if (!activityDestroyed) {
                    status.text = "BAND • QAYTA URINIB KO‘RING"
                    Toast.makeText(this, "OMNIA band. Birozdan keyin qayta urinib ko‘ring.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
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
        actionButton(actions, "Reja", { createPlanFromInput() })
        actionButton(actions, "Xotira", { openMemory() })
        actionButton(actions, "Qidiruv", { webSearch() })
        actionButton(actions, "Sozlama", { configureApi() })
        root.addView(actions)
        val agentRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actionButton(agentRow, "1 000 MUTAXASSIS", ::openSpecialists)
        actionButton(agentRow, "EKO TIZIM", ::openEcosystem)
        actionButton(agentRow, "OCHIQ BILIM", ::importOpenKnowledge)
        root.addView(agentRow)
        val modelRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actionButton(modelRow, "KO‘P MODEL TAHLILI", ::openMultiModel)
        root.addView(modelRow)

        val scroll = ScrollView(this).apply { setFillViewport(true) }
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
            if (activityDestroyed) return@runOnUiThread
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


    private fun openSpecialists() {
        if (apiBase.isBlank()) {
            addMessage("OMNIA", "1 000 mutaxassis katalogini ko‘rish uchun Sozlama orqali OMNIA API serverini ulang.", false)
            return
        }
        runOnUiThread { if (!activityDestroyed) status.text = "MUTAXASSISLAR YUKLANMOQDA…" }
        runIo {
            try {
                val conn = (URL("$apiBase/agents?offset=0&limit=1000").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"; connectTimeout = 10000; readTimeout = 30000
                }
                val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                val raw = stream.bufferedReader().use { it.readText() }
                if (conn.responseCode !in 200..299) throw Exception(raw.take(300))
                val payload = JSONObject(raw)
                val rows = payload.optJSONArray("agents") ?: throw Exception("Agentlar ro‘yxati topilmadi")
                val items = ArrayList<JSONObject>()
                val labels = ArrayList<String>()
                for (i in 0 until rows.length()) {
                    val item = rows.optJSONObject(i) ?: continue
                    items.add(item)
                    labels.add(item.optString("name", item.optString("id")) +
                        "  •  " + item.optString("category"))
                }
                runOnUiThread {
                    if (activityDestroyed) return@runOnUiThread
                    status.text = "1 000 MUTAXASSIS • READY"
                    val search = EditText(this).apply {
                        hint = "Mutaxassis yoki soha bo‘yicha qidirish…"
                        setSingleLine(true); setTextColor(white); setHintTextColor(Color.GRAY)
                        setPadding(18, 14, 18, 14); setBackgroundColor(panel)
                    }
                    val list = ListView(this).apply {
                        divider = android.graphics.drawable.ColorDrawable(Color.rgb(45, 60, 82))
                        dividerHeight = 1
                    }
                    val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, ArrayList(labels))
                    list.adapter = adapter
                    val dialogContent = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(18, 8, 18, 8)
                        setBackgroundColor(navy)
                        addView(search)
                        addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
                    }
                    val dialog = android.app.AlertDialog.Builder(this)
                        .setTitle("OMNIA • 1 000 MUTAXASSIS")
                        .setView(dialogContent)
                        .setNegativeButton("Yopish", null)
                        .create()
                    list.setOnItemClickListener { _, _, position, _ ->
                        val selected = adapter.getItem(position) ?: return@setOnItemClickListener
                        val found = items.firstOrNull {
                            (it.optString("name", it.optString("id")) + "  •  " + it.optString("category")) == selected
                        } ?: return@setOnItemClickListener
                        selectedAgent = found.optString("id", "general")
                        val name = found.optString("name", selectedAgent)
                        status.text = "AGENT: " + name.uppercase(Locale.getDefault())
                        addMessage("OMNIA • MUTAXASSIS", "$name tanlandi. Uning alohida bilim bazasi uchun internet tadqiqoti boshlanmoqda.", false)
                        researchSpecialist(selectedAgent, name)
                        dialog.dismiss()
                    }
                    search.addTextChangedListener(object : android.text.TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                            val query = s?.toString()?.trim()?.lowercase(Locale.getDefault()).orEmpty()
                            adapter.clear()
                            items.forEach { item ->
                                val label = item.optString("name", item.optString("id")) +
                                    "  •  " + item.optString("category")
                                if (query.isBlank() || label.lowercase(Locale.getDefault()).contains(query) ||
                                    item.optString("description").lowercase(Locale.getDefault()).contains(query)) {
                                    adapter.add(label)
                                }
                            }
                            adapter.notifyDataSetChanged()
                        }
                        override fun afterTextChanged(s: android.text.Editable?) {}
                    })
                    dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
                    dialog.show()
                    dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.92).toInt(),
                        (resources.displayMetrics.heightPixels * 0.82).toInt())
                }
            } catch (e: Exception) {
                addMessage("OMNIA", "Mutaxassislar katalogini yuklashda xatolik: ${e.message}", false)
                runOnUiThread { if (!activityDestroyed) status.text = "AGENT DIRECTORY OFFLINE" }
            }
        }
    }



    private fun importOpenKnowledge() {
        val coreIds = setOf("general","voice","memory","research","phone","planner","coding","business","finance","documents","calendar","translator","creative","communications","smarthome","orchestrator","cyber","data","science","education","health","legal","travel","devices","engineering","strategist")
        if (selectedAgent in coreIds) {
            addMessage("OMNIA • OCHIQ BILIM", "Avval 1 000 MUTAXASSIS katalogidan mutaxassis tanlang. Ochiq ilmiy bilim aynan uning bazasiga saqlanadi.", false)
            return
        }
        if (apiBase.isBlank()) {
            addMessage("OMNIA • OCHIQ BILIM", "Avval Sozlama orqali OMNIA backend serverini ulang.", false)
            return
        }
        val queryField = EditText(this).apply {
            hint = "Masalan: robotics reinforcement learning"
            setText(prefs.getString("last_prompt", "") ?: "")
            setSingleLine(true)
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("Ochiq ilmiy bilimni yig‘ish")
            .setMessage("OMNIA OpenAlex bazasidan CC-BY litsenziyali ochiq ilmiy ishlarni izlaydi.")
            .setView(queryField)
            .setNegativeButton("Bekor qilish", null)
            .setPositiveButton("Izlash va saqlash") { _, _ ->
                val query = queryField.text.toString().trim()
                if (query.length < 2) {
                    addMessage("OMNIA • OCHIQ BILIM", "Qidiruv mavzusini kiriting.", false)
                    return@setPositiveButton
                }
                status.text = "OCHIQ ILMIY MANBALAR YUKLANMOQDA…"
                runIo {
                    try {
                        val conn = (URL(apiBase + "/knowledge/" + selectedAgent + "/openalex").openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"; connectTimeout = 10000; readTimeout = 45000
                            doOutput = true
                            setRequestProperty("Content-Type", "application/json")
                        }
                        val body = JSONObject().put("query", query).put("limit", 8).toString()
                        conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                        val raw = stream.bufferedReader().use { it.readText() }
                        if (conn.responseCode !in 200..299) throw Exception(raw.take(300))
                        val data = JSONObject(raw)
                        val message = "Mutaxassis: " + data.optString("specialist") +
                            "\nMavzu: " + query +
                            "\nTopildi: " + data.optInt("found") +
                            "\nCC-BY talabiga mos: " + data.optInt("eligible_cc_by") +
                            "\nBilim bazasiga saqlandi: " + data.optInt("saved") +
                            "\n\nBu manbali bilimlar bazasini boyitadi; AI modelining vaznlarini qayta o‘qitmaydi."
                        addMessage("OMNIA • OCHIQ BILIM", message, false)
                        runOnUiThread { if (!activityDestroyed) status.text = "OPEN KNOWLEDGE • SAVED" }
                    } catch (e: Exception) {
                        addMessage("OMNIA • OCHIQ BILIM", "Ochiq bilimni yuklashda xatolik: " + e.message, false)
                        runOnUiThread { if (!activityDestroyed) status.text = "OPEN KNOWLEDGE ERROR" }
                    }
                }
            }.show()
    }

    private fun openMultiModel() {
        if (apiBase.isBlank()) {
            addMessage("OMNIA • KO‘P MODEL", "Avval Sozlama orqali OMNIA backend serverini ulang.", false)
            return
        }
        runOnUiThread { if (!activityDestroyed) status.text = "AI MODELLAR ANIQLANMOQDA…" }
        runIo {
            try {
                val modelsConn = (URL("$apiBase/models").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"; connectTimeout = 10000; readTimeout = 20000
                }
                val modelsStream = if (modelsConn.responseCode in 200..299) modelsConn.inputStream else modelsConn.errorStream
                val modelsRaw = modelsStream.bufferedReader().use { it.readText() }
                if (modelsConn.responseCode !in 200..299) throw Exception(modelsRaw.take(250))
                val providers = JSONObject(modelsRaw).optJSONArray("providers") ?: org.json.JSONArray()
                if (providers.length() < 2) {
                    addMessage("OMNIA • KO‘P MODEL", "Kamida 2 ta AI provayder serverda sozlanishi kerak. AI kalitlarini Android ilovasiga emas, backend server muhitiga joylashtiring.", false)
                    runOnUiThread { if (!activityDestroyed) status.text = "2+ PROVIDERS REQUIRED" }
                    return@runIo
                }
                val names = ArrayList<String>()
                for (i in 0 until providers.length()) {
                    val p = providers.optJSONObject(i) ?: continue
                    names.add(p.optString("name") + " • " + p.optString("model"))
                }
                runOnUiThread {
                    if (activityDestroyed) return@runOnUiThread
                    val promptField = EditText(this).apply {
                        hint = "Modellarga beriladigan savol yoki vazifa"
                        setText(input.text.toString().trim().ifBlank { prefs.getString("last_prompt", "") ?: "" })
                        setTextColor(white); setHintTextColor(Color.GRAY)
                    }
                    val selected = BooleanArray(names.size) { true }
                    android.app.AlertDialog.Builder(this)
                        .setTitle("Parallel AI tahlili • ${names.size} provayder")
                        .setMultiChoiceItems(names.toTypedArray(), selected) { _, which, checked -> selected[which] = checked }
                        .setView(promptField)
                        .setNegativeButton("Bekor qilish", null)
                        .setPositiveButton("Taqqoslab tahlil qilish") { _, _ ->
                            val prompt = promptField.text.toString().trim()
                            val chosen = org.json.JSONArray()
                            names.forEachIndexed { index, label ->
                                if (selected[index]) chosen.put(label.substringBefore(" • "))
                            }
                            if (prompt.length < 3 || chosen.length() < 2) {
                                addMessage("OMNIA • KO‘P MODEL", "Kamida 2 ta model va 3 belgidan uzun topshiriq tanlang.", false)
                                return@setPositiveButton
                            }
                            runIo {
                                try {
                                    runOnUiThread { if (!activityDestroyed) status.text = "MODELLAR PARALLEL ISHLAMOQDA…" }
                                    val conn = (URL("$apiBase/multi-model").openConnection() as HttpURLConnection).apply {
                                        requestMethod = "POST"; connectTimeout = 10000; readTimeout = 100000
                                        doOutput = true; setRequestProperty("Content-Type", "application/json")
                                    }
                                    val body = JSONObject().put("prompt", prompt).put("provider_names", chosen).toString()
                                    conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                                    val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                                    val raw = stream.bufferedReader().use { it.readText() }
                                    if (conn.responseCode !in 200..299) throw Exception(raw.take(350))
                                    val data = JSONObject(raw)
                                    val results = data.optJSONArray("results") ?: org.json.JSONArray()
                                    val report = buildString {
                                        append("Muvaffaqiyatli javoblar: ").append(data.optInt("successful"))
                                            .append("/").append(results.length()).append("\\n")
                                        for (i in 0 until results.length()) {
                                            val item = results.optJSONObject(i) ?: continue
                                            append("\\n— ").append(item.optString("provider"))
                                                .append(" / ").append(item.optString("model"))
                                                .append(" [").append(item.optString("status")).append("]\\n")
                                            append(item.optString("answer", item.optString("error", "Javob yo‘q")))
                                                .append("\\n")
                                        }
                                        append("\\nESLATMA: Modellarning javoblari mustaqil AI fikrlari; tasdiqlangan fakt emas. Manbalarni alohida tekshiring.")
                                    }
                                    addMessage("OMNIA • PARALLEL AI", report, false)
                                    runOnUiThread { if (!activityDestroyed) status.text = "MULTI-MODEL • READY" }
                                } catch (e: Exception) {
                                    addMessage("OMNIA • KO‘P MODEL", "Parallel tahlil xatosi: " + e.message, false)
                                    runOnUiThread { if (!activityDestroyed) status.text = "MULTI-MODEL ERROR" }
                                }
                            }
                        }.show()
                }
            } catch (e: Exception) {
                addMessage("OMNIA • KO‘P MODEL", "AI provayderlarini aniqlashda xatolik: " + e.message, false)
                runOnUiThread { if (!activityDestroyed) status.text = "MODEL DISCOVERY FAILED" }
            }
        }
    }

    private fun openEcosystem() {
        if (apiBase.isBlank()) {
            addMessage("OMNIA • EKO TIZIM", "Avval Sozlama bo‘limida OMNIA backend manzilini kiriting.", false)
            return
        }
        runOnUiThread { if (!activityDestroyed) status.text = "EKO TIZIM HOLATI TEKSHIRILMOQDA…" }
        runIo {
            try {
                val conn = (URL(apiBase + "/ecosystem").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"; connectTimeout = 10000; readTimeout = 20000
                }
                val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                val raw = stream.bufferedReader().use { it.readText() }
                if (conn.responseCode !in 200..299) throw Exception(raw.take(250))
                val data = JSONObject(raw)
                val integrations = data.optJSONObject("integrations")
                val message = "Holat: " + data.optString("status") +
                    "\nVersiya: " + data.optString("version") +
                    "\nAsosiy agentlar: " + data.optInt("core_agents") +
                    "\nMutaxassislar: " + data.optInt("specialists") +
                    "\nModullar: " + data.optInt("modules_available") + " (faol: " + data.optInt("modules_enabled") + ")" +
                    "\nBilim bazasi: " + data.optInt("specialists_with_knowledge") + " mutaxassis / " + data.optInt("knowledge_sources_saved") + " manba" +
                    "\nAI provayder ulangan: " + (integrations?.optBoolean("ai_provider") == true)
                addMessage("OMNIA • EKO TIZIM", message, false)
                runOnUiThread { if (!activityDestroyed) status.text = "OMNIA ECOSYSTEM • " + data.optString("version") }
            } catch (e: Exception) {
                addMessage("OMNIA • EKO TIZIM", "Holatni olishda xatolik: " + e.message, false)
                runOnUiThread { if (!activityDestroyed) status.text = "ECOSYSTEM CONNECTION ERROR" }
            }
        }
    }

    private fun researchSpecialist(agentId: String, name: String) {
        runIo {
            try {
                val conn = (URL("$apiBase/knowledge/$agentId/research").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 10000; readTimeout = 45000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
                conn.outputStream.use { it.write(JSONObject().put("limit", 8).toString().toByteArray(Charsets.UTF_8)) }
                val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                val raw = stream.bufferedReader().use { it.readText() }
                if (conn.responseCode !in 200..299) throw Exception(raw.take(300))
                val result = JSONObject(raw)
                val found = result.optInt("found")
                addMessage("OMNIA • BILIM BAZASI", "$name uchun internetdan $found ta manba topildi va alohida bazaga saqlandi. Manbalar keyingi suhbatlarda mutaxassis kontekstiga qo‘shiladi.", false)
                runOnUiThread { if (!activityDestroyed) status.text = "AGENT READY • $found SOURCES" }
            } catch (e: Exception) {
                addMessage("OMNIA • BILIM BAZASI", "$name uchun internet tadqiqoti bajarilmadi: ${e.message}. Mutaxassis ishlashda davom etadi, lekin bilim bazasi hozircha yangilanmadi.", false)
                runOnUiThread { if (!activityDestroyed) status.text = "AGENT READY • RESEARCH RETRY NEEDED" }
            }
        }
    }

    private fun chooseAgent() {
        val names = arrayOf("Umumiy yordamchi","Ovoz va tarjimon","Xotira yordamchisi","Internet tadqiqotchisi","Telefon yordamchisi","Vazifa rejalashtiruvchi","Dasturchi","Biznes maslahatchi","Moliya tahlilchisi","Hujjat tahlilchisi","Kalendar rejalashtiruvchi","Tarjimon","Ijodiy yordamchi","Aloqa yordamchisi","Smart-home yordamchisi","Ko‘p agentli boshqaruvchi")
        val ids = arrayOf("general","voice","memory","research","phone","planner","coding","business","finance","documents","calendar","translator","creative","communications","smarthome","orchestrator")
        android.app.AlertDialog.Builder(this).setTitle("OMNIA AI agentini tanlang")
            .setSingleChoiceItems(names, ids.indexOf(selectedAgent)) { dialog, which ->
                selectedAgent = ids[which]
                status.text = "AGENT: " + names[which].uppercase(Locale.getDefault())
                addMessage("OMNIA", "Faol agent: ${names[which]}. Topshiriqni yozing va YUBOR tugmasini bosing.", false)
                dialog.dismiss()
            }.setNegativeButton("Yopish", null).show()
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
        runIo {
            try {
                val conn = (URL("$apiBase/chat").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 10000; readTimeout = 45000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
                val body = JSONObject().put("message", prompt)
                    .put("user_id", "android-owner").put("remember", true).put("agent", selectedAgent).toString()
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val response = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(response)
                val answer = json.optString("answer", json.optString("response", json.optString("reply", response)))
                addMessage("OMNIA", answer, false)
                runOnUiThread { if (!activityDestroyed) tts?.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "omnia-reply") }
                runOnUiThread { status.text = "PERSONAL AI • READY" }
            } catch (e: Exception) {
                addMessage("OMNIA", "Server bilan bog‘lanishda xatolik: ${e.message}. Server manzili va internetni tekshiring.", false)
                runOnUiThread { status.text = "SERVER CONNECTION NEEDED" }
            }
        }
    }

    private fun createPlanFromInput() {
        val goal = input.text.toString().trim()
        if (goal.isBlank()) {
            input.hint = "Avval maqsadingizni yozing, keyin Reja bosing"
            input.requestFocus()
            return
        }
        if (apiBase.isBlank()) {
            addMessage("OMNIA", "Reja tuzish uchun avval Sozlama orqali OMNIA API server manzilini ulang.", false)
            return
        }
        input.setText("")
        addMessage("SIZ", "Maqsad uchun reja: $goal", true)
        status.text = "REJA TUZILMOQDA…"
        thread {
            try {
                val conn = (URL("$apiBase/plan").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 10000; readTimeout = 60000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
                val body = JSONObject().put("title", goal).toString()
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                val raw = stream.bufferedReader().use { it.readText() }
                if (conn.responseCode !in 200..299) throw Exception(raw.take(400))
                val json = JSONObject(raw)
                val plan = json.optJSONObject("plan")
                val answer = buildString {
                    append("REJA #").append(json.optInt("job_id")).append("\\n")
                    append(plan?.optString("summary", "Maqsad uchun reja tayyor.") ?: "Reja tayyor.")
                    val steps = plan?.optJSONArray("steps")
                    if (steps != null) for (i in 0 until steps.length()) {
                        val step = steps.optJSONObject(i) ?: continue
                        append("\\n\\n").append(i + 1).append(". ").append(step.optString("title"))
                        append("\\n").append(step.optString("detail"))
                        if (step.optBoolean("needs_user_approval")) append("\\n(Tasdiq talab qilinadi)")
                    }
                    val risks = plan?.optJSONArray("risks")
                    if (risks != null && risks.length() > 0) {
                        append("\\n\\nXAVFLAR:")
                        for (i in 0 until risks.length()) append("\\n• ").append(risks.optString(i))
                    }
                    append("\\n\\nReja saqlandi. Tashqi amallar avtomatik bajarilmadi.")
                }
                addMessage("OMNIA • REJA", answer, false)
                runOnUiThread { status.text = "PERSONAL AI • READY" }
            } catch (e: Exception) {
                addMessage("OMNIA", "Reja tuzishda xatolik: ${e.message}", false)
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

    private fun openMemory() {
        if (apiBase.isBlank()) {
            addMessage("OMNIA", "Xotira serveri uchun avval Sozlama orqali API manzilini ulang.", false)
            return
        }
        status.text = "XOTIRA YUKLANMOQDA…"
        thread {
            try {
                val conn = (URL("$apiBase/memory?limit=30").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"; connectTimeout = 8000; readTimeout = 15000
                }
                val raw = conn.inputStream.bufferedReader().use { it.readText() }
                val rows = org.json.JSONArray(raw)
                val text = buildString {
                    append("SAQLANGAN XOTIRA (").append(rows.length()).append(")\\n")
                    if (rows.length() == 0) append("Hozircha xotira bo‘sh.")
                    for (i in 0 until rows.length()) {
                        val item = rows.optJSONObject(i) ?: continue
                        append("\\n• ").append(item.optString("kind")).append(": ")
                            .append(item.optString("content").take(500)).append("\\n")
                    }
                }
                addMessage("OMNIA • XOTIRA", text, false)
                runOnUiThread { status.text = "PERSONAL AI • READY" }
            } catch (e: Exception) {
                addMessage("OMNIA", "Xotirani olishda xatolik: ${e.message}", false)
                runOnUiThread { status.text = "SERVER CONNECTION NEEDED" }
            }
        }
    }

    private fun webSearch() {
        val q = input.text.toString().trim().ifBlank {
            prefs.getString("last_prompt", "sun'iy intellekt yangiliklari") ?: "sun'iy intellekt"
        }
        if (apiBase.isBlank()) {
            startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(
                "https://www.google.com/search?q=" + android.net.Uri.encode(q))))
            return
        }
        input.setText("")
        addMessage("SIZ • QIDIRUV", q, true)
        status.text = "INTERNETDAN QIDIRILMOQDA…"
        thread {
            try {
                val url = URL("$apiBase/search?q=" + android.net.Uri.encode(q) + "&limit=6")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"; connectTimeout = 8000; readTimeout = 20000
                }
                val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                val raw = stream.bufferedReader().use { it.readText() }
                if (conn.responseCode !in 200..299) throw Exception(raw.take(300))
                val json = JSONObject(raw)
                val results = json.optJSONArray("results")
                val answer = buildString {
                    append("QIDIRUV: ").append(q).append("\\n")
                    if (results == null || results.length() == 0) append("Natija topilmadi.")
                    else for (i in 0 until results.length()) {
                        val item = results.optJSONObject(i) ?: continue
                        append("\\n").append(i + 1).append(". ").append(item.optString("title"))
                        append("\\n").append(item.optString("snippet"))
                        append("\\n").append(item.optString("url")).append("\\n")
                    }
                    append("\\nManbalarni tekshirib chiqing; qidiruv natijalari xato bo‘lishi mumkin.")
                }
                addMessage("OMNIA • INTERNET", answer, false)
                runOnUiThread { status.text = "PERSONAL AI • READY" }
            } catch (e: Exception) {
                addMessage("OMNIA", "Internet qidiruvida xatolik: ${e.message}", false)
                runOnUiThread { status.text = "SEARCH FAILED" }
            }
        }
    }

    override fun onInit(statusCode: Int) {
        if (statusCode == TextToSpeech.SUCCESS) tts?.language = Locale("uz", "UZ")
    }

    override fun onDestroy() {
        activityDestroyed = true
        io.shutdownNow()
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
