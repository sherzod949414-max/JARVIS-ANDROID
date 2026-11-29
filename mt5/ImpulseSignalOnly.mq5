//+------------------------------------------------------------------+
//| ImpulseSignalOnly.mq5                                            |
//| Signal-only MT5 EA: NEVER opens, modifies, or closes trades.     |
//+------------------------------------------------------------------+
#property strict
#property version   "1.00"
#property description "Impulse BUY/SELL alerts for M1 through MN1. No auto-trading."

input int      FastEMA              = 9;
input int      SlowEMA              = 21;
input int      ATRPeriod            = 14;
input int      RSIPeriod            = 14;
input double   MinBodyATR           = 0.80;
input double   StopATR              = 1.50;
input double   RewardRisk           = 2.00;
input double   RiskPercent          = 1.00; // Informational estimate only
input double   DailyMaxLossPercent  = 5.00;
input int      ScanSeconds          = 10;
input bool     EnablePush           = true;
input bool     EnablePopup          = true;

ENUM_TIMEFRAMES Frames[] = { PERIOD_M1, PERIOD_M5, PERIOD_M15, PERIOD_M30,
                             PERIOD_H1, PERIOD_H4, PERIOD_D1, PERIOD_W1, PERIOD_MN1 };
datetime LastProcessed[];
double DayStartEquity = 0.0;
int DayKey = 0;
bool LossLimitNotified = false;

int MakeDayKey()
{
   MqlDateTime t;
   TimeToStruct(TimeCurrent(), t); // broker server date
   return t.year * 10000 + t.mon * 100 + t.day;
}

string DayVariableName(const int key)
{
   return StringFormat("ImpulseEA_%I64d_%d", AccountInfoInteger(ACCOUNT_LOGIN), key);
}

void LoadDailyBaseline()
{
   int key = MakeDayKey();
   if(key != DayKey)
   {
      DayKey = key;
      string name = DayVariableName(key);
      if(GlobalVariableCheck(name))
         DayStartEquity = GlobalVariableGet(name);
      else
      {
         DayStartEquity = AccountInfoDouble(ACCOUNT_EQUITY);
         GlobalVariableSet(name, DayStartEquity);
      }
      LossLimitNotified = false;
   }
}

bool DailyLossLimitReached()
{
   LoadDailyBaseline();
   if(DayStartEquity <= 0.0) return false;
   double lossPct = (DayStartEquity - AccountInfoDouble(ACCOUNT_EQUITY))
                    / DayStartEquity * 100.0;
   if(lossPct >= DailyMaxLossPercent)
   {
      if(!LossLimitNotified)
      {
         string msg = StringFormat("Impulse EA: kunlik zarar %.2f%% ga yetdi. Yangi signallar to'xtatildi.",
                                   lossPct);
         Alert(msg);
         if(EnablePush) SendNotification(msg);
         LossLimitNotified = true;
      }
      return true;
   }
   return false;
}

string TFName(ENUM_TIMEFRAMES tf)
{
   switch(tf)
   {
      case PERIOD_M1: return "M1";
      case PERIOD_M5: return "M5";
      case PERIOD_M15: return "M15";
      case PERIOD_M30: return "M30";
      case PERIOD_H1: return "H1";
      case PERIOD_H4: return "H4";
      case PERIOD_D1: return "D1";
      case PERIOD_W1: return "W1";
      case PERIOD_MN1: return "MN1";
   }
   return EnumToString(tf);
}

void EmitSignal(const string side, ENUM_TIMEFRAMES tf, double entry,
                double sl, double tp, datetime candleTime)
{
   int digits = (int)SymbolInfoInteger(_Symbol, SYMBOL_DIGITS);
   double riskDistance = MathAbs(entry - sl);
   double riskCash = AccountInfoDouble(ACCOUNT_EQUITY) * RiskPercent / 100.0;
   double tickSize = SymbolInfoDouble(_Symbol, SYMBOL_TRADE_TICK_SIZE);
   double tickValue = SymbolInfoDouble(_Symbol, SYMBOL_TRADE_TICK_VALUE);
   double volumeStep = SymbolInfoDouble(_Symbol, SYMBOL_VOLUME_STEP);
   double estimatedLots = 0.0;
   if(tickSize > 0 && tickValue > 0 && volumeStep > 0 && riskDistance > 0)
   {
      double lossPerLot = (riskDistance / tickSize) * tickValue;
      if(lossPerLot > 0)
      {
         estimatedLots = MathFloor((riskCash / lossPerLot) / volumeStep) * volumeStep;
         estimatedLots = MathMax(SymbolInfoDouble(_Symbol, SYMBOL_VOLUME_MIN),
                                 MathMin(SymbolInfoDouble(_Symbol, SYMBOL_VOLUME_MAX), estimatedLots));
      }
   }

   string msg = StringFormat("%s %s | %s | Entry: %s | SL: %s | TP: %s | Risk: %.2f%% | Lot est.: %.2f",
      side, _Symbol, TFName(tf),
      DoubleToString(entry, digits), DoubleToString(sl, digits),
      DoubleToString(tp, digits), RiskPercent, estimatedLots);

   Print(msg);
   if(EnablePopup) Alert(msg);
   if(EnablePush) SendNotification(msg);
}

