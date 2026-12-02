//+------------------------------------------------------------------+
//| SIGNAL.AI AutoTrade EA                                           |
//| MT5 Expert Advisor - demo-first, guarded automatic execution     |
//+------------------------------------------------------------------+
#property strict
#property version   "0.10"
#property description "EMA/RSI/MACD/ATR impulse-breakout EA with risk and daily-loss guards."

#include <Trade/Trade.mqh>

input bool   EnableAutoTrading       = false; // Must be explicitly enabled by the user
input bool   AllowRealAccount        = false; // Real accounts remain blocked by default
input double RiskPercent             = 0.50;  // Risk estimate per trade, % of equity
input double DailyLossLimitPct       = 5.00;  // Stop opening new trades at this daily equity loss
input int    FastEMA                 = 9;
input int    SignalEMA               = 21;
input int    TrendEMA                = 50;
input int    LongTrendEMA            = 200;
input int    RSIPeriod               = 14;
input int    ATRPeriod               = 14;
input int    MACDFast                = 12;
input int    MACDSlow                = 26;
input int    MACDSignal              = 9;
input double MinImpulseATR           = 1.10;
input double StopATRMultiplier       = 1.50;
input double RewardRisk              = 2.00;
input int    BreakoutLookback        = 10;
input bool   RequireBreakout         = true;
input int    MaxTotalOpenPositions   = 2;  // Across all symbols for this EA magic number
input int    MaxEntriesPerDay        = 5;
input int    MaxSpreadPoints         = 40;
input ulong  MagicNumber             = 20261130;
input int    DeviationPoints         = 20;
input bool   EnablePushNotification  = true;

CTrade trade;
int hFast = INVALID_HANDLE;
int hSignal = INVALID_HANDLE;
int hTrend = INVALID_HANDLE;
int hLongTrend = INVALID_HANDLE;
int hRSI = INVALID_HANDLE;
int hATR = INVALID_HANDLE;
int hMACD = INVALID_HANDLE;
datetime lastBarTime = 0;
int currentDayKey = -1;
double dayStartEquity = 0.0;
bool dailyLimitAlerted = false;

string DailyKeyName()
{
   return "SIGNALAI_DAY_" + IntegerToString((long)AccountInfoInteger(ACCOUNT_LOGIN)) +
          "_" + IntegerToString((long)MagicNumber);
}
string EquityKeyName() { return DailyKeyName() + "_EQUITY"; }

int BrokerDayKey()
{
   MqlDateTime dt;
   TimeToStruct(TimeTradeServer(), dt);
   return dt.year * 10000 + dt.mon * 100 + dt.day;
}

void RefreshDailyBaseline()
{
   int key = BrokerDayKey();
   if(key == currentDayKey) return;

   currentDayKey = key;
   string dayKey = DailyKeyName();
   string equityKey = EquityKeyName();

   if(GlobalVariableCheck(dayKey) && (int)GlobalVariableGet(dayKey) == key &&
      GlobalVariableCheck(equityKey))
   {
      dayStartEquity = GlobalVariableGet(equityKey);
   }
   else
   {
      dayStartEquity = AccountInfoDouble(ACCOUNT_EQUITY);
      GlobalVariableSet(dayKey, (double)key);
      GlobalVariableSet(equityKey, dayStartEquity);
   }
   dailyLimitAlerted = false;
}

bool DailyLossLimitReached()
{
   RefreshDailyBaseline();
   if(dayStartEquity <= 0.0) return true; // Fail closed if baseline is invalid

   double equity = AccountInfoDouble(ACCOUNT_EQUITY);
   double lossPct = (dayStartEquity - equity) / dayStartEquity * 100.0;
   if(lossPct >= DailyLossLimitPct)
   {
      if(!dailyLimitAlerted)
      {
         string message = StringFormat("SIGNAL.AI: daily loss guard reached (%.2f%% / %.2f%%). New entries are blocked until the next broker day.",
                                       lossPct, DailyLossLimitPct);
         Print(message);
         Alert(message);
         if(EnablePushNotification) SendNotification(message);
         dailyLimitAlerted = true;
      }
      return true;
   }
   return false;
}

bool ReadBufferValue(const int handle, const int buffer, const int shift, double &value)
{
   double values[];
   ArraySetAsSeries(values, true);
   if(handle == INVALID_HANDLE || CopyBuffer(handle, buffer, shift, 1, values) != 1)
      return false;
   value = values[0];
   return true;
}

