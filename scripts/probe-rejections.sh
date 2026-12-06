#!/usr/bin/env bash
# Sends deliberately unsuitable trades to the running API and shows the outcome.
# Prerequisite: the app is up and seeded (run scripts/run-sample.sh first).
set -uo pipefail
BASE=http://localhost:8080/api/v1
AUTH="user:password"
PSQL="docker compose exec -T database psql -U portfolio_app -d portfolio -tAc"
q() { $PSQL "$1" | tr -d '\r' | head -n 1; }

NOW=$(date -u -d '1 minute ago' +%Y-%m-%dT%H:%M:%SZ 2>/dev/null || date -u -v-1M +%Y-%m-%dT%H:%M:%SZ)

echo "--- posting ordinary quotes observed at $NOW"
for code in $($PSQL "select instrument_code from financial_instruments order by 1" | tr -d '\r'); do
  curl -s -o /dev/null -w "$code: HTTP %{http_code}\n" -u "$AUTH" -H 'Content-Type: application/json' \
    -d "{\"instrumentCode\":\"$code\",\"observedAt\":\"$NOW\",\"cleanPrice\":100,\"accruedInterest\":0.5,\"bidPrice\":99.9,\"askPrice\":100.1,\"yieldToMaturity\":8.0,\"source\":\"PROBE\"}" \
    "$BASE/market/quotes"
done

state() { q "select coalesce(sum(cash_balance),0)||' | holdings rows='||(select count(*) from portfolio_holdings)||' | units='||(select coalesce(sum(quantity),0) from portfolio_holdings) from portfolios"; }
inst() { q "select id from financial_instruments where instrument_code='$1'"; }
pf_with() { q "select p.id from portfolios p join client_restrictions r on r.client_id=p.client_id where r.restriction_type='$1' and r.restriction_value='$2' limit 1"; }
pf_any() { q "select id from portfolios order by id limit 1"; }

probe() { # label portfolio instrument side qty limit
  local key="probe-$(date +%s)-$RANDOM$RANDOM"
  local body
  body=$(printf '{"portfolioId":"%s","instrumentId":"%s","side":"%s","quantity":%s,"limitPrice":%s}' "$2" "$3" "$4" "$5" "$6")
  echo "== $1"
  curl -s -u "$AUTH" -H 'Content-Type: application/json' -H "Idempotency-Key: $key" -d "$body" "$BASE/trades" | head -c 700
  echo
}

BEFORE=$(state)
echo "--- state before: $BEFORE"

probe "INSTRUMENT restriction (SIM-BOND-011)" "$(pf_with INSTRUMENT SIM-BOND-011)" "$(inst SIM-BOND-011)" BUY 1 200
probe "SECTOR restriction (ENERGY via SIM-BOND-004)" "$(pf_with SECTOR ENERGY)" "$(inst SIM-BOND-004)" BUY 1 200
probe "ISSUER restriction (ISSUER-I via SIM-BOND-009)" "$(pf_with ISSUER ISSUER-I)" "$(inst SIM-BOND-009)" BUY 1 200
probe "Oversized BUY (insufficient cash)" "$(pf_any)" "$(inst SIM-BOND-002)" BUY 1000000 200
probe "Oversell (more than held)" "$(pf_any)" "$(inst SIM-BOND-002)" SELL 1000000 1

AFTER=$(state)
echo "--- state after:  $AFTER"
[ "$BEFORE" = "$AFTER" ] && echo "RESULT: cash and holdings UNCHANGED" || echo "RESULT: STATE CHANGED"