void ScanFrame(ENUM_TIMEFRAMES tf, int index)
{
   datetime barTime = iTime(_Symbol, tf, 1); // last closed candle
   if(barTime <= 0 || barTime == LastProcessed[index]) return;
   LastProcessed[index] = barTime;

   int hFast = iMA(_Symbol, tf, FastEMA, 0, MODE_EMA, PRICE_CLOSE);
   int hSlow = iMA(_Symbol, tf, SlowEMA, 0, MODE_EMA, PRICE_CLOSE);
   int hATR  = iATR(_Symbol, tf, ATRPeriod);
   int hRSI  = iRSI(_Symbol, tf, RSIPeriod, PRICE_CLOSE);
   if(hFast == INVALID_HANDLE || hSlow == INVALID_HANDLE ||
      hATR == INVALID_HANDLE || hRSI == INVALID_HANDLE)
   {
      if(hFast != INVALID_HANDLE) IndicatorRelease(hFast);
      if(hSlow != INVALID_HANDLE) IndicatorRelease(hSlow);
      if(hATR  != INVALID_HANDLE) IndicatorRelease(hATR);
      if(hRSI  != INVALID_HANDLE) IndicatorRelease(hRSI);
      return;
   }

   double fast[], slow[], atr[], rsi[];
   ArraySetAsSeries(fast, true); ArraySetAsSeries(slow, true);
   ArraySetAsSeries(atr, true);  ArraySetAsSeries(rsi, true);
   bool copied = (CopyBuffer(hFast, 0, 1, 1, fast) == 1 &&
                  CopyBuffer(hSlow, 0, 1, 1, slow) == 1 &&
                  CopyBuffer(hATR,  0, 1, 1, atr)  == 1 &&
                  CopyBuffer(hRSI,  0, 1, 1, rsi)  == 1);
   IndicatorRelease(hFast); IndicatorRelease(hSlow);
   IndicatorRelease(hATR);  IndicatorRelease(hRSI);
   if(!copied || atr[0] <= 0) return;

   double open1 = iOpen(_Symbol, tf, 1);
   double close1 = iClose(_Symbol, tf, 1);
   double body = MathAbs(close1 - open1);
   if(body < atr[0] * MinBodyATR) return;

   if(DailyLossLimitReached()) return;

   double entry = SymbolInfoDouble(_Symbol, SYMBOL_BID);
   if(close1 > open1 && close1 > fast[0] && fast[0] > slow[0] && rsi[0] >= 55.0)
   {
      double sl = entry - atr[0] * StopATR;
      double tp = entry + (entry - sl) * RewardRisk;
      EmitSignal("BUY", tf, entry, sl, tp, barTime);
   }
   else if(close1 < open1 && close1 < fast[0] && fast[0] < slow[0] && rsi[0] <= 45.0)
   {
      double sl = entry + atr[0] * StopATR;
      double tp = entry - (sl - entry) * RewardRisk;
      EmitSignal("SELL", tf, entry, sl, tp, barTime);
   }
}

int OnInit()
{
   ArrayResize(LastProcessed, ArraySize(Frames));
   ArrayInitialize(LastProcessed, 0);
   LoadDailyBaseline();
   EventSetTimer(MathMax(ScanSeconds, 2));
   Print("Impulse Signal Only started on ", _Symbol,
         ". It sends alerts only and DOES NOT place trades.");
   return INIT_SUCCEEDED;
}

void OnDeinit(const int reason)
{
   EventKillTimer();
}

void OnTimer()
{
   if(DailyLossLimitReached()) return;
   for(int i = 0; i < ArraySize(Frames); i++)
      ScanFrame(Frames[i], i);
}

void OnTick()
{
   // Intentionally empty: no order functions are used in this EA.
}
//+------------------------------------------------------------------+
