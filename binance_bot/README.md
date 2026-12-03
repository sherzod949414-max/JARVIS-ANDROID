# SIGNAL.AI — Binance USD-M Futures Telegram scanner

Telegram bot + public-data market scanner. It discovers liquid, trading USDT-margined perpetual contracts and evaluates closed candles using EMA(9/21/50/200), RSI(14), MACD(12/26/9), and ATR(14).

## Telegram commands

- `/start` — subscribe and start periodic signal monitoring
- `/scan` — request an immediate scan
- `/status` — show scanner status
- `/stop` — unsubscribe and stop scanning when there are no subscribers
- `/help` — show commands

The bot sends newly detected LONG/SHORT reference signals, including entry reference, stop reference, TP1, TP2, RSI, and timeframe. It suppresses duplicate alerts for the same symbol, direction, and candle.

## Deploy as an always-on worker

1. Create a Telegram bot with the official **@BotFather** in Telegram and copy its bot token. Keep the token private.
2. Push this repository to GitHub (the code is already in this repository).
3. In Render, create a new Blueprint and select this repository. The root `render.yaml` defines a background worker.
4. When Render asks for `TELEGRAM_BOT_TOKEN`, enter the token privately in Render's environment settings. Never commit it to GitHub or send it in chat.
5. Deploy the worker. Open your bot in Telegram and send `/start`.

The worker needs an always-on background service. A phone alone cannot keep a reliable 24/7 polling process alive. The Render Blueprint uses the paid Starter worker plan; hosting charges are set by Render and are not included.

## Run locally

Python 3.10+; standard library only.

```bash
export TELEGRAM_BOT_TOKEN="your-token"
python telegram_bot.py
```

## Safety boundary

- This version is **signals only**. It does not log in to Binance and does not place, modify, or cancel orders.
- Do not put Binance API keys or secrets in the APK, Telegram bot, source repository, chat, or logs.
- Entry, SL, and TP are calculated reference levels, not guaranteed fills. Fees, funding, slippage, mark price, and liquidation risk are not modelled.
- The indicator threshold is experimental and is not a proven profitable strategy. Backtest and paper-trade before relying on signals.
- Subscribers are held in memory. After a worker restart, send `/start` again to subscribe.
- Scanner configuration: `INTERVAL` (default 15m), `KLINE_LIMIT` (250), `MIN_QUOTE_VOLUME_USDT` (1,000,000), `MAX_WORKERS` (8), `SCAN_SECONDS` (60; minimum 30).
