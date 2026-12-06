package com.portfolio.compliance.application.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Post-trade invariant checks scoped to one simulation run. Each check returns the
 * number of violations; all must be zero. Executions are attributed to a run through
 * the quote they used.
 */
@Service
public class InvariantVerifier {

    static final String EXECUTED_WITHOUT_APPROVAL =
            "SELECT count(*) FROM trade_executions e "
                    + "JOIN market_quotes q ON q.id = e.quote_id "
                    + "JOIN trade_orders o ON o.id = e.order_id "
                    + "LEFT JOIN compliance_decisions d ON d.id = o.compliance_decision_id "
                    + "WHERE q.simulation_run_id = ? "
                    + "AND (o.status <> 'EXECUTED' OR d.id IS NULL OR d.status <> 'APPROVED')";

    static final String QUOTE_FROM_OTHER_RUN_OR_FUTURE =
            "SELECT count(*) FROM trade_executions e "
                    + "JOIN market_quotes q ON q.id = e.quote_id "
                    + "JOIN trade_orders o ON o.id = e.order_id "
                    + "JOIN compliance_decisions d ON d.id = o.compliance_decision_id "
                    + "WHERE d.evaluated_at = e.executed_at "
                    + "AND q.simulation_run_id = ? AND q.observed_at > e.executed_at";

    static final String NEGATIVE_CASH =
            "SELECT count(*) FROM portfolios WHERE cash_balance < 0";

    static final String DUPLICATE_EXECUTIONS =
            "SELECT count(*) FROM (SELECT o.portfolio_id, o.instrument_id, o.trade_side, "
                    + "e.executed_at::date AS d FROM trade_executions e "
                    + "JOIN trade_orders o ON o.id = e.order_id "
                    + "JOIN market_quotes q ON q.id = e.quote_id "
                    + "WHERE q.simulation_run_id = ? "
                    + "GROUP BY 1, 2, 3, 4 HAVING count(*) > 1) x";

    private final JdbcTemplate jdbc;

    public InvariantVerifier(JdbcTemplate jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    /** @return violation counts by invariant name. */
    public Map<String, Long> check(UUID runId) {
        Objects.requireNonNull(runId, "Run ID is required");
        Map<String, Long> result = new LinkedHashMap<>();
        result.put("EXECUTED_WITHOUT_APPROVAL", count(EXECUTED_WITHOUT_APPROVAL, runId));
        result.put("QUOTE_AFTER_EXECUTION", count(QUOTE_FROM_OTHER_RUN_OR_FUTURE, runId));
        result.put("NEGATIVE_CASH", count(NEGATIVE_CASH));
        result.put("DUPLICATE_EXECUTIONS", count(DUPLICATE_EXECUTIONS, runId));
        return result;
    }

    private long count(String sql, Object... args) {
        Long value = jdbc.queryForObject(sql, Long.class, args);
        return value == null ? 0 : value;
    }
}