# MT5 Impulse Signal Only

This folder contains a MetaTrader 5 Expert Advisor source file that scans the chart symbol on M1, M5, M15, M30, H1, H4, D1, W1 and MN1.

## Important
- **Signal-only:** it does not place, modify, or close orders.
- Alerts include BUY/SELL, entry, SL, TP and an estimated lot size.
- Default risk estimate is 1% of equity (configurable); it is informational only.
- Daily loss guard is 5% of the equity recorded when the EA first starts on that broker-server day. It suppresses further signals after the threshold is reached.
- The EA must run in desktop MetaTrader 5. MT5 Android cannot run custom Expert Advisors. GitHub stores the source; it does not run the EA continuously.
- Push alerts require MetaQuotes ID configured in desktop MT5: Tools -> Options -> Notifications, then enable notifications in the EA inputs.
- Attach the EA to a chart for the symbol you want to scan. It scans all listed timeframes for that symbol.

## Install
1. Open MetaTrader 5 on a Windows computer.
2. Press F4 to open MetaEditor.
3. Copy `ImpulseSignalOnly.mq5` into `MQL5/Experts/`.
4. Compile it in MetaEditor (F7).
5. Attach it to the desired symbol chart and enable Algo Trading (needed for EAs to run, but this EA never sends orders).
6. Test on a demo account first.

## Strategy (initial configurable baseline)
- EMA 9 / EMA 21 trend direction
- Candle body at least 0.8 x ATR(14)
- RSI(14) confirmation (BUY >= 55, SELL <= 45)
- SL = 1.5 x ATR; TP = 2 x stop distance

This is an initial implementation, not a guarantee of profitable signals. Compile and demo-test before relying on alerts.
