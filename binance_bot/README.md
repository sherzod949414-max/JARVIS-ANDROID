# SIGNAL.AI — Binance USD-M Futures

This first backend milestone discovers **all currently trading USDT-margined perpetual contracts** from Binance `/fapi/v1/exchangeInfo`, filters out low-liquidity markets using 24h quote volume, downloads closed candles, and calculates EMA(9/21/50/200), RSI(14), MACD(12/26/9), and ATR(14).

## Safety boundary

- This milestone is **market scanner only**. It does not authenticate to a Binance account and cannot place, cancel, or modify orders.
- Do not put Binance API keys or secrets in the Android APK, source repository, chat, or logs.
- Real Futures execution is not enabled. Before adding it, the strategy needs historical testing, testnet validation, exchange precision/minimum-notional handling, position reconciliation, isolated risk limits, and a reliable always-on server.
- A signal's entry is a closed-candle reference price, not a guaranteed fill. Fees, funding, slippage, mark price, and liquidation risk are not modelled by this scanner.
- The signal threshold is a research starting point, not a proven profitable strategy.

## Run

Python 3.10+; standard library only.

```bash
python scanner.py
```

Optional environment variables:

- `INTERVAL`: default `15m` (Binance kline interval)
- `KLINE_LIMIT`: default `250`, range 100–500
- `MIN_QUOTE_VOLUME_USDT`: default `1000000`
- `MAX_WORKERS`: default `8`, range 1–12
- `SCAN_SECONDS`: default `60`, minimum 30
- `BINANCE_FAPI_URL`: defaults to production public market-data host

The scanner uses public market-data endpoints only: exchange information, 24-hour ticker statistics, and klines. It excludes the currently forming candle and emits reference-only signals.