int CountOurOpenPositions()
{
   int count = 0;
   for(int i = PositionsTotal() - 1; i >= 0; --i)
   {
      ulong ticket = PositionGetTicket(i);
      if(ticket == 0) continue;
      if((ulong)PositionGetInteger(POSITION_MAGIC) == MagicNumber)
         count++;
   }
   return count;
}

bool HasOurPositionOnSymbol(const string symbol)
{
   for(int i = PositionsTotal() - 1; i >= 0; --i)
   {
      ulong ticket = PositionGetTicket(i);
      if(ticket == 0) continue;
      if((ulong)PositionGetInteger(POSITION_MAGIC) == MagicNumber &&
         PositionGetString(POSITION_SYMBOL) == symbol)
         return true;
   }
   return false;
}

int CountOurEntriesToday()
{
   MqlDateTime dt;
   TimeToStruct(TimeTradeServer(), dt);
   dt.hour = 0; dt.min = 0; dt.sec = 0;
   datetime dayStart = StructToTime(dt);
   if(!HistorySelect(dayStart, TimeTradeServer())) return MaxEntriesPerDay; // Fail closed

   // Count unique entry orders, not individual deals: partial fills must
   // consume only one daily entry slot.
   ulong countedOrders[];
   int count = 0;
   int total = HistoryDealsTotal();
   for(int i = 0; i < total; ++i)
   {
      ulong deal = HistoryDealGetTicket(i);
      if(deal == 0) continue;
      if((ulong)HistoryDealGetInteger(deal, DEAL_MAGIC) != MagicNumber) continue;
      ENUM_DEAL_ENTRY entry = (ENUM_DEAL_ENTRY)HistoryDealGetInteger(deal, DEAL_ENTRY);
      if(entry != DEAL_ENTRY_IN && entry != DEAL_ENTRY_INOUT) continue;

      ulong orderId = (ulong)HistoryDealGetInteger(deal, DEAL_ORDER);
      if(orderId == 0) continue;
      bool alreadyCounted = false;
      for(int j = 0; j < ArraySize(countedOrders); ++j)
      {
         if(countedOrders[j] == orderId) { alreadyCounted = true; break; }
      }
      if(!alreadyCounted)
      {
         int n = ArraySize(countedOrders);
         ArrayResize(countedOrders, n + 1);
         countedOrders[n] = orderId;
         count++;
      }
   }
   return count;
}

int VolumeDigits(const double step)
{
   if(step >= 1.0) return 0;
   if(step >= 0.1) return 1;
   if(step >= 0.01) return 2;
   if(step >= 0.001) return 3;
   return 4;
}

double CalculateVolume(const ENUM_ORDER_TYPE orderType, const double entry, const double stop)
{
   double riskMoney = AccountInfoDouble(ACCOUNT_EQUITY) * RiskPercent / 100.0;
   double oneLotResult = 0.0;
   if(riskMoney <= 0.0 ||
      !OrderCalcProfit(orderType, _Symbol, 1.0, entry, stop, oneLotResult))
      return 0.0;

   double lossPerLot = MathAbs(oneLotResult);
   if(lossPerLot <= 0.0) return 0.0;

   double minVolume = SymbolInfoDouble(_Symbol, SYMBOL_VOLUME_MIN);
   double maxVolume = SymbolInfoDouble(_Symbol, SYMBOL_VOLUME_MAX);
   double step = SymbolInfoDouble(_Symbol, SYMBOL_VOLUME_STEP);
   if(step <= 0.0 || minVolume <= 0.0) return 0.0;

   double volume = MathFloor((riskMoney / lossPerLot) / step) * step;
   volume = MathMin(volume, maxVolume);
   if(volume < minVolume) return 0.0;
   return NormalizeDouble(volume, VolumeDigits(step));
}

bool SpreadIsAcceptable()
{
   MqlTick tick;
   if(!SymbolInfoTick(_Symbol, tick)) return false;
   double point = SymbolInfoDouble(_Symbol, SYMBOL_POINT);
   if(point <= 0.0 || tick.ask <= tick.bid) return false;
   double spreadPoints = (tick.ask - tick.bid) / point;
   if(MaxSpreadPoints > 0 && spreadPoints > MaxSpreadPoints)
   {
      PrintFormat("SIGNAL.AI: spread %.1f points exceeds limit %d.", spreadPoints, MaxSpreadPoints);
      return false;
   }
   return true;
}

