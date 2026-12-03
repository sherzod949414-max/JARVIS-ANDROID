#!/usr/bin/env python3
"""Telegram interface for the SIGNAL.AI public-data Binance Futures scanner.

No Binance account credentials are used. This bot sends reference signals only;
it cannot place, modify, or cancel orders.
"""
from __future__ import annotations

import html
import json
import logging
import os
import threading
import time
from urllib.parse import urlencode
from urllib.request import Request, urlopen

from scanner import SCAN_SECONDS, Signal, scan_once

TOKEN = os.environ["TELEGRAM_BOT_TOKEN"].strip()
API = f"https://api.telegram.org/bot{TOKEN}/"
logging.basicConfig(
    level=os.getenv("LOG_LEVEL", "INFO"),
    format="%(asctime)s %(levelname)s %(message)s",
)
log = logging.getLogger("signal-ai-telegram")

subscribers: set[int] = set()
sent_signals: set[tuple[str, str, str]] = set()
state_lock = threading.Lock()
scan_active = threading.Event()
scan_busy = threading.Event()


def telegram(method: str, payload: dict, timeout: int = 40):
    body = json.dumps(payload).encode("utf-8")
    req = Request(
        API + method,
        data=body,
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    with urlopen(req, timeout=timeout) as response:
        result = json.loads(response.read().decode("utf-8"))
    if not result.get("ok"):
        raise RuntimeError(f"Telegram API error: {result}")
    return result["result"]


def send(chat_id: int, text: str):
    try:
        telegram("sendMessage", {
            "chat_id": chat_id,
            "text": text,
            "parse_mode": "HTML",
            "disable_web_page_preview": True,
        }, timeout=15)
    except Exception:
        log.exception("Could not send Telegram message to chat %s", chat_id)


def broadcast(text: str):
    with state_lock:
        targets = list(subscribers)
    for chat_id in targets:
        send(chat_id, text)


def fmt(value: float) -> str:
    return f"{value:.8g}"


def format_signal(signal: Signal) -> str:
    side = "🟢 LONG" if signal.side == "LONG" else "🔴 SHORT"
    return (
        f"<b>{html.escape(signal.symbol)} — {side}</b>\n"
        f"Timeframe: <b>{html.escape(signal.interval)}</b> | "
        f"Score: <b>{signal.score}/6</b>\n"
        f"Entry ref: <code>{fmt(signal.entry_reference)}</code>\n"
        f"Stop ref: <code>{fmt(signal.stop_loss_reference)}</code>\n"
        f"TP1 ref: <code>{fmt(signal.take_profit_1)}</code>\n"
        f"TP2 ref: <code>{fmt(signal.take_profit_2)}</code>\n"
        f"RSI: {signal.rsi:.1f}\n"
        f"<i>Closed-candle reference only; no order was sent.</i>"
    )


def run_scan(announce_empty: bool = True, interval: str | None = None):
    if scan_busy.is_set():
        return
    scan_busy.set()
    try:
        log.info("Starting market scan")
        scan_interval = interval or os.getenv("INTERVAL", "15m")
        results = scan_once(scan_interval)
        fresh: list[Signal] = []
        for signal in results:
            key = (signal.symbol, signal.side, signal.candle_close_time)
            if key not in sent_signals:
                sent_signals.add(key)
                fresh.append(signal)
        # Bound in-memory deduplication during long-running sessions.
        if len(sent_signals) > 12000:
            sent_signals.clear()
        if fresh:
            broadcast(
                f"📡 <b>SIGNAL.AI — yangi signal: {len(fresh)} ta</b>\n"
                f"Bozor: Binance USD-M Futures | {html.escape(fresh[0].interval)}\n"
                f"⚠️ Signal — order emas. Avval mustaqil tekshiring."
            )
            for signal in fresh[:15]:
                broadcast(format_signal(signal))
        elif announce_empty:
            broadcast("Hozircha yangi signal yo‘q. Keyingi skanerlash davom etadi.")
        log.info("Scan complete: %s new signals", len(fresh))
    except Exception:
        log.exception("Market scan failed")
        broadcast("Skanerlashda xatolik yuz berdi. Birozdan keyin qayta urinaman.")
    finally:
        scan_busy.clear()


def scan_loop():
    while True:
        if scan_active.is_set():
            run_scan(announce_empty=False)
        time.sleep(max(30, SCAN_SECONDS))


def handle_message(message: dict):
    chat = message.get("chat", {})
    chat_id = chat.get("id")
    text = (message.get("text") or "").strip()
    if not chat_id or not text.startswith("/"):
        return

    command = text.split()[0].split("@")[0].lower()
    if command in ("/start", "/help"):
        with state_lock:
            subscribers.add(int(chat_id))
        scan_active.set()
        send(int(chat_id),
             "🤖 <b>SIGNAL.AI ishga tushdi.</b>\n"
             "Binance USD-M Futures bozorini kuzataman va yangi signallarni yuboraman.\n\n"
             "/scan — hozir 15m skanerlash\n"
             "/daily — 1D kunlik skanerlash\n"
             "/status — bot holati\n"
             "/stop — signal yuborishni to‘xtatish\n"
             "/help — buyruqlar\n\n"
             "⚠️ Bu signal kuzatuvchisi, avtomatik savdo bot emas. "
             "Entry/SL/TP qiymatlari kafolatlangan narx emas.")
    elif command == "/scan":
        with state_lock:
            subscribers.add(int(chat_id))
        scan_active.set()
        send(int(chat_id), "🔎 Skanerlash boshlandi. Natijani shu yerga yuboraman.")
        threading.Thread(target=run_scan, kwargs={"announce_empty": True}, daemon=True).start()
    elif command == "/daily":
        with state_lock:
            subscribers.add(int(chat_id))
        scan_active.set()
        send(int(chat_id), "📅 Binance Futures 1D kunlik skanerlash boshlandi.")
        threading.Thread(
            target=run_scan,
            kwargs={"announce_empty": True, "interval": "1d"},
            daemon=True,
        ).start()
    elif command == "/status":
        status = "ishlayapti" if scan_active.is_set() else "to‘xtatilgan"
        busy = "Skanerlash ketmoqda." if scan_busy.is_set() else "Hozir skanerlash yo‘q."
        send(int(chat_id),
             f"📊 Holat: <b>{status}</b>\n{busy}\n"
             f"Obunachilar: {len(subscribers)}\n"
             f"Interval: {html.escape(os.getenv('INTERVAL', '15m'))}\n"
             "Manba: Binance public market data.")
    elif command == "/stop":
        with state_lock:
            subscribers.discard(int(chat_id))
            remaining = len(subscribers)
        if remaining == 0:
            scan_active.clear()
        send(int(chat_id), "⏸ Signal yuborish to‘xtatildi. Qayta boshlash uchun /start yozing.")
    else:
        send(int(chat_id), "Buyruq topilmadi. /help yozing.")


def main():
    log.info("SIGNAL.AI Telegram bot starting")
    threading.Thread(target=scan_loop, daemon=True).start()
    offset = None
    while True:
        try:
            payload = {"timeout": 30, "allowed_updates": ["message"]}
            if offset is not None:
                payload["offset"] = offset
            updates = telegram("getUpdates", payload, timeout=40)
            for update in updates:
                offset = update["update_id"] + 1
                message = update.get("message")
                if message:
                    handle_message(message)
        except KeyboardInterrupt:
            break
        except Exception:
            log.exception("Telegram polling error; retrying")
            time.sleep(5)


if __name__ == "__main__":
    main()
