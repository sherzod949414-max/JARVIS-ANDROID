# SIGNAL.AI — Bookmap Order-Flow Bridge (implementation contract)

Status: interface specification only. No live Bookmap connection is implemented or tested yet.

## What Bookmap can provide

Bookmap officially exposes:
- L1 / Add-ons API for real-time add-ons, indicators and strategies.
- L0 / Connect API for custom market-data and trading adapters.
- A Python API for simplified L1 add-ons.
- WebSockets and JNI are listed as possible inter-process communication methods.

Official documentation: https://bookmap.com/knowledgebase/docs/API

## Required architecture

Bookmap feed/add-on -> SIGNAL.AI bridge -> normalized order-flow snapshot -> MT5 EA filter.

The bridge must run on a supported desktop environment where Bookmap is running. MT5 Android cannot host this bridge or execute an EA. A later Windows terminal/VPS deployment is needed for unattended execution.

## Normalized snapshot format

One UTF-8 JSON line per update. The bridge must emit only values it actually receives from the connected data provider.

```json
{
  "schema": "signalai.bookmap.v1",
  "timestamp_utc_ms": 0,
  "provider": "provider-name",
  "symbol": "provider-native-symbol",
  "sequence": 0,
  "data_quality": "LIVE",
  "depth_available": true,
  "best_bid": 0.0,
  "best_ask": 0.0,
  "bid_liquidity_near_price": 0.0,
  "ask_liquidity_near_price": 0.0,
  "bid_pull_add_delta": 0.0,
  "ask_pull_add_delta": 0.0,
  "aggressor_buy_volume": 0.0,
  "aggressor_sell_volume": 0.0,
  "delta": 0.0,
  "absorption_bid": false,
  "absorption_ask": false,
  "iceberg_detected": false
}
```

The zeroes above are schema placeholders, not market data or trading thresholds.

## SIGNAL.AI decision rules (to implement and test)

1. Reject stale snapshots, duplicate sequence numbers, symbol mismatches, missing depth, non-live/replay data, and invalid/crossed bid-ask quotes.
2. Do not interpret a large displayed limit order as guaranteed support/resistance; liquidity can be pulled.
3. Treat absorption and iceberg flags as provider/add-on-derived hints, not certainty.
4. Require independent price/volatility confirmation from the MT5 strategy before allowing an entry.
5. Bookmap confirmation may veto an MT5 entry; it must not force a trade by itself.
6. If the bridge disconnects or data becomes stale, fail closed: block new entries and leave existing broker-side SL/TP intact.
7. Never increase lot size because of an order-flow signal.
8. Log each decision with timestamp, symbol, data quality, reason and snapshot sequence.

## Instrument and data compatibility

"All markets" means only instruments for which the selected Bookmap provider supplies compatible depth/order-flow data AND the MT5 broker offers a matching tradable symbol. A Bookmap futures symbol and an AMarkets CFD symbol are not automatically the same instrument. A verified symbol/contract mapping is mandatory; do not merge their order books as if they were identical.

Bookmap's own documentation notes that depth availability depends on the provider/instrument and that some order-flow features require depth or MBO data:
- https://bookmap.com/knowledgebase/docs/Addons-Liquidity-Marker
- https://bookmap.com/knowledgebase/docs/API

## Acceptance tests before enabling trades

- Feed disconnect -> no new entries.
- Stale timestamp -> no new entries.
- Symbol mismatch -> no new entries.
- Missing depth -> no new entries.
- Repeated/out-of-order sequence -> no new entries.
- Large liquidity pulled -> no automatic reversal assumption.
- Bookmap agrees but MT5 setup absent -> no trade.
- MT5 setup agrees but Bookmap feed unavailable -> no trade when Bookmap filter is configured as required.
- Demo forward test and logs reviewed before any live use.

## Current limitations

This document is a build contract, not a working connector. It does not claim Bookmap is connected to AMarkets, that AMarkets exposes a compatible depth feed, or that any strategy is profitable. The connector, symbol mapping, and MT5-side reader still need implementation and platform testing.
