#!/usr/bin/env python3
"""SIGNAL.AI Binance USD-M Futures market scanner.

Public market-data only. This module DOES NOT place orders or access account keys.
It discovers all TRADING USDT-margined perpetual contracts and emits closed-candle
EMA/RSI/MACD/ATR signals. Execution is intentionally kept out until the strategy
has been tested and exchange filters/risk controls are validated.
"""
from __future__ import annotations

import json
import math
import os
import time
from concurrent.futures import ThreadPoolExecutor, as_completed
from dataclasses import asdict, dataclass
from datetime import datetime, timezone
from typing import Iterable
from urllib.parse import urlencode
from urllib.request import Request, urlopen

BASE_URL = os.getenv("BINANCE_FAPI_URL", "https://fapi.binance.com")
INTERVAL = os.getenv("INTERVAL", "15m")
KLINE_LIMIT = min(max(int(os.getenv("KLINE_LIMIT", "250")), 100), 500)
MAX_WORKERS = min(max(int(os.getenv("MAX_WORKERS", "8")), 1), 12)
MIN_QUOTE_VOLUME = float(os.getenv("MIN_QUOTE_VOLUME_USDT", "1000000"))
SCAN_SECONDS = max(int(os.getenv("SCAN_SECONDS", "60")), 30)


@dataclass
class Signal:
    symbol: str
    side: str
    interval: str
    entry_reference: float
    stop_loss_reference: float
    take_profit_1: float
    take_profit_2: float
    atr: float
    rsi: float
    ema_fast: float
    ema_slow: float
    macd_histogram: float
    score: int
    candle_close_time: str
    note: str = "REFERENCE SIGNAL ONLY — no order was sent"


def api_get(path: str, params: dict | None = None):
    url = BASE_URL + path
    if params:
        url += "?" + urlencode(params)
    req = Request(url, headers={"User-Agent": "SIGNAL.AI/1.0"})
    with urlopen(req, timeout=12) as response:
        return json.loads(response.read().decode("utf-8"))


def ema(values: list[float], period: int) -> list[float]:
    alpha = 2.0 / (period + 1)
    out = [values[0]]
    for value in values[1:]:
        out.append(alpha * value + (1 - alpha) * out[-1])
    return out


def rsi(values: list[float], period: int = 14) -> float:
    gains, losses = [], []
    for a, b in zip(values[-period-1:-1], values[-period:]):
        delta = b - a
        gains.append(max(delta, 0.0))
        losses.append(max(-delta, 0.0))
    avg_gain = sum(gains) / period
    avg_loss = sum(losses) / period
    if avg_loss == 0:
        return 100.0
    rs = avg_gain / avg_loss
    return 100 - (100 / (1 + rs))


def analyze(symbol: str, interval: str = INTERVAL) -> Signal | None:
    raw = api_get("/fapi/v1/klines", {
        "symbol": symbol, "interval": interval, "limit": KLINE_LIMIT
    })
    if len(raw) < 210:
        return None
    # Ignore the currently-forming candle; decisions use closed candles only.
    bars = raw[:-1]
    closes = [float(x[4]) for x in bars]
    highs = [float(x[2]) for x in bars]
    lows = [float(x[3]) for x in bars]
    e9, e21, e50, e200 = (ema(closes, n) for n in (9, 21, 50, 200))
    e12, e26 = ema(closes, 12), ema(closes, 26)
    macd_line = [a - b for a, b in zip(e12, e26)]
    signal_line = ema(macd_line, 9)
    hist = macd_line[-1] - signal_line[-1]
    tr = []
    for i in range(1, len(bars)):
        tr.append(max(highs[i] - lows[i],
                      abs(highs[i] - closes[i-1]),
                      abs(lows[i] - closes[i-1])))
    atr = sum(tr[-14:]) / 14
    price = closes[-1]
    rv = rsi(closes)
    long_score = sum((e9[-1] > e21[-1], e21[-1] > e50[-1],
                      e50[-1] > e200[-1], rv >= 52, hist > 0,
                      price > e9[-1]))
    short_score = sum((e9[-1] < e21[-1], e21[-1] < e50[-1],
                       e50[-1] < e200[-1], rv <= 48, hist < 0,
                       price < e9[-1]))
    if long_score >= 5 and long_score > short_score:
        side, stop = "LONG", price - 1.5 * atr
    elif short_score >= 5 and short_score > long_score:
        side, stop = "SHORT", price + 1.5 * atr
    else:
        return None
    risk = abs(price - stop)
    if risk <= 0 or not math.isfinite(risk):
        return None
    direction = 1 if side == "LONG" else -1
    return Signal(
        symbol=symbol, side=side, interval=interval,
        entry_reference=price, stop_loss_reference=stop,
        take_profit_1=price + direction * risk * 1.5,
        take_profit_2=price + direction * risk * 2.0,
        atr=atr, rsi=rv, ema_fast=e9[-1], ema_slow=e21[-1],
        macd_histogram=hist, score=max(long_score, short_score),
        candle_close_time=datetime.fromtimestamp(
            bars[-1][6] / 1000, tz=timezone.utc
        ).isoformat()
    )


def active_symbols() -> list[str]:
    info = api_get("/fapi/v1/exchangeInfo")
    tickers = api_get("/fapi/v1/ticker/24hr")
    volumes = {x["symbol"]: float(x.get("quoteVolume", 0)) for x in tickers}
    symbols = []
    for item in info["symbols"]:
        if (item.get("status") == "TRADING"
                and item.get("contractType") == "PERPETUAL"
                and item.get("quoteAsset") == "USDT"
                and item.get("symbol", "").endswith("USDT")
                and volumes.get(item["symbol"], 0) >= MIN_QUOTE_VOLUME):
            symbols.append(item["symbol"])
    return sorted(symbols)


def scan_once(interval: str = INTERVAL) -> list[Signal]:
    symbols = active_symbols()
    found: list[Signal] = []
    with ThreadPoolExecutor(max_workers=MAX_WORKERS) as pool:
        jobs = {pool.submit(analyze, s, interval): s for s in symbols}
        for job in as_completed(jobs):
            try:
                signal = job.result()
                if signal:
                    found.append(signal)
            except Exception as exc:
                print(f"skip {jobs[job]}: {exc}")
    found.sort(key=lambda x: x.score, reverse=True)
    return found


def main():
    print("SIGNAL.AI — Binance USD-M Futures scanner (public data only)")
    print(f"interval={INTERVAL} | minimum 24h quote volume={MIN_QUOTE_VOLUME:,.0f} USDT")
    while True:
        started = time.time()
        try:
            symbols = active_symbols()
            signals = scan_once()
            print(json.dumps({
                "time": datetime.now(timezone.utc).isoformat(),
                "eligible_symbols": len(symbols),
                "signals": [asdict(x) for x in signals]
            }, ensure_ascii=False))
        except Exception as exc:
            print(json.dumps({"error": str(exc), "time": datetime.now(timezone.utc).isoformat()}))
        time.sleep(max(5, SCAN_SECONDS - (time.time() - started)))


if __name__ == "__main__":
    main()
