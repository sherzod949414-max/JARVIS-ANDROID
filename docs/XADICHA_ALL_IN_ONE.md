# XADICHA AI — yagona loyiha jamlanmasi

**Hujjat maqsadi:** JARVIS-ANDROID/OMNIA repozitoriyasida shu kungacha yig‘ilgan ishlar, modullar, qarorlar, ochiq vazifalar va tekshiruv chegaralarini bitta joyda saqlash.

**Loyiha egasi:** foydalanuvchi.  
**Mahsulot nomi:** XADICHA AI.  
**Asosiy platforma:** Android telefon.  
**VPS majburiy emas:** telefon ilovasi mustaqil ishlashi ko‘zda tutiladi; tashqi AI provayderi ishlatilsa internet va uning API kaliti talab qilinishi mumkin.

---

## 1. Yakuniy maqsad

XADICHA — foydalanuvchining shaxsiy, o‘zbek tilida muloqot qiladigan AI yordamchisi. U bitta Android ilovasida quyidagi vazifalarni birlashtirishi kerak:

- tabiiy tilda suhbat, tushunish va murakkab vazifalarni rejalash;
- ovozdan matnga va matndan ovozga ishlash;
- vazifaga mos mutaxassis profilini avtomatik tanlash;
- foydalanuvchi ruxsat bergan xotira va bilimlardan foydalanish;
- hujjat, tadqiqot, dasturlash, biznes va kundalik ishlar bo‘yicha yordam;
- Android funksiyalarini faqat ruxsatlar va xavfsiz tasdiqlash bilan boshqarish;
- maxfiylik, Cyber Shield va oilaviy xavfsizlik;
- har bir bajarilgan ish natijasini tekshirish va rost holatini bildirish.

10 000 mutaxassis — alohida o‘qitilgan 10 000 ta model degani emas. Bu bitta asosiy AI provayderi yoki mahalliy model orqali chaqiriladigan, vazifaga mos bilim/rol ko‘rsatmalari katalogidir. Haqiqiy natija bilim manbalari, model sifati, sinov va tekshiruvga bog‘liq.

## 2. Yagona arxitektura

| Qism | Vazifasi | Hozirgi holat |
|---|---|---|
| XADICHA Android | Asosiy mobil ilova, chat va ovoz interfeysi | Repozitoriyada mavjud; yakuniy qurilma sinovi shart |
| XADICHA CORE | API, vazifalarni qabul qilish va boshqarish | OMNIA CORE backend asoslari mavjud |
| XADICHA BRAIN | Asosiy model bilan fikrlash | Sozlangan tashqi provayder interfeysi; alohida foundation model emas |
| XADICHA MEMORY | Suhbat/xotira saqlash va qidirish | SQLite asosidagi API; serverda doimiy disk bo‘lmasa saqlanish kafolatlanmaydi |
| XADICHA COMMAND | Vazifa va mutaxassislarni muvofiqlashtirish | Orkestratsiya asoslari mavjud |
| XADICHA KNOWLEDGE | Bilim va ichki qidiruv | Saqlangan ma’lumotlar bo‘yicha qidiruv mavjud; butun internetni avtomatik bilmaydi |
| XADICHA SPECIALISTS | Mutaxassis rollari va qobiliyat katalogi | Katalog/virtual registr mavjud; barcha profillar faol mustaqil agent emas |
| XADICHA VOICE | Ovozli buyruq va ovozli javob | Android speech input va TTS oqimi mavjud; o‘zbekcha sifat qurilma/enginega bog‘liq |
| XADICHA GUARDIAN | Ruxsat, maxfiylik, tasdiqlash va audit | Talablar va ayrim asoslar mavjud; to‘liq xavfsizlik auditi tugamagan |
| XADICHA CYBER SHIELD | Himoyaviy xavfsizlik va ruxsatli tekshiruv | Dastlabki modul g‘oyalari/kodlari; to‘liq antivirus yoki avtomatik himoya deb bo‘lmaydi |
| XADICHA FAMILY | Rozilikka asoslangan oilaviy xavfsizlik | Dastlabki lokal asoslar; masofaviy kuzatuv yoki juftlangan qurilmalar tayyor emas |
| XADICHA AUTOPILOT | Rejalash va tasdiqlangan ish oqimlari | Rejalash/approval yo‘nalishi; barcha tashqi amallar integratsiyalanmagan |
| XADICHA OFFLINE AI | Telefonda mahalliy model | Hozircha yo‘nalish/hujjat; ishlaydigan offline inference tasdiqlanmagan |
| XADICHA MODEL FACTORY | Turli AI provayder/model adapterlari | Adapter yo‘nalishi; modelni o‘zi o‘qitish amalga oshirilmaydi |
| XADICHA SIMULATOR | Ssenariy va qaror tahlili | Arxitektura imkoniyati; real hayotdagi natija kafolati emas |
| XADICHA BUSINESS | Biznes tadqiqoti va tahlil | Dastlabki modul/yo‘nalish; daromad yoki real bozor ma’lumoti kafolatlanmaydi |

