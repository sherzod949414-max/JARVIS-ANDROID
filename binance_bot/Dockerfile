FROM python:3.12-slim
ENV PYTHONUNBUFFERED=1
WORKDIR /app
COPY binance_bot/scanner.py /app/scanner.py
COPY binance_bot/telegram_bot.py /app/telegram_bot.py
CMD ["python", "/app/telegram_bot.py"]
