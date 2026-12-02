# SIGNAL.AI MT5 Expert Advisors

This folder contains two separate MetaTrader 5 Expert Advisors:

- `ImpulseSignalOnly.mq5` — alert-only scanner; it never places trades.
- `SignalAI_AutoTrade_EA.mq5` — automatic execution prototype with risk controls.

## Auto-trading EA: important safety defaults

The automatic EA is deliberately **disabled by default**:

- `EnableAutoTrading = false` — no orders are sent until the user explicitly enables it in EA inputs.
- `AllowRealAccount = false` — real accounts are blocked by default. Start on an AMarkets demo account.
- Per-trade risk defaults to 0.5% of equity and is capped in code at 2%.
- Daily equity-loss guard defaults to 5% and blocks new entries after the threshold is reached.
- The EA does not average down, grid, martingale, or add to an existing position.
- At most 2 total open positions across all symbols for this EA magic number by default (`MaxTotalOpenPositions`).
- Maximum 5 entry deals per broker-server day across this EA magic number by default (`MaxEntriesPerDay`).
- The daily baseline is saved in terminal Global Variables so restarting MT5 during the same broker-server day does not reset it.
- A spread filter, broker stop-distance check, and broker-calculated position sizing are applied before an order is sent.

The daily loss guard blocks new entries; it does not guarantee a maximum realized loss. Gaps, slippage, commissions, swaps, rejected stops, connection loss, and broker execution can cause actual loss to differ from the estimate. No strategy or signal is guaranteed to be profitable.

## Strategy baseline

Signals are evaluated on a newly opened bar, using the last fully closed candle:

- EMA 9 / 21 / 50 / 200 trend alignment.
- RSI(14): BUY >= 55, SELL <= 45.
- MACD main/signal confirmation.
- Impulse candle body >= 1.1 x ATR(14).
- Optional breakout confirmation over the previous 10 closed candles (enabled by default).
- SL = 1.5 x ATR; TP = 2 x stop distance.

Each EA instance evaluates the symbol and timeframe of the chart it is attached to. Multiple charts share the same magic number and portfolio-wide open-position / daily-entry limits. Test carefully before attaching additional instances.

## Install on an AMarkets VPS (Windows MT5)

1. Log in to the AMarkets VPS using its supplied Windows Remote Desktop details.
2. Install/open the AMarkets MetaTrader 5 desktop terminal and log in to a **demo** account first.
3. In MT5 press F4 to open MetaEditor.
4. Copy `SignalAI_AutoTrade_EA.mq5` into `MQL5/Experts/`.
5. Open the file in MetaEditor and compile with F7. Review the compiler output; a successful compile must show 0 errors.
6. In MT5, open a demo chart for one instrument and timeframe, then attach SIGNAL.AI AutoTrade EA from Navigator -> Expert Advisors.
7. Keep `EnableAutoTrading=false` for the first check. Confirm the EA initializes and logs its status.
8. For demo forward testing only, set `EnableAutoTrading=true`, leave `AllowRealAccount=false`, enable the platform's Algo Trading permission, and monitor the Experts/Journal tabs.
9. Do not enable it on a real account until you have independently reviewed the source, tested in Strategy Tester and demo-forward-tested across different market conditions.

## Android app status

The current Android APK is a market scanner using Twelve Data; it is **not yet connected** to this MT5 EA or to an MT5/VPS control API. The app labels this limitation clearly. The EA runs inside desktop MT5 on the VPS. A separate authenticated, encrypted bridge/service is still required before an Android APK can safely display EA status or send remote start/stop/configuration commands. Never put MT5 passwords, broker credentials, or API secrets in the Android APK or a public GitHub repository.

## Existing signal-only EA

`ImpulseSignalOnly.mq5` remains available for alerts without order execution. MT5 Android cannot run custom Expert Advisors; an EA must run in desktop MT5 on a Windows computer or VPS.
