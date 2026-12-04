package com.portfolio.compliance.application.service;

import com.portfolio.compliance.domain.model.ComplianceDecision;
import com.portfolio.compliance.domain.model.ComplianceStatus;
import com.portfolio.compliance.domain.model.ComplianceViolation;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ComplianceDecisionFactory {

    private ComplianceDecisionFactory() {
    }

    public static ComplianceDecision create(
            UUID portfolioId,
            List<ComplianceViolation> violations,
            Instant evaluatedAt
    ) {
        ComplianceStatus status = violations.isEmpty()
                ? ComplianceStatus.APPROVED
                : ComplianceStatus.REJECTED;

        return new ComplianceDecision(
                UUID.randomUUID(),
                portfolioId,
                status,
                evaluatedAt,
                violations
        );
    }
}
