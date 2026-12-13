# 0004: Holdings live only on the phone

Date: 2026-12-13 · Status: accepted

## Context
The repo and its data are public. The owner's portfolio is private.

## Decision
Positions (ticker, exchange, type stock/ETF, quantity, average price, currency) are stored in Room on the phone and edited only in the app (manual entry or Saxo Invest import). The cloud data covers every ticker Tom mentions; the app matches it against the holdings locally. Only tickers are sent to Yahoo Finance, never quantities, prices paid or values. Nothing about the portfolio is logged, backed up (`allowBackup=false`) or committed.

## Consequences
No sync between devices; losing the phone means re-importing from Saxo. Test fixtures use made-up positions.
