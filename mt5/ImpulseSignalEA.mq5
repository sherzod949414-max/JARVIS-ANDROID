//+------------------------------------------------------------------+
//| Impulse Signal EA - ALERT ONLY                                   |
//| Scans the chart symbol on M1..MN1. Never opens or modifies trades. |
//+------------------------------------------------------------------+
#property strict
#property version   "1.00"
#property description "Impulse-based BUY/SELL alerts with SL/TP and daily loss lock."

input int      FastEMA              = 9;
input int      SlowEMA              = 21;
input int      RSIPeriod            = 14;
input int      ATRPeriod            = 14;
input double   ImpulseATRMultiplier = 1.20;
input double   StopATRMultiplier    = 1.50;
input double   RewardRisk           = 2.00;
input double   RiskPercent          = 1.00;
input double   DailyLossLimitPct    = 5.00;
input bool     EnablePush           = true;
input bool     EnablePopup          = true;
input bool     ScanAllTimeframes    = true;

ENUM_TIMEFRAMES Frames[] =
{
   PERIOD_M1, PERIOD_M2, PERIOD_M3, PERIOD_M4, PERIOD_M5, PERIOD_M6,
   PERIOD_M10, PERIOD_M12, PERIOD_M15, PERIOD_M20, PERIOD_M30,
   PERIOD_H1, PERIOD_H2, PERIOD_H3, PERIOD_H4, PERIOD_H6, PERIOD_H8,
   PERIOD_H12, PERIOD_D1, PERIOD_W1, PERIOD_MN1
};

datetime LastBarSeen[21];
int DayKey = -1;
double DayStartEquity = 0.0;
bool DailyLockNotified = false;

string TfName(const ENUM_TIMEFRAMES tf) { return EnumToString(tf); }

int MakeDayKey()
{
   MqlDateTime dt;
   TimeToStruct(TimeTradeServer(), dt);
   return dt.year * 10000 + dt.mon * 100 + dt.day;
}

void RefreshDailyBaseline()
{
   int key = MakeDayKey();
   string prefix = "ImpulseEA_" + IntegerToString((long)AccountInfoInteger(ACCOUNT_LOGIN));
   string gv = prefix + "_day";
   string ge = prefix + "_equity";

   if(key != DayKey)
   {
      DayKey = key;
      if(GlobalVariableCheck(gv) && (int)GlobalVariableGet(gv) == key && GlobalVariableCheck(ge))
         DayStartEquity = GlobalVariableGet(ge);
      else
      {
         DayStartEquity = AccountInfoDouble(ACCOUNT_EQUITY);
         GlobalVariableSet(gv, (double)key);
         GlobalVariableSet(ge, DayStartEquity);
      }
      DailyLockNotified = false;
   }
}

bool DailyLossLimitReached()
{
   RefreshDailyBaseline();
   if(DayStartEquity <= 0.0) return false;
   double equity = AccountInfoDouble(ACCOUNT_EQUITY);
   double lossPct = (DayStartEquity - equity) / DayStartEquity * 100.0;
   if(lossPct >= DailyLossLimitPct)
   {
      if(!DailyLockNotified)
      {
         string msg = StringFormat("DAILY LOSS LIMIT: %.2f%% (limit %.2f%%). Signals paused until next broker-server day.",
                                   lossPct, DailyLossLimitPct);
         Print(msg);
         if(EnablePopup) Alert(msg);
         if(EnablePush) SendNotification(msg);
         DailyLockNotified = true;
      }
      return true;
   }
   return false;
}

double EstimateLots(const double entry, const double stop)
{
   double riskMoney = AccountInfoDouble(ACCOUNT_EQUITY) * RiskPercent / 100.0;
   double tickSize = SymbolInfoDouble(_Symbol, SYMBOL_TRADE_TICK_SIZE);
   double tickValue = SymbolInfoDouble(_Symbol, SYMBOL_TRADE_TICK_VALUE);
   double distance = MathAbs(entry - stop);
   if(tickSize <= 0.0 || tickValue <= 0.0 || distance <= 0.0) return 0.0;
   double lossPerLot = (distance / tickSize) * tickValue;
   if(lossPerLot <= 0.0) return 0.0;
   double rawLots = riskMoney / lossPerLot;
   double minLot = SymbolInfoDouble(_Symbol, SYMBOL_VOLUME_MIN);
   double maxLot = SymbolInfoDouble(_Symbol, SYMBOL_VOLUME_MAX);
   double step = SymbolInfoDouble(_Symbol, SYMBOL_VOLUME_STEP);
   if(step <= 0.0) return 0.0;
   double lots = MathFloor(rawLots / step) * step;
   lots = MathMax(0.0, MathMin(maxLot, lots));
   if(lots < minLot) return 0.0;
   return NormalizeDouble(lots, 8);
}