## 3. Mutaxassislar katalogi

Repo README hozirda 94 deklarativ qobiliyat modulini, 3 180 mutaxassis rol profilini va 100 ta qobiliyat shabloni bilan 318 000 ta sahifalab ko‘riladigan virtual profil kombinatsiyasini tasvirlaydi.

GitHub PR tarixida keyingi katalog kengaytmalari, jumladan 4 980 profilga yetkazish va 1 000 ta vazifali QA/queue jarayonlari ham qayd etilgan. README va PR tarixidagi sonlar bir xil emas; shu sababli joriy main branch va backend endpointdan jonli hisob olinmaguncha bitta aniq sonni “hozir ishlayapti” deb e’lon qilmaslik kerak.

Muhim farq:
- katalog profili — rol va ko‘rsatmalar to‘plami;
- virtual profil — rol × qobiliyat shabloni kombinatsiyasi;
- navbatdagi vazifa — modelga yuborilishi kutilayotgan ish;
- bajarilgan vazifa — provayder javobi kelgan ish;
- sifatdan o‘tgan natija — alohida baholashdan o‘tgan javob.

Bular bir-birining o‘rnini bosmaydi. 10 000 profilning mavjudligi 10 000 model yoki bir vaqtda ishlayotgan 10 000 agent degani emas.

## 4. Shu kungacha GitHub’da qayd etilgan asosiy ishlar

### Birlashtirilgan PR’lar (repo qidiruvida merged deb ko‘ringanlar)
- **#13** — mutaxassislar katalogini kengaytirish.
- **#14** — AI provayder xatolarini tushunarli ko‘rsatish, maxfiy kalitlarni logga chiqarmaslik.
- **#15** — murakkab vazifalarda bitta modelga fallback.
- **#16** — 1 000 mutaxassisli o‘zbekcha QA rejimi va Android CI tekshiruvi.
- **#17** — mutaxassislar, ichki bilim qidiruvi va mavzu kengaytmasi.
- **#18** — Android boshqaruv paneli dizayni.
- **#19** — universal chat va avtomatik mutaxassis tanlash.
- **#21** — umumiy provayder chaqiruvlarini ketma-ketlashtirish va 429/5xx qayta urinishlarini cheklash.
- **#22** — 1 000 ta qo‘shimcha mutaxassis profili.
- **#23–#26** — mutaxassislar navbatini xavfsiz tayyorlash/ishga tushirish, takroriy navbatni cheklash va ishga tushirish ilgaklarini tartibga solish.
- **#27** — CHAT va OVOZ rejimlari.
- **#28** — Trading/Volume Profile mutaxassis roli.
- **#29** — health javobida AI sozlanganligi holati.