void EvaluateClosedBar()
{
   if(!EnableAutoTrading)
   {
      Comment("SIGNAL.AI EA loaded - AUTO TRADING DISABLED. Enable only after demo testing.");
      return;
   }

   if(AccountInfoInteger(ACCOUNT_TRADE_MODE) == ACCOUNT_TRADE_MODE_REAL && !AllowRealAccount)
   {
      Comment("SIGNAL.AI: real account blocked. AllowRealAccount is false.");
      return;
   }

   if(DailyLossLimitReached() || CountOurOpenPositions() >= MaxTotalOpenPositions ||
      HasOurPositionOnSymbol(_Symbol) ||
      CountOurEntriesToday() >= MaxEntriesPerDay || !SpreadIsAcceptable())
      return;

   MqlRates rates[];
   ArraySetAsSeries(rates, true);
   int need = MathMax(BreakoutLookback + 2, 3);
   if(CopyRates(_Symbol, _Period, 1, need, rates) < need) return;

   double fast, signal, trend, longTrend, rsi, atr, macdMain, macdSignal;
   if(!ReadBufferValue(hFast, 0, 1, fast) ||
      !ReadBufferValue(hSignal, 0, 1, signal) ||
      !ReadBufferValue(hTrend, 0, 1, trend) ||
      !ReadBufferValue(hLongTrend, 0, 1, longTrend) ||
      !ReadBufferValue(hRSI, 0, 1, rsi) ||
      !ReadBufferValue(hATR, 0, 1, atr) ||
      !ReadBufferValue(hMACD, 0, 1, macdMain) ||
      !ReadBufferValue(hMACD, 1, 1, macdSignal) || atr <= 0.0)
      return;

   double body = MathAbs(rates[0].close - rates[0].open);
   if(body < atr * MinImpulseATR) return;

   double previousHigh = rates[1].high;
   double previousLow = rates[1].low;
   for(int i = 2; i <= BreakoutLookback; ++i)
   {
      previousHigh = MathMax(previousHigh, rates[i].high);
      previousLow = MathMin(previousLow, rates[i].low);
   }

   bool bullishTrend = fast > signal && signal > trend && trend > longTrend;
   bool bearishTrend = fast < signal && signal < trend && trend < longTrend;
   bool bullishCandle = rates[0].close > rates[0].open;
   bool bearishCandle = rates[0].close < rates[0].open;
   bool bullishBreakout = !RequireBreakout || rates[0].close > previousHigh;
   bool bearishBreakout = !RequireBreakout || rates[0].close < previousLow;

   bool buySignal = bullishTrend && bullishCandle && rsi >= 55.0 &&
                    macdMain > macdSignal && bullishBreakout;
   bool sellSignal = bearishTrend && bearishCandle && rsi <= 45.0 &&
                     macdMain < macdSignal && bearishBreakout;
   if(!buySignal && !sellSignal) return;

   MqlTick tick;
   if(!SymbolInfoTick(_Symbol, tick)) return;
   bool isBuy = buySignal;
   ENUM_ORDER_TYPE orderType = isBuy ? ORDER_TYPE_BUY : ORDER_TYPE_SELL;
   double entry = isBuy ? tick.ask : tick.bid;
   double stop = isBuy ? entry - atr * StopATRMultiplier : entry + atr * StopATRMultiplier;
   double target = isBuy ? entry + (entry - stop) * RewardRisk : entry - (stop - entry) * RewardRisk;

   int digits = (int)SymbolInfoInteger(_Symbol, SYMBOL_DIGITS);
   entry = NormalizeDouble(entry, digits);
   stop = NormalizeDouble(stop, digits);
   target = NormalizeDouble(target, digits);

   double point = SymbolInfoDouble(_Symbol, SYMBOL_POINT);
   long stopsLevel = SymbolInfoInteger(_Symbol, SYMBOL_TRADE_STOPS_LEVEL);
   if(point <= 0.0 || MathAbs(entry - stop) < stopsLevel * point ||
      MathAbs(target - entry) < stopsLevel * point)
   {
      Print("SIGNAL.AI: broker minimum stop-distance check failed; trade skipped.");
      return;
   }

   double volume = CalculateVolume(orderType, entry, stop);
   if(volume <= 0.0)
   {
      Print("SIGNAL.AI: calculated volume is below broker minimum or could not be calculated; trade skipped.");
      return;
   }

   string comment = "SIGNAL.AI impulse";
   bool sent = isBuy ? trade.Buy(volume, _Symbol, 0.0, stop, target, comment)
                     : trade.Sell(volume, _Symbol, 0.0, stop, target, comment);

   if(sent && (trade.ResultRetcode() == TRADE_RETCODE_DONE ||
               trade.ResultRetcode() == TRADE_RETCODE_PLACED))
   {
      string side = isBuy ? "BUY" : "SELL";
      string msg = StringFormat("SIGNAL.AI %s opened | %s | TF %s | Lots %.2f | SL %.*f | TP %.*f",
                                side, _Symbol, EnumToString(_Period), volume,
                                digits, stop, digits, target);
      Print(msg);
      Alert(msg);
      if(EnablePushNotification) SendNotification(msg);
   }
   else
   {
      PrintFormat("SIGNAL.AI: order rejected. Retcode=%u, %s",
                  trade.ResultRetcode(), trade.ResultRetcodeDescription());
   }
}

