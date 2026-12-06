package com.portfolio.agent.application.service.handler;

import com.portfolio.agent.application.service.AgentExecutionContext;
import com.portfolio.agent.application.service.AgentHandler;
import com.portfolio.agent.domain.model.AgentType;
import com.portfolio.compliance.application.service.InvariantVerifier;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Post-trade verification. Every trade is already evaluated by compliance inside
 * TradeSubmissionService; this agent independently re-checks persisted evidence for
 * the run and fails closed (throws) if any invariant is violated.
 * Returns the number of invariants verified.
 */
@Component
public class ComplianceSuitabilityAgentHandler implements AgentHandler {

    private final InvariantVerifier verifier;

    public ComplianceSuitabilityAgentHandler(InvariantVerifier verifier) {
        this.verifier = Objects.requireNonNull(verifier);
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.COMPLIANCE_SUITABILITY;
    }

    @Override
    public int execute(AgentExecutionContext context) {
        Objects.requireNonNull(context, "Agent context is required");

        Map<String, Long> violations = verifier.check(context.simulationRunId());
        String broken = violations.entrySet().stream()
                .filter(e -> e.getValue() > 0)
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining(", "));

        if (!broken.isEmpty()) {
            throw new IllegalStateException("Invariant violation: " + broken);
        }
        return violations.size();
    }
}