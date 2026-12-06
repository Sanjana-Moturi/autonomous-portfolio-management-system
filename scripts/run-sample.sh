#!/usr/bin/env bash
set -euo pipefail
DAYS="${DAYS:-30}"; SEED="${SEED:-42}"; START="${START_DATE:-2026-01-01}"
PSQL="docker compose exec -T database psql -U portfolio_app -d portfolio -tAc"

docker compose down -v
docker compose up --build -d

for i in $(seq 1 90); do
  curl -fsS http://localhost:8080/actuator/health 2>/dev/null | grep -q '"UP"' && break
  sleep 2
done
n=0
for i in $(seq 1 60); do
  n=$($PSQL "select count(*) from portfolios" 2>/dev/null | tr -d '[:space:]' || echo 0)
  [ "${n:-0}" -ge 50 ] && break
  sleep 2
done
[ "${n:-0}" -ge 50 ] || { echo "Seed data not ready"; exit 1; }

curl -fsS -u user:password -H 'Content-Type: application/json' \
  -d "{\"startDate\":\"$START\",\"totalDays\":$DAYS,\"randomSeed\":$SEED}" \
  http://localhost:8080/api/v1/simulations
echo
echo "--- orders by side/status ---"
$PSQL "select trade_side||' '||status||': '||count(*) from trade_orders group by trade_side,status order by 1"
echo "--- min portfolio cash ---"
$PSQL "select min(cash_balance) from portfolios"