int OnInit()
{
   if(RiskPercent <= 0.0 || RiskPercent > 2.0 || DailyLossLimitPct <= 0.0 ||
      DailyLossLimitPct > 5.0 || StopATRMultiplier <= 0.0 || RewardRisk <= 0.0 ||
      BreakoutLookback < 2 || MaxTotalOpenPositions < 1 || MaxEntriesPerDay < 1)
   {
      Print("SIGNAL.AI: invalid inputs. Risk must be >0 and <=2%; daily loss <=5%; position/trade limits must be positive.");
      return INIT_PARAMETERS_INCORRECT;
   }

   hFast = iMA(_Symbol, _Period, FastEMA, 0, MODE_EMA, PRICE_CLOSE);
   hSignal = iMA(_Symbol, _Period, SignalEMA, 0, MODE_EMA, PRICE_CLOSE);
   hTrend = iMA(_Symbol, _Period, TrendEMA, 0, MODE_EMA, PRICE_CLOSE);
   hLongTrend = iMA(_Symbol, _Period, LongTrendEMA, 0, MODE_EMA, PRICE_CLOSE);
   hRSI = iRSI(_Symbol, _Period, RSIPeriod, PRICE_CLOSE);
   hATR = iATR(_Symbol, _Period, ATRPeriod);
   hMACD = iMACD(_Symbol, _Period, MACDFast, MACDSlow, MACDSignal, PRICE_CLOSE);

   if(hFast == INVALID_HANDLE || hSignal == INVALID_HANDLE ||
      hTrend == INVALID_HANDLE || hLongTrend == INVALID_HANDLE ||
      hRSI == INVALID_HANDLE || hATR == INVALID_HANDLE || hMACD == INVALID_HANDLE)
   {
      Print("SIGNAL.AI: indicator initialization failed.");
      return INIT_FAILED;
   }

   trade.SetExpertMagicNumber(MagicNumber);
   trade.SetDeviationInPoints(DeviationPoints);
   trade.SetTypeFillingBySymbol(_Symbol);
   RefreshDailyBaseline();
   lastBarTime = iTime(_Symbol, _Period, 0);

   Print("SIGNAL.AI AutoTrade EA initialized. AutoTrading=", EnableAutoTrading,
         ". Real-account permission=", AllowRealAccount,
         ". Start on a DEMO account; no profitability is guaranteed.");
   return INIT_SUCCEEDED;
}

void OnDeinit(const int reason)
{
   if(hFast != INVALID_HANDLE) IndicatorRelease(hFast);
   if(hSignal != INVALID_HANDLE) IndicatorRelease(hSignal);
   if(hTrend != INVALID_HANDLE) IndicatorRelease(hTrend);
   if(hLongTrend != INVALID_HANDLE) IndicatorRelease(hLongTrend);
   if(hRSI != INVALID_HANDLE) IndicatorRelease(hRSI);
   if(hATR != INVALID_HANDLE) IndicatorRelease(hATR);
   if(hMACD != INVALID_HANDLE) IndicatorRelease(hMACD);
   Comment("");
}

void OnTick()
{
   RefreshDailyBaseline();
   if(DailyLossLimitReached()) return;

   datetime barTime = iTime(_Symbol, _Period, 0);
   if(barTime <= 0 || barTime == lastBarTime) return;
   lastBarTime = barTime;
   EvaluateClosedBar();
}
