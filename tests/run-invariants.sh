#!/usr/bin/env bash
# Verifies core invariants against the database of the most recent completed run.
# INITIAL_CASH = total seeded cash across the 50 portfolios (seed data constant).
set -euo pipefail
cd "$(dirname "$0")/.."
INITIAL_CASH="${INITIAL_CASH:-37050000}"
out=$(docker compose exec -T database psql -U portfolio_app -d portfolio \
  -v ON_ERROR_STOP=1 -v initial_cash="$INITIAL_CASH" -f - < tests/invariants.sql)
echo "$out"
if echo "$out" | grep -q "FAIL"; then echo "INVARIANT CHECK FAILED"; exit 1; fi
echo "ALL INVARIANTS PASS"