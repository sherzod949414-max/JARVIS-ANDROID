package com.jarvis.assistant

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.content.Context
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.RectF
import android.text.InputType
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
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
                    Toast.makeText(this, "XADICHA band. Birozdan keyin qayta urinib ko‘ring.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    private val navy = Color.rgb(9, 8, 18)
    private val panel = Color.rgb(25, 19, 39)
    private val cyan = Color.rgb(196, 160, 255)
    private val white = Color.rgb(238, 245, 255)
    private var lightTheme = false
    private lateinit var rootLayout: LinearLayout
    private lateinit var headerLayout: LinearLayout
    private lateinit var voicePanel: LinearLayout
    private lateinit var composerLayout: LinearLayout
    private lateinit var chatTab: TextView
    private lateinit var voiceTab: TextView
    private var voiceMode = false
    private val apiBase get() = prefs.getString("api_base", "")!!.trim().trimEnd('/')
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun checkServerStatus() {
        if (apiBase.isBlank()) {
            status.text = "SERVER NOT CONNECTED"
            return
        }
        status.text = "SERVER TEKSHIRILMOQDA…"
        runIo {
            try {
                val conn = (URL("$apiBase/health").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10000
                    readTimeout = 20000
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = stream.bufferedReader().use { it.readText() }
                conn.disconnect()
                if (code !in 200..299) throw Exception("HTTP $code")
                val health = JSONObject(raw)
                val aiReady = health.optBoolean("ai_connected", false)
                runOnUiThread {
                    if (!activityDestroyed) status.text =
                        if (aiReady) "SERVER ONLINE • AI READY"
                        else "SERVER ONLINE • AI API KEY KERAK"
                }
            } catch (_: Exception) {
                runOnUiThread {
                    if (!activityDestroyed) status.text = "SERVER UYQUDA YOKI ULANISH YO‘Q"
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("omnia", MODE_PRIVATE)
        if (prefs.getString("api_base", "").isNullOrBlank()) {
            prefs.edit().putString("api_base", "https://omnia-core.onrender.com").apply()
        }
        tts = TextToSpeech(this, this)
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        buildUi()
        checkServerStatus()
        addMessage("XADICHA", "Salom! Men XADICHA — shaxsiy AI yordamchingizman. Istalgan mavzuda savol yozing yoki mikrofon orqali ayting. Savolingizga qarab kerakli mutaxassis yo‘nalishini avtomatik tanlayman.", false)
        handleWakeCommand(intent)
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(8))
            setBackgroundColor(navy)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = roundedPanel(Color.rgb(20, 12, 34), Color.rgb(128, 83, 190), 24)
        }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val title = TextView(this).apply {
            text = "✦  XADICHA"
            textSize = 27f
            letterSpacing = 0.06f
            setTextColor(Color.rgb(238, 246, 255))
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        status = TextView(this).apply {
            text = "YO‘NALISHNI AVTOMATIK ANIQLAYDI"
            textSize = 10f
            letterSpacing = 0.04f
            setTextColor(cyan)
            setPadding(0, dp(2), 0, 0)
        }
        brand.addView(title)
        brand.addView(status)
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val settings = TextView(this).apply {
            text = "⚙"
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(cyan)
            setOnClickListener { configureApi() }
            contentDescription = "Server sozlamalari"
        }
        header.addView(settings, LinearLayout.LayoutParams(dp(42), dp(48)))
        root.addView(header, LinearLayout.LayoutParams(-1, dp(70)).apply { bottomMargin = dp(10) })

        val scroll = ScrollView(this).apply { clipToPadding = false }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(4), dp(2), dp(12))
        }

        voicePanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = roundedPanel(Color.rgb(18, 10, 34), Color.rgb(145, 91, 220), 26)
        }
        val orb = OmniaOrbView(this).apply {
            setOnClickListener { listen() }
            contentDescription = "Ovozli savol berish"
        }
        voicePanel.addView(orb, LinearLayout.LayoutParams(-1, dp(154)))
        val heroText = TextView(this).apply {
            text = "ISTALGAN MAVZUDA SAVOL BERING"
            textSize = 12f
            letterSpacing = 0.06f
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(190, 225, 255))
            setPadding(0, dp(6), 0, dp(2))
        }
        voicePanel.addView(heroText)
        val subText = TextView(this).apply {
            text = "XADICHA savolingizni tushunadi va kerakli mutaxassis yo‘nalishini o‘zi tanlaydi."
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(170, 195, 225))
        }
        voicePanel.addView(subText)
        content.addView(voicePanel, LinearLayout.LayoutParams(-1, dp(220)).apply { bottomMargin = dp(12) })

        feed = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        content.addView(feed)
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        composerLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(7), dp(5), dp(7), dp(5))
            background = roundedPanel(Color.rgb(20, 12, 36), Color.rgb(126, 78, 190), 22)
        }
        val mic = TextView(this).apply {
            text = "🎙"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = roundedPanel(Color.rgb(57, 31, 91), Color.rgb(190, 148, 255), 20)
            setOnClickListener { listen() }
            contentDescription = "Ovoz bilan savol berish"
        }
        composerLayout.addView(mic, LinearLayout.LayoutParams(dp(48), dp(46)))
        input = EditText(this).apply {
            hint = "Savolingizni yozing…"
            setHintTextColor(Color.rgb(150, 170, 205))
            setTextColor(Color.WHITE)
            textSize = 14f
            minLines = 1
            maxLines = 3
            maxHeight = dp(82)
            gravity = Gravity.CENTER_VERTICAL
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setPadding(dp(12), dp(8), dp(8), dp(8))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                cornerRadius = dp(16).toFloat()
            }
        }
        composerLayout.addView(input, LinearLayout.LayoutParams(0, dp(48), 1f))
        val send = Button(this).apply {
            text = "➤"
            textSize = 19f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = roundedPanel(Color.rgb(111, 63, 180), Color.rgb(203, 174, 255), 20)
            setOnClickListener { sendMessage() }
        }
        composerLayout.addView(send, LinearLayout.LayoutParams(dp(52), dp(46)))
        root.addView(composerLayout)

        val modeNav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(7), 0, dp(2))
        }
        chatTab = TextView(this).apply {
            text = "▤  CHAT"
            gravity = Gravity.CENTER
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(18), dp(11), dp(18), dp(11))
            setOnClickListener { setMode(false) }
        }
        voiceTab = TextView(this).apply {
            text = "🎙  OVOZ"
            gravity = Gravity.CENTER
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(18), dp(11), dp(18), dp(11))
            setOnClickListener { setMode(true) }
        }
        modeNav.addView(chatTab, LinearLayout.LayoutParams(0, dp(44), 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
        modeNav.addView(voiceTab, LinearLayout.LayoutParams(0, dp(44), 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
        val marketTab = TextView(this).apply {
            text = "📈  BOZOR"
            gravity = Gravity.CENTER
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(11), dp(10), dp(11))
            setTextColor(cyan)
            background = roundedPanel(Color.rgb(28, 19, 43), Color.rgb(104, 72, 143), 18)
            setOnClickListener { startActivity(Intent(this@OmniaActivity, UniversalTradingActivity::class.java)) }
        }
        modeNav.addView(marketTab, LinearLayout.LayoutParams(0, dp(44), 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
        root.addView(modeNav)

        rootLayout = root
        headerLayout = header
        lightTheme = prefs.getBoolean("light_theme", false)
        applyTheme()
        setContentView(root)
        setMode(false)
    }

    private fun setMode(showVoice: Boolean) {
        voiceMode = showVoice
        feed.visibility = if (showVoice) View.GONE else View.VISIBLE
        composerLayout.visibility = if (showVoice) View.GONE else View.VISIBLE
        chatTab.setTextColor(if (showVoice) Color.rgb(150, 169, 190) else Color.WHITE)
        voiceTab.setTextColor(if (showVoice) Color.WHITE else Color.rgb(150, 169, 190))
        chatTab.background = roundedPanel(
            if (showVoice) Color.rgb(23, 34, 52) else Color.rgb(105, 61, 164),
            if (showVoice) Color.rgb(50, 70, 92) else cyan, 18)
        voiceTab.background = roundedPanel(
            if (showVoice) Color.rgb(105, 61, 164) else Color.rgb(23, 34, 52),
            if (showVoice) cyan else Color.rgb(50, 70, 92), 18)
        val heroTitle = if (showVoice) "OVOZLI YORDAMCHI" else "ISTALGAN MAVZUDA SAVOL BERING"
        val heroHint = if (showVoice) "Orbga teging va o‘zbek tilida gapiring. Javob ovoz chiqarib o‘qiladi."
            else "XADICHA savolingizni tushunadi va kerakli mutaxassis yo‘nalishini o‘zi tanlaydi."
        if (voicePanel.childCount >= 3) {
            (voicePanel.getChildAt(1) as? TextView)?.text = heroTitle
            (voicePanel.getChildAt(2) as? TextView)?.text = heroHint
        }
        status.text = if (showVoice) "OVOZ REJIMI • MIKROFONGA TEGINING" else "CHAT REJIMI • YO‘NALISH AVTOMATIK"
    }

    private fun roundedPanel(fill: Int, stroke: Int, radius: Int): android.graphics.drawable.GradientDrawable =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), stroke)
        }

    private fun categoryButton(parent: LinearLayout, label: String, action: () -> Unit, fill: Int) {
        val card = TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = roundedPanel(fill, Color.rgb(65, 110, 190), 18)
            setOnClickListener { action() }
        }
        parent.addView(card, LinearLayout.LayoutParams(0, -1, 1f).apply {
            setMargins(dp(4), 0, dp(4), 0)
        })
    }

    private fun compactActionButton(parent: LinearLayout, label: String, action: () -> Unit) {
        val b = TextView(this).apply {
            text = label
            textSize = 10f
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cyan)
            background = roundedPanel(Color.rgb(28, 19, 43), Color.rgb(104, 72, 143), 16)
            setOnClickListener { action() }
        }
        parent.addView(b, LinearLayout.LayoutParams(0, -1, 1f).apply {
            setMargins(dp(3), 0, dp(3), 0)
        })
    }

    private fun toggleTheme() {
        lightTheme = !lightTheme
        prefs.edit().putBoolean("light_theme", lightTheme).apply()
        applyTheme()
        addMessage("XADICHA • DIZAYN",
            if (lightTheme) "Yorug‘ mavzu yoqildi." else "Qorong‘i mavzu yoqildi.", false)
    }

    private fun applyTheme() {
        if (!::rootLayout.isInitialized || !::headerLayout.isInitialized) return
        val backgroundColor = if (lightTheme) Color.rgb(239, 244, 250) else navy
        val headerColor = if (lightTheme) Color.rgb(255, 255, 255) else Color.rgb(20, 13, 31)
        val cardColor = if (lightTheme) Color.rgb(255, 255, 255) else Color.rgb(26, 18, 39)
        val textColor = if (lightTheme) Color.rgb(25, 42, 62) else white
        val accentColor = if (lightTheme) Color.rgb(0, 119, 145) else cyan
        rootLayout.background = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            if (lightTheme) intArrayOf(Color.rgb(248, 250, 253), backgroundColor)
            else intArrayOf(Color.rgb(7, 6, 14), Color.rgb(34, 22, 51))
        )
        headerLayout.background = android.graphics.drawable.GradientDrawable().apply {
            setColor(headerColor)
            cornerRadius = dp(26).toFloat()
            setStroke(dp(1), if (lightTheme) Color.rgb(205, 218, 231) else Color.rgb(105, 76, 139))
        }
        fun recolor(view: View) {
            when (view) {
                is Button -> {
                    val isSend = view.text.toString() == "YUBOR"
                    view.setTextColor(if (isSend) navy else accentColor)
                    view.background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(if (isSend) accentColor else cardColor)
                        cornerRadius = dp(if (isSend) 16 else 18).toFloat()
                        setStroke(dp(1), if (isSend) accentColor else
                            if (lightTheme) Color.rgb(210, 222, 234) else Color.rgb(87, 62, 116))
                    }
                }
                is EditText -> {
                    view.setTextColor(textColor)
                    view.setHintTextColor(if (lightTheme) Color.rgb(115, 130, 148) else Color.GRAY)
                }
                is TextView -> {
                    if (view !== status) view.setTextColor(
                        if (view.text.toString().contains("YAXSHI KUN")) accentColor
                        else if (view.text.toString().contains("MAVZU")) accentColor
                        else textColor
                    )
                    else view.setTextColor(if (lightTheme) Color.DKGRAY else Color.LTGRAY)
                }
            }
            if (view is LinearLayout) for (i in 0 until view.childCount) recolor(view.getChildAt(i))
            if (view is ScrollView) for (i in 0 until view.childCount) recolor(view.getChildAt(i))
        }
        recolor(rootLayout)
        feed.setBackgroundColor(Color.TRANSPARENT)
        for (i in 0 until feed.childCount) {
            val card = feed.getChildAt(i) as? LinearLayout ?: continue
            card.background = android.graphics.drawable.GradientDrawable().apply {
                setColor(cardColor)
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), if (lightTheme) Color.rgb(220, 229, 238) else Color.rgb(66, 48, 91))
            }
            for (j in 0 until card.childCount) {
                val label = card.getChildAt(j) as? TextView ?: continue
                label.setTextColor(if (j == 0) accentColor else textColor)
            }
        }
    }

    private fun actionButton(parent: LinearLayout, label: String, action: () -> Unit) {
        val b = Button(this).apply {
            text = label
            textSize = 11f
            isAllCaps = false
            letterSpacing = 0.01f
            gravity = Gravity.CENTER
            setTextColor(if (lightTheme) Color.rgb(0, 119, 145) else cyan)
            minHeight = dp(48)
            setPadding(dp(8), dp(5), dp(8), dp(5))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(if (lightTheme) Color.WHITE else Color.rgb(26, 18, 39))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), if (lightTheme) Color.rgb(210, 222, 234) else Color.rgb(87, 62, 116))
            }
            setOnClickListener { action() }
        }
        parent.addView(b, LinearLayout.LayoutParams(0, -1, 1f).apply {
            setMargins(dp(4), dp(1), dp(4), dp(1))
        })
    }

    private fun addMessage(who: String, text: String, user: Boolean) {
        val bismillah = "Bismillahir rohmanir rohiym"
        val displayText = if (!user && !text.trimStart().startsWith(bismillah, ignoreCase = true)) {
            "$bismillah\\n\\n$text"
        } else text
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
                this.text = displayText; textSize = 15f; setTextColor(white); setPadding(0, 5, 0, 0)
            }
            card.addView(label); card.addView(body)
            val lp = LinearLayout.LayoutParams(-1, -2); lp.setMargins(0, 5, 0, 8)
            feed.addView(card, lp)
            feed.post { (feed.parent as? ScrollView)?.fullScroll(View.FOCUS_DOWN) }
        }
    }

    private fun sendMessage() {
        val text = input.text.toString().trim()
        if (text.isEmpty()) return
        input.setText("")
        addMessage("SIZ", text, true)
        prefs.edit().putString("last_prompt", text).apply()
        if (!handlePhoneIntent(text)) askCore(text)
    }


    private fun openSpecialists() {
        if (apiBase.isBlank()) {
            addMessage("XADICHA", "Mutaxassislar katalogi uchun Sozlama orqali XADICHA API serverini ulang.", false)
            return
        }
        runOnUiThread { if (!activityDestroyed) status.text = "BARCHA MUTAXASSISLAR YUKLANMOQDA…" }
        runIo {
            try {
                // Load every real specialist profile in bounded API pages; do not silently stop at 1,000.
                val items = ArrayList<JSONObject>()
                var offset = 0
                var total = Int.MAX_VALUE
                while (offset < total) {
                    val conn = (URL("$apiBase/agents?offset=$offset&limit=1000").openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"; connectTimeout = 10000; readTimeout = 30000
                    }
                    val code = conn.responseCode
                    val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                    val raw = stream.bufferedReader().use { it.readText() }
                    conn.disconnect()
                    if (code !in 200..299) throw Exception("HTTP $code: " + raw.take(240))
                    val payload = JSONObject(raw)
                    val rows = payload.optJSONArray("agents") ?: throw Exception("Agentlar ro‘yxati topilmadi")
                    total = payload.optInt("total", offset + rows.length())
                    if (rows.length() == 0) break
                    for (i in 0 until rows.length()) {
                        rows.optJSONObject(i)?.let { items.add(it) }
                    }
                    offset += rows.length()
                }
                runOnUiThread {
                    if (activityDestroyed) return@runOnUiThread
                    val labels = items.map { item ->
                        item.optString("name", item.optString("id")) + "  •  " + item.optString("category")
                    }
                    status.text = "${items.size} MUTAXASSIS • READY"
                    val search = EditText(this).apply {
                        hint = "Mutaxassis, kasb yoki soha bo‘yicha qidirish…"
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
                        .setTitle("XADICHA • BARCHA MUTAXASSISLAR (${items.size})")
                        .setView(dialogContent)
                        .setNegativeButton("Yopish", null)
                        .create()
                    list.setOnItemClickListener { _, _, position, _ ->
                        val selected = adapter.getItem(position) ?: return@setOnItemClickListener
                        val found = items.firstOrNull { item ->
                            item.optString("name", item.optString("id")) + "  •  " + item.optString("category") == selected
                        } ?: return@setOnItemClickListener
                        selectedAgent = found.optString("id", "general")
                        val name = found.optString("name", selectedAgent)
                        status.text = "AGENT: " + name.uppercase(Locale.getDefault())
                        addMessage("XADICHA • MUTAXASSIS", "$name tanlandi. Uning bilim manbalarini yangilashga urinaman.", false)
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
                    dialog.show()
                    dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
                    dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.92).toInt(),
                        (resources.displayMetrics.heightPixels * 0.82).toInt())
                }
            } catch (e: Exception) {
                addMessage("XADICHA", "Mutaxassislar katalogini yuklashda xatolik: ${e.message}", false)
                runOnUiThread { if (!activityDestroyed) status.text = "AGENT DIRECTORY OFFLINE" }
            }
        }
    }


    private fun importOpenKnowledge() {
        val coreIds = setOf("general","voice","memory","research","phone","planner","coding","business","finance","documents","calendar","translator","creative","communications","smarthome","orchestrator","cyber","data","science","education","health","legal","travel","devices","engineering","strategist")
        if (selectedAgent in coreIds) {
            addMessage("XADICHA • OCHIQ BILIM", "Avval 3 180 MUTAXASSIS katalogidan mutaxassis tanlang. Ochiq ilmiy bilim aynan uning bazasiga saqlanadi.", false)
            return
        }
        if (apiBase.isBlank()) {
            addMessage("XADICHA • OCHIQ BILIM", "Avval Sozlama orqali XADICHA backend serverini ulang.", false)
            return
        }
        val queryField = EditText(this).apply {
            hint = "Masalan: robotics reinforcement learning"
            setText(prefs.getString("last_prompt", "") ?: "")
            setSingleLine(true)
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("Ochiq ilmiy bilimni yig‘ish")
            .setMessage("XADICHA OpenAlex bazasidan CC-BY litsenziyali ochiq ilmiy ishlarni izlaydi.")
            .setView(queryField)
            .setNegativeButton("Bekor qilish", null)
            .setPositiveButton("Izlash va saqlash") { _, _ ->
                val query = queryField.text.toString().trim()
                if (query.length < 2) {
                    addMessage("XADICHA • OCHIQ BILIM", "Qidiruv mavzusini kiriting.", false)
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
                        addMessage("XADICHA • OCHIQ BILIM", message, false)
                        runOnUiThread { if (!activityDestroyed) status.text = "OPEN KNOWLEDGE • SAVED" }
                    } catch (e: Exception) {
                        addMessage("XADICHA • OCHIQ BILIM", "Ochiq bilimni yuklashda xatolik: " + e.message, false)
                        runOnUiThread { if (!activityDestroyed) status.text = "OPEN KNOWLEDGE ERROR" }
                    }
                }
            }.show()
    }

    private fun openMultiModel() {
        if (apiBase.isBlank()) {
            addMessage("XADICHA • KO‘P MODEL", "Avval Sozlama orqali XADICHA backend serverini ulang.", false)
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
                    addMessage("XADICHA • KO‘P MODEL", "Kamida 2 ta AI provayder serverda sozlanishi kerak. AI kalitlarini Android ilovasiga emas, backend server muhitiga joylashtiring.", false)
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
                                addMessage("XADICHA • KO‘P MODEL", "Kamida 2 ta model va 3 belgidan uzun topshiriq tanlang.", false)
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
                                    addMessage("XADICHA • PARALLEL AI", report, false)
                                    runOnUiThread { if (!activityDestroyed) status.text = "MULTI-MODEL • READY" }
                                } catch (e: Exception) {
                                    addMessage("XADICHA • KO‘P MODEL", "Parallel tahlil xatosi: " + e.message, false)
                                    runOnUiThread { if (!activityDestroyed) status.text = "MULTI-MODEL ERROR" }
                                }
                            }
                        }.show()
                }
            } catch (e: Exception) {
                addMessage("XADICHA • KO‘P MODEL", "AI provayderlarini aniqlashda xatolik: " + e.message, false)
                runOnUiThread { if (!activityDestroyed) status.text = "MODEL DISCOVERY FAILED" }
            }
        }
    }

    private fun openEcosystem() {
        if (apiBase.isBlank()) {
            addMessage("XADICHA • EKO TIZIM", "Avval Sozlama bo‘limida XADICHA backend manzilini kiriting.", false)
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
                addMessage("XADICHA • EKO TIZIM", message, false)
                runOnUiThread { if (!activityDestroyed) status.text = "XADICHA ECOSYSTEM • " + data.optString("version") }
            } catch (e: Exception) {
                addMessage("XADICHA • EKO TIZIM", "Holatni olishda xatolik: " + e.message, false)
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
                addMessage("XADICHA • BILIM BAZASI", "$name uchun internetdan $found ta manba topildi va alohida bazaga saqlandi. Manbalar keyingi suhbatlarda mutaxassis kontekstiga qo‘shiladi.", false)
                runOnUiThread { if (!activityDestroyed) status.text = "AGENT READY • $found SOURCES" }
            } catch (e: Exception) {
                addMessage("XADICHA • BILIM BAZASI", "$name uchun internet tadqiqoti bajarilmadi: ${e.message}. Mutaxassis ishlashda davom etadi, lekin bilim bazasi hozircha yangilanmadi.", false)
                runOnUiThread { if (!activityDestroyed) status.text = "AGENT READY • RESEARCH RETRY NEEDED" }
            }
        }
    }

    private fun chooseAgent() {
        val names = arrayOf("Umumiy yordamchi","Ovoz va tarjimon","Xotira yordamchisi","Internet tadqiqotchisi","Telefon yordamchisi","Vazifa rejalashtiruvchi","Dasturchi","Biznes maslahatchi","Moliya tahlilchisi","Hujjat tahlilchisi","Kalendar rejalashtiruvchi","Tarjimon","Ijodiy yordamchi","Aloqa yordamchisi","Smart-home yordamchisi","Ko‘p agentli boshqaruvchi")
        val ids = arrayOf("general","voice","memory","research","phone","planner","coding","business","finance","documents","calendar","translator","creative","communications","smarthome","orchestrator")
        android.app.AlertDialog.Builder(this).setTitle("XADICHA AI agentini tanlang")
            .setSingleChoiceItems(names, ids.indexOf(selectedAgent)) { dialog, which ->
                selectedAgent = ids[which]
                status.text = "AGENT: " + names[which].uppercase(Locale.getDefault())
                addMessage("XADICHA", "Faol agent: ${names[which]}. Topshiriqni yozing va YUBOR tugmasini bosing.", false)
                dialog.dismiss()
            }.setNegativeButton("Yopish", null).show()
    }

    private fun sendSpecial(prefix: String) {
        input.setText(prefix)
        input.requestFocus()
    }


    private fun executeTeamTask() {
        val task = input.text.toString().trim()
        if (task.length < 5) {
            Toast.makeText(this, "Jamoaviy ish uchun vazifani yozing.", Toast.LENGTH_SHORT).show()
            input.requestFocus()
            return
        }
        if (apiBase.isBlank()) {
            addMessage("XADICHA", "Avval Sozlama orqali XADICHA serverini ulang.", false)
            return
        }
        input.setText("")
        addMessage("SIZ • JAMOA TOPSHIRIG‘I", task, true)
        status.text = "MUTAXASSISLAR ISHLAMOQDA…"
        runIo {
            try {
                val conn = (URL("$apiBase/execute").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 10000; readTimeout = 180000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
                conn.outputStream.use {
                    it.write(JSONObject().put("task", task).put("max_specialists", 3).toString().toByteArray(Charsets.UTF_8))
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = stream.bufferedReader().use { it.readText() }
                conn.disconnect()
                if (code !in 200..299) throw Exception("HTTP $code: " + raw.take(300))
                val result = JSONObject(raw)
                val reports = result.optJSONArray("selected_specialists")
                val answer = buildString {
                    append("JAMOA ISHI • #").append(result.optInt("run_id")).append("\n")
                    if (reports != null) for (i in 0 until reports.length()) {
                        val item = reports.optJSONObject(i) ?: continue
                        append("\n• ").append(item.optString("specialist"))
                            .append(" (").append(item.optString("domain")).append(")")
                    }
                    append("\n\n").append(result.optString("final_result"))
                    append("\n\n").append(result.optString("execution_boundary"))
                }
                addMessage("XADICHA • AGENTLAR JAMOASI", answer, false)
                runOnUiThread {
                    if (!activityDestroyed) {
                        tts?.speak(result.optString("final_result"), TextToSpeech.QUEUE_FLUSH, null, "omnia-team")
                        status.text = "JAMOA ISHI • TAYYOR"
                    }
                }
            } catch (e: Exception) {
                addMessage("XADICHA", "Jamoaviy topshiriq bajarilmadi: ${e.message}", false)
                runOnUiThread { if (!activityDestroyed) status.text = "JAMOA XATOLIGI" }
            }
        }
    }

    private fun handlePhoneIntent(raw: String): Boolean {
        val text = raw.trim()
        val lower = text.lowercase(Locale.ROOT)
        try {
            when {
                lower.startsWith("qo'ng'iroq qil ") || lower.startsWith("telefon qil ") -> {
                    val number = text.substringAfter("qil ").trim()
                    val uri = android.net.Uri.parse("tel:" + android.net.Uri.encode(number))
                    startActivity(Intent(Intent.ACTION_DIAL, uri))
                    addMessage("XADICHA • TELEFON", "Telefon ilovasi ochildi. Qo‘ng‘iroqni o‘zingiz tasdiqlaysiz.", false)
                    return true
                }
                lower.startsWith("xaritada ") || lower.startsWith("manzilni ko'rsat ") -> {
                    val query = text.substringAfter(' ').trim()
                    startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("geo:0,0?q=" + android.net.Uri.encode(query))))
                    addMessage("XADICHA • XARITA", "Xarita ilovasi ochildi: $query", false)
                    return true
                }
                lower.startsWith("brauzerda qidir ") || lower.startsWith("internetda qidir ") -> {
                    val query = text.substringAfter(' ').trim()
                    startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/search?q=" + android.net.Uri.encode(query))))
                    addMessage("XADICHA • BRAUZER", "Brauzerda qidiruv ochildi: $query", false)
                    return true
                }
                lower.startsWith("sms yoz ") -> {
                    val body = text.removeRange(0, 8).trim()
                    startActivity(Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("smsto:")).putExtra("sms_body", body))
                    addMessage("XADICHA • SMS", "SMS ilovasi ochildi. Xabarni yuborishdan oldin tekshirib, o‘zingiz tasdiqlang.", false)
                    return true
                }
                lower.startsWith("email yoz ") -> {
                    val body = text.removeRange(0, 10).trim()
                    startActivity(Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:")).putExtra(Intent.EXTRA_TEXT, body))
                    addMessage("XADICHA • EMAIL", "Email ilovasi ochildi. Xatni tekshirib, o‘zingiz yuboring.", false)
                    return true
                }
                lower.startsWith("whatsappga yubor ") || lower.startsWith("ulash ") -> {
                    val body = text.substringAfter(' ').trim()
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, body)
                    }
                    startActivity(Intent.createChooser(share, "XADICHA • Xabarni qaysi ilovada ulashasiz?"))
                    addMessage("XADICHA • ULASHISH", "Ulashish oynasi ochildi. WhatsApp yoki boshqa ilovani tanlab, yuborishni o‘zingiz tasdiqlang.", false)
                    return true
                }
                lower.startsWith("kalendar reja ") || lower.startsWith("taqvimga qo'sh ") -> {
                    val title = text.substringAfter(' ').trim()
                    val begin = System.currentTimeMillis() + 60L * 60L * 1000L
                    val end = begin + 60L * 60L * 1000L
                    val event = Intent(Intent.ACTION_INSERT, android.provider.CalendarContract.Events.CONTENT_URI).apply {
                        putExtra(android.provider.CalendarContract.Events.TITLE, title)
                        putExtra(android.provider.CalendarContract.Events.DESCRIPTION, "XADICHA orqali tayyorlangan. Vaqt va tafsilotlarni tekshiring.")
                        putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
                        putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, end)
                    }
                    startActivity(event)
                    addMessage("XADICHA • KALENDAR", "Kalendar hodisasi qoralamasi ochildi (boshlanishi 1 soatdan keyin). Vaqtni tekshirib saqlang.", false)
                    return true
                }
            }
        } catch (e: Exception) {
            addMessage("XADICHA • TELEFON", "Telefon ilovasini ochib bo‘lmadi: ${e.message}", false)
            return true
        }
        return false
    }

    private fun askCore(prompt: String) {
        if (apiBase.isBlank()) {
            addMessage("XADICHA", "AI server hali ulanmagan. ⚙ Sozlama orqali XADICHA server manzilini kiriting. Hozircha internet qidiruvi va telefondagi ovoz funksiyalaridan foydalanishingiz mumkin.", false)
            return
        }
        status.text = "XADICHA IS THINKING…"
        val agentForRequest = selectedAgent
        runIo {
            try {
                val coreAgentIds = setOf("general","voice","memory","research","phone","planner","coding","business","finance","documents","calendar","translator","creative","communications","smarthome","orchestrator","cyber","data","science","education","health","legal","travel","devices","engineering","strategist")
                val requestUrl: String
                val body: String
                val teamMode = agentForRequest == "general"
                if (teamMode) {
                    requestUrl = "$apiBase/execute"
                    body = JSONObject().put("task", prompt).put("max_specialists", 4).toString()
                } else if (!coreAgentIds.contains(agentForRequest)) {
                    requestUrl = "$apiBase/agents/" + android.net.Uri.encode(agentForRequest) + "/run"
                    body = JSONObject().put("task", prompt).put("remember", true).toString()
                } else {
                    requestUrl = "$apiBase/chat"
                    body = JSONObject().put("message", prompt)
                        .put("user_id", "android-owner").put("remember", true).put("agent", agentForRequest).toString()
                }
                var response = ""
                var lastError: Exception? = null
                var completed = false
                for (attempt in 0..2) {
                    var conn: HttpURLConnection? = null
                    try {
                        conn = (URL(requestUrl).openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            connectTimeout = 10000
                            readTimeout = 45000
                            doOutput = true
                            setRequestProperty("Content-Type", "application/json")
                            setRequestProperty("Connection", "close")
                        }
                        conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                        val code = conn.responseCode
                        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                        response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                        if (code in 200..299) { completed = true; break }
                        if (code !in listOf(429, 502, 503, 504)) {
                            throw Exception("HTTP $code: " + response.take(240))
                        }
                        lastError = Exception("HTTP $code: " + response.take(180))
                    } catch (e: Exception) {
                        lastError = e
                        if (e.message?.startsWith("HTTP ") == true &&
                            !listOf("HTTP 429", "HTTP 502", "HTTP 503", "HTTP 504").any { e.message!!.startsWith(it) }) throw e
                    } finally {
                        conn?.disconnect()
                    }
                    if (attempt < 2) Thread.sleep(700L * (attempt + 1))
                }
                if (!completed) throw lastError ?: Exception("Server javob bermadi")
                val json = JSONObject(response)
                val answer = json.optString("final_result",
                    json.optString("result", json.optString("answer",
                    json.optString("response", json.optString("reply", response)))))
                if (answer.isBlank()) throw Exception("Server bo‘sh javob qaytardi")
                addMessage("XADICHA", answer, false)
                runOnUiThread {
                    if (!activityDestroyed) {
                        tts?.speak("Bismillahir rohmanir rohiym. $answer", TextToSpeech.QUEUE_FLUSH, null, "omnia-reply")
                        status.text = "PERSONAL AI • READY"
                    }
                }
            } catch (e: Exception) {
                addMessage("XADICHA", "Server bilan bog‘lanishda xatolik: ${e.message}. Internet qaytsa qayta urinib ko‘ring.", false)
                runOnUiThread { if (!activityDestroyed) status.text = "SERVER CONNECTION NEEDED" }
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
            addMessage("XADICHA", "Reja tuzish uchun avval Sozlama orqali XADICHA API server manzilini ulang.", false)
            return
        }
        input.setText("")
        addMessage("SIZ", "Maqsad uchun reja: $goal", true)
        status.text = "REJA TUZILMOQDA…"
        runIo {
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
                addMessage("XADICHA • REJA", answer, false)
                runOnUiThread { status.text = "PERSONAL AI • READY" }
            } catch (e: Exception) {
                addMessage("XADICHA", "Reja tuzishda xatolik: ${e.message}", false)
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
            val entered = field.text.toString().trim().trimEnd('/')
            if (entered.isNotBlank() && !entered.startsWith("https://")) {
                Toast.makeText(this, "Xavfsizlik uchun HTTPS server manzilidan foydalaning.", Toast.LENGTH_LONG).show()
                return@show
            }
            prefs.edit().putString("api_base", entered).apply()
            checkServerStatus()
            Toast.makeText(this, "Server manzili saqlandi", Toast.LENGTH_SHORT).show()
        }
    }


    private fun toggleWakeWord() {
        if (android.os.Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 902)
            return
        }
        val running = getSharedPreferences("omnia", MODE_PRIVATE).getBoolean("wake_enabled", false)
        val intent = Intent(this, OmniaWakeService::class.java)
        if (running) {
            stopService(intent)
            prefs.edit().putBoolean("wake_enabled", false).apply()
            addMessage("XADICHA • OVOZ", "Fon rejimidagi tinglash to‘xtatildi.", false)
        } else {
            try {
                if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
                prefs.edit().putBoolean("wake_enabled", true).apply()
                addMessage("XADICHA • OVOZ", "Fon rejimidagi uyg‘otish tinglashi yoqildi. Bildirishnoma doim ko‘rinadi. “XADICHA” deb murojaat qiling; buyruqni bajarishdan oldin ilovani ochib tasdiqlang.", false)
            } catch (e: Exception) {
                addMessage("XADICHA • OVOZ", "Fon tinglashni yoqib bo‘lmadi: ${e.message}", false)
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 902 && grantResults.isNotEmpty() &&
            grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            toggleWakeWord()
        } else if (requestCode == 902) {
            addMessage("XADICHA • OVOZ", "Mikrofon ruxsatisiz fon tinglash ishlamaydi.", false)
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWakeCommand(intent)
    }

    private fun handleWakeCommand(intent: Intent?) {
        val command = intent?.getStringExtra(OmniaWakeService.EXTRA_COMMAND)?.trim().orEmpty()
        if (command.isNotBlank()) {
            input.setText(command)
            addMessage("XADICHA • FON OVOZI", "Uyg‘otish so‘zidan keyingi buyruq aniqlandi. Yuborish uchun tekshiring.", false)
            sendMessage()
            intent?.removeExtra(OmniaWakeService.EXTRA_COMMAND)
        }
    }

    private fun listen() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Bu telefonda ovoz tanish mavjud emas", Toast.LENGTH_LONG).show(); return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "uz-UZ")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "XADICHA ga gapiring")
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
            addMessage("XADICHA", "Xotira serveri uchun avval Sozlama orqali API manzilini ulang.", false)
            return
        }
        status.text = "XOTIRA YUKLANMOQDA…"
        runIo {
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
                addMessage("XADICHA • XOTIRA", text, false)
                runOnUiThread { status.text = "PERSONAL AI • READY" }
            } catch (e: Exception) {
                addMessage("XADICHA", "Xotirani olishda xatolik: ${e.message}", false)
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
        runIo {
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
                addMessage("XADICHA • INTERNET", answer, false)
                runOnUiThread { status.text = "PERSONAL AI • READY" }
            } catch (e: Exception) {
                addMessage("XADICHA", "Internet qidiruvida xatolik: ${e.message}", false)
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
            .setTitle("XADICHA server sozlamasi")
            .setMessage("AI javoblari uchun ishlayotgan XADICHA API manzilini kiriting.")
            .setView(field)
            .setPositiveButton("Saqlash") { _, _ -> save() }
            .setNegativeButton("Bekor qilish", null)
            .show()
    }
}


/** Lightweight custom-drawn orb; no network calls or continuous animation loops. */
private class OmniaOrbView(context: Context) : View(context) {
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
        color = Color.argb(170, 197, 157, 255)
    }
    private val core = Paint(Paint.ANTI_ALIAS_FLAG)
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(190, 235, 248)
        textAlign = Paint.Align.CENTER
        textSize = 11f * resources.displayMetrics.density
        typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD)
    }
    private val density = resources.displayMetrics.density

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height * 0.47f
        val radius = minOf(width * 0.20f, height * 0.40f)
        glow.shader = RadialGradient(cx, cy, radius * 1.7f,
            intArrayOf(Color.argb(90, 25, 177, 226), Color.argb(0, 10, 16, 31)),
            null, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, radius * 1.7f, glow)
        core.shader = RadialGradient(cx - radius * .25f, cy - radius * .30f, radius * 1.25f,
            intArrayOf(Color.rgb(239, 222, 255), Color.rgb(139, 82, 208), Color.rgb(31, 14, 58)),
            floatArrayOf(0f, .42f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, radius, core)
        core.shader = null
        canvas.drawCircle(cx, cy, radius * 1.22f, ring)
        ring.strokeWidth = 1f
        ring.color = Color.argb(100, 193, 148, 255)
        canvas.drawCircle(cx, cy, radius * 1.43f, ring)
        ring.color = Color.argb(170, 197, 157, 255)
        canvas.drawArc(RectF(cx - radius * 1.55f, cy - radius * 1.55f,
            cx + radius * 1.55f, cy + radius * 1.55f), 205f, 125f, false, ring)
        canvas.drawArc(RectF(cx - radius * 1.55f, cy - radius * 1.55f,
            cx + radius * 1.55f, cy + radius * 1.55f), 25f, 105f, false, ring)
        canvas.drawText("X A D I C H A", cx, height - 5f * density, label)
    }
}