bool ReadValue(const int handle, const int shift, double &value)
{
   double buffer[];
   ArraySetAsSeries(buffer, true);
   if(CopyBuffer(handle, 0, shift, 1, buffer) != 1) return false;
   value = buffer[0];
   return true;
}

void CheckTimeframe(const ENUM_TIMEFRAMES tf, const int slot)
{
   datetime barTime = iTime(_Symbol, tf, 0);
   if(barTime <= 0 || barTime == LastBarSeen[slot]) return;
   LastBarSeen[slot] = barTime;

   int hFast = iMA(_Symbol, tf, FastEMA, 0, MODE_EMA, PRICE_CLOSE);
   int hSlow = iMA(_Symbol, tf, SlowEMA, 0, MODE_EMA, PRICE_CLOSE);
   int hRsi = iRSI(_Symbol, tf, RSIPeriod, PRICE_CLOSE);
   int hAtr = iATR(_Symbol, tf, ATRPeriod);
   if(hFast == INVALID_HANDLE || hSlow == INVALID_HANDLE ||
      hRsi == INVALID_HANDLE || hAtr == INVALID_HANDLE)
   {
      if(hFast != INVALID_HANDLE) IndicatorRelease(hFast);
      if(hSlow != INVALID_HANDLE) IndicatorRelease(hSlow);
      if(hRsi != INVALID_HANDLE) IndicatorRelease(hRsi);
      if(hAtr != INVALID_HANDLE) IndicatorRelease(hAtr);
      return;
   }

   double fast, slow, rsi, atr;
   bool ok = ReadValue(hFast, 1, fast) && ReadValue(hSlow, 1, slow) &&
             ReadValue(hRsi, 1, rsi) && ReadValue(hAtr, 1, atr);
   IndicatorRelease(hFast);
   IndicatorRelease(hSlow);
   IndicatorRelease(hRsi);
   IndicatorRelease(hAtr);
   if(!ok || atr <= 0.0) return;

   MqlRates candle[];
   ArraySetAsSeries(candle, true);
   if(CopyRates(_Symbol, tf, 1, 1, candle) != 1) return;
   double body = MathAbs(candle[0].close - candle[0].open);
   if(body < atr * ImpulseATRMultiplier) return;

   bool buy = candle[0].close > candle[0].open && fast > slow && rsi >= 55.0;
   bool sell = candle[0].close < candle[0].open && fast < slow && rsi <= 45.0;
   if(!buy && !sell) return;
   if(DailyLossLimitReached()) return;

   double entry = SymbolInfoDouble(_Symbol, buy ? SYMBOL_ASK : SYMBOL_BID);
   double sl = buy ? entry - atr * StopATRMultiplier : entry + atr * StopATRMultiplier;
   double tp = buy ? entry + (entry - sl) * RewardRisk : entry - (sl - entry) * RewardRisk;
   int digits = (int)SymbolInfoInteger(_Symbol, SYMBOL_DIGITS);
   entry = NormalizeDouble(entry, digits);
   sl = NormalizeDouble(sl, digits);
   tp = NormalizeDouble(tp, digits);
   double lots = EstimateLots(entry, sl);

   string side = buy ? "BUY" : "SELL";
   string lotText = lots > 0.0 ? DoubleToString(lots, 2) : "n/a - verify broker volume/tick settings";
   string msg = StringFormat("%s SIGNAL | %s | %s\nEntry: %.*f\nSL: %.*f\nTP: %.*f\nRisk estimate: %.2f%% | Est. lot: %s\nDaily loss cap: %.1f%%",
                             side, _Symbol, TfName(tf), digits, entry, digits, sl,
                             digits, tp, RiskPercent, lotText, DailyLossLimitPct);
   Print(msg);
   if(EnablePopup) Alert(msg);
   if(EnablePush) SendNotification(msg);
}

int OnInit()
{
   ArrayInitialize(LastBarSeen, 0);
   RefreshDailyBaseline();
   EventSetTimer(10);
   Print("Impulse Signal EA loaded. ALERT ONLY: it does not place trades.");
   return INIT_SUCCEEDED;
}

void OnDeinit(const int reason) { EventKillTimer(); }

void OnTimer()
{
   if(DailyLossLimitReached()) return;
   if(ScanAllTimeframes)
      for(int i = 0; i < ArraySize(Frames); i++) CheckTimeframe(Frames[i], i);
   else
      CheckTimeframe((ENUM_TIMEFRAMES)_Period, 0);
}

void OnTick() { }
