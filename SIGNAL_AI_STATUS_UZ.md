# SIGNAL.AI — telefon orqali ishlash va sinov rejasi

## Hozirgi holat

- MT5 Expert Advisor manba kodi: `mt5/SignalAI_AutoTrade_EA.mq5`
- EA MQL5 kodi; hozircha MetaEditor'da kompilyatsiya qilingani yoki real/demo hisobda sinovdan o'tgani tasdiqlanmagan.
- Android MT5 ilovasi Expert Advisor'larni ishga tushirmaydi.
- VPS yoki Windows MT5 terminal bo'lmaguncha EA telefonda avtomatik savdo qila olmaydi.

## EA ichidagi mavjud strategiya

- EMA 9/21/50/200 trend filtri
- RSI va MACD tasdig'i
- ATR asosida impuls sham filtri
- Oldingi shamlar maksimum/minimumidan breakout tekshiruvi
- ATR asosida stop-loss va risk/reward bo'yicha take-profit
- Equity asosida pozitsiya hajmini hisoblash
- Kunlik zarar chegarasi va kunlik bitimlar soni cheklovi
- Magic number orqali EA pozitsiyalarini ajratish
- Spread va brokerning minimal stop masofasi tekshiruvi

## Xavfsiz standart sozlamalar

- `EnableAutoTrading = false`
- `AllowRealAccount = false`
- `RiskPercent = 0.50`
- `DailyLossLimitPct = 5.00`

Bu cheklovlar foydani kafolatlamaydi va maksimal zarar miqdorini mutlaq kafolatlamaydi. Kunlik zarar himoyasi yangi bitim ochishni to'xtatadi; ochiq pozitsiyalarni avtomatik yopish mexanizmi emas.

## Keyingi majburiy tekshiruvlar

1. MetaEditor'da kompilyatsiya qilish va barcha xatolarni tuzatish.
2. Strategiya testerida turli instrument va timeframe'larda backtest.
3. Demo hisobda forward-test.
4. Spread, komissiya, slippage va broker stop-level sharoitlarini tekshirish.
5. Faqat natijalar tekshirilgandan keyin ishga tushirish muhitini tanlash.

## Telefon bilan ishlash

Telefon orqali kod va sozlamalarni ko'rish mumkin. Lekin MT5 Android ichida EA ishlamaydi. Avtomatik ijro uchun keyinchalik Windows MT5 terminali ishlaydigan VPS yoki kompyuter kerak bo'ladi. VPS hozir sotib olinmasin — avval kod kompilyatsiya va demo sinovdan o'tishi kerak.