### Hozir ochiq deb oxirgi GitHub qidiruvida ko‘ringan PR’lar
- [#20 — Ovozga yo‘naltirilgan interfeys](https://github.com/sherzod949414-max/JARVIS-ANDROID/pull/20)
- [#30 — XADICHA Android dizayni va bozor skaneri](https://github.com/sherzod949414-max/JARVIS-ANDROID/pull/30)
- [#31 — 1 000 profilga mo‘ljallangan chegaralangan mutaxassis navbati](https://github.com/sherzod949414-max/JARVIS-ANDROID/pull/31)
- [#32 — XADICHA ekotizimi yo‘l xaritasi va xavfsizlik talablari](https://github.com/sherzod949414-max/JARVIS-ANDROID/pull/32)

Ochiq PR — main’ga qo‘shilgan degani emas. Ularni tekshirmasdan birlashtirilgan deb hisoblamaslik kerak.

## 5. Android ilova va yig‘ish

Repo Android loyihasi Gradle asosida. `.github/workflows/android.yml` GitHub Actions orqali debug APK yig‘ish uchun mo‘ljallangan. Ishonchli APK mavjud deyishdan oldin eng so‘nggi workflow muvaffaqiyatli tugagani va artifact yuklanishi tekshiriladi.

Ilovada ko‘zda tutilgan imkoniyatlar:
- chat va ovoz rejimi;
- o‘zbekcha nutqni tanish va Text-to-Speech;
- mutaxassis tanlash/avtomatik yo‘naltirish;
- xotira va bilim oynalari;
- backend manzilini sozlash;
- XADICHA qora/binafsha/kumush brendingi (PR #30 ochiq bo‘lsa, main’ga hali kirmagan bo‘lishi mumkin).

Telefonning Accessibility, SMS, qo‘ng‘iroq, kontakt yoki boshqa shaxsiy funksiyalariga kirish alohida Android ruxsatlarini talab qiladi. Xabar yuborish, qo‘ng‘iroq qilish, to‘lov, savdo yoki boshqa muhim tashqi amal foydalanuvchi tasdig‘isiz bajarilmasligi kerak.

## 6. Xavfsizlik va maxfiylik qoidalari

- API kalitlari APK ichiga yoki GitHub repozitoriyasiga joylanmaydi.
- Pullik API ishlatilishi faqat foydalanuvchi roziligi bilan.
- Mahalliy model ishlatilsa, telefon xotirasi, RAM, batareya va tezlik chegaralari hisobga olinadi.
- Oila xavfsizligi rozilikka asoslanadi; yashirin kuzatuv yo‘q.
- Cyber Shield faqat himoyaviy va ruxsat berilgan tekshiruvlar uchun.
- SMS, qo‘ng‘iroq, xabar, moliyaviy yoki boshqa tashqi amallar tasdiqlanadi.
- XADICHA har bir vazifani “bajarildi / qisman / bajarilmadi / tekshirib bo‘lmadi” deb rost belgilashi kerak.
- SQLite fayli avtomatik ravishda shifrlangan bo‘lmaydi; sezgir ma’lumotlar uchun alohida himoya va backup rejasi kerak.

## 7. Bozor skaneri va moliyaviy yo‘nalish

PR #30’dagi skaner EMA20/EMA50, RSI va ATR kabi indikatorlar bilan tahlil/signallar berishga mo‘ljallangan. PR matnida Yahoo Finance ommaviy ma’lumotlari ishlatilishi, ular AMarkets/MT5 broker kotirovkalari bilan aynan mos kelmasligi aytilgan. Bu modul avtomatik order ochmaydi va foyda kafolatlamaydi.

## 8. Yakunlanmagan ishlar — bajarish tartibi

1. Ochiq PR’larni ko‘rib chiqish, ziddiyatlarni hal qilish va mos o‘zgarishlarni main’ga xavfsiz kiritish.
2. Android ilova, backend va API shartnomalarini bitta versiyada moslashtirish.
3. AI provayder ulanishini haqiqiy health/check so‘rovi bilan tekshirish; faqat “kalit bor” holatini “AI ishlayapti” deb ko‘rsatmaslik.
4. O‘zbekcha ovozli suhbatni real Android qurilmada tekshirish.
5. Mutaxassis katalogining yagona haqiqiy sonini API va testlar orqali aniqlash.
6. Mutaxassis javoblari uchun manba, baholash va sifat sinovlarini qo‘shish.
7. Telefon amallarini Android ruxsatlari va tasdiqlash bilan integratsiya qilish.
8. Xotira, shifrlash, backup va maxfiylik auditini yakunlash.
9. Cyber Shield va Family modullarini real xavfsizlik sinovlaridan o‘tkazish.
10. Bepul/local model variantini telefon imkoniyatiga moslab sinash; pullik API’ni roziliksiz yoqmaslik.
11. GitHub Actions APK artifact’ini tekshirish, o‘rnatish va real qurilmada regressiya sinovi.
12. Faqat testlardan o‘tgan, foydalanuvchi tasdiqlagan versiyani release qilish.

## 9. Hozirgi rost holat

Bu hujjat loyihaning yagona xaritasi va yig‘ma hisoboti. U barcha modullar bitta ishlaydigan ilovaga allaqachon birlashtirilganini bildirmaydi. Repozitoriyadagi README, PR tavsiflari va avval tayyorlangan kod namunalari turli darajadagi tayyorlikni ifodalaydi. Ishlayotgan deb faqat main branch, muvaffaqiyatli CI, real API tekshiruvi va Android qurilmadagi sinov bilan tasdiqlangan qismlar aytiladi.

**Asosiy repozitoriy:** https://github.com/sherzod949414-max/JARVIS-ANDROID  
**GitHub Actions:** https://github.com/sherzod949414-max/JARVIS-ANDROID/actions  
**Loyiha nomi:** XADICHA AI  
**Mahsulot tamoyili:** bitta shaxsiy yordamchi, yagona boshqaruv markazi, ruxsatga asoslangan amallar va tekshiriladigan natija.
