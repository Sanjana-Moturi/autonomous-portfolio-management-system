-- Post-run invariant verification. Usage: tests/run-invariants.sh (psql variable :initial_cash)
WITH checks AS (
  SELECT 'executed_order_without_approved_decision' AS check_name, count(*) AS violations
  FROM trade_orders o LEFT JOIN compliance_decisions d ON d.id = o.compliance_decision_id
  WHERE o.status = 'EXECUTED' AND (d.id IS NULL OR d.status <> 'APPROVED')
  UNION ALL
  SELECT 'non_positive_holdings', count(*) FROM portfolio_holdings WHERE quantity <= 0
  UNION ALL
  SELECT 'negative_cash_balance', count(*) FROM portfolios WHERE cash_balance < 0
  UNION ALL
  SELECT 'holdings_not_matching_replayed_orders', count(*) FROM (
    SELECT h.quantity hq,
           coalesce(sum(CASE WHEN o.trade_side = 'BUY' THEN o.quantity ELSE -o.quantity END), 0) oq
    FROM portfolio_holdings h
    LEFT JOIN trade_orders o ON o.portfolio_id = h.portfolio_id
         AND o.instrument_id = h.instrument_id AND o.status = 'EXECUTED'
    GROUP BY h.portfolio_id, h.instrument_id, h.quantity) x
  WHERE hq <> oq
  UNION ALL
  SELECT 'quote_after_execution_or_unscoped', count(*)
  FROM trade_executions e JOIN market_quotes q ON q.id = e.quote_id
  WHERE q.observed_at > e.executed_at OR q.simulation_run_id IS NULL
  UNION ALL
  SELECT 'duplicate_executions', count(*) FROM (
    SELECT order_id FROM trade_executions GROUP BY 1 HAVING count(*) > 1) d
  UNION ALL
  SELECT 'client_restriction_violations', count(*) FROM portfolio_holdings h
    JOIN portfolios p ON p.id = h.portfolio_id
    JOIN financial_instruments fi ON fi.id = h.instrument_id
    JOIN client_restrictions r ON r.client_id = p.client_id
     AND ((r.restriction_type = 'INSTRUMENT' AND r.restriction_value = fi.instrument_code)
       OR (r.restriction_type = 'ISSUER'     AND r.restriction_value = fi.issuer_code)
       OR (r.restriction_type = 'SECTOR'     AND r.restriction_value = fi.sector))
  UNION ALL
  SELECT 'cash_reconciliation_mismatch',
    (abs((SELECT sum(cash_balance) FROM portfolios)
       - (:initial_cash
          + (SELECT coalesce(sum(amount), 0) FROM coupon_payments)
          + (SELECT coalesce(sum(cash_movement), 0) FROM trade_executions))) > 0.0001)::int
)
SELECT check_name, violations, CASE WHEN violations = 0 THEN 'PASS' ELSE 'FAIL' END AS status
FROM checks;