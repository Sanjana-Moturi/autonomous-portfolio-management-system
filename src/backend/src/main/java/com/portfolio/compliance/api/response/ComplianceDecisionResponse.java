package com.portfolio.compliance.api.response;

import com.portfolio.compliance.domain.model.ComplianceDecision;
import com.portfolio.compliance.domain.model.ComplianceStatus;
import com.portfolio.compliance.domain.model.TradeSide;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ComplianceDecisionResponse(
        UUID id,
        UUID portfolioId,
        ComplianceStatus status,
        Instant evaluatedAt,
        UUID clientId,
        UUID instrumentId,
        TradeSide tradeSide,
        BigDecimal quantity,
        BigDecimal proposedPrice,
        List<ComplianceViolationResponse> violations
) {

    public ComplianceDecisionResponse {
        violations = List.copyOf(violations);
    }

    public static ComplianceDecisionResponse from(
            ComplianceDecision decision,
            UUID clientId,
            UUID instrumentId,
            TradeSide tradeSide,
            BigDecimal quantity,
            BigDecimal proposedPrice
    ) {
        return new ComplianceDecisionResponse(
                decision.id(),
                decision.portfolioId(),
                decision.status(),
                decision.evaluatedAt(),
                clientId,
                instrumentId,
                tradeSide,
                quantity,
                proposedPrice,
                decision.violations()
                        .stream()
                        .map(ComplianceViolationResponse::from)
                        .toList()
        );
    }

    public record ComplianceViolationResponse(
            String code,
            String message
    ) {

        public static ComplianceViolationResponse from(
                com.portfolio.compliance.domain.model.ComplianceViolation violation
        ) {
            return new ComplianceViolationResponse(
                    violation.code(),
                    violation.message()
            );
        }
    }
}