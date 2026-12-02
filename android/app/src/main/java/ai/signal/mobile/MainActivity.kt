package ai.signal.mobile

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Button

class MainActivity : Activity() {
    private lateinit var status: TextView
    private var demoMode = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(12, 18, 30)
        window.navigationBarColor = Color.rgb(12, 18, 30)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 36, 24, 24)
            setBackgroundColor(Color.rgb(12, 18, 30))
        }
        fun label(value: String, size: Float, color: Int = Color.WHITE) =
            TextView(this).apply {
                text = value
                textSize = size
                setTextColor(color)
                setPadding(0, 10, 0, 10)
            }

        root.addView(label("SIGNAL.AI", 30f))
        root.addView(label("MOBILE TRADING CONTROL", 12f, Color.LTGRAY))
        status = label("HOLAT: DEMO UI • MT5 ULANMAGAN", 15f, Color.YELLOW)
        root.addView(status)
        root.addView(label("Hisob: ulanmagan", 18f))
        root.addView(label("Strategiya: EMA • RSI • MACD • ATR", 15f))
        root.addView(label("Risk sozlamasi: 0.5% (faqat ko‘rsatkich)", 14f))
        root.addView(label("Kunlik zarar chegarasi: 5% (faqat ko‘rsatkich)", 14f))
        root.addView(label("Bookmap: ulanmagan", 14f, Color.LTGRAY))

        val demo = Button(this).apply {
            text = "DEMO REJIMI: YOQILGAN"
            setOnClickListener {
                demoMode = !demoMode
                text = if (demoMode) "DEMO REJIMI: YOQILGAN" else "DEMO REJIMI: O‘CHIRILGAN"
                status.text = if (demoMode)
                    "HOLAT: DEMO UI • MT5 ULANMAGAN"
                else
                    "HOLAT: PAUZA • MT5 ULANMAGAN"
            }
        }
        root.addView(demo)
        root.addView(label(
            "Eslatma: bu boshlang‘ich boshqaruv ekranidir. " +
            "Hozircha real kotirovka olmaydi va order yubormaydi. " +
            "MT5 Android EA ishga tushirmaydi; avtomatik savdo uchun " +
            "EA ishlaydigan MT5 terminali yoki mos broker API kerak.",
            13f, Color.LTGRAY
        ))
        root.gravity = Gravity.TOP
        setContentView(root)
    }
}
