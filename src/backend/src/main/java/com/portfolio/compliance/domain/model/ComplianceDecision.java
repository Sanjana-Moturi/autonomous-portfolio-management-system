package com.portfolio.compliance.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record ComplianceDecision(
        UUID id,
        UUID portfolioId,
        ComplianceStatus status,
        Instant evaluatedAt,
        List<ComplianceViolation> violations
) {

    public ComplianceDecision {
        Objects.requireNonNull(id, "Decision ID is required");
        Objects.requireNonNull(portfolioId, "Portfolio ID is required");
        Objects.requireNonNull(status, "Compliance status is required");
        Objects.requireNonNull(evaluatedAt, "Evaluation timestamp is required");
        Objects.requireNonNull(violations, "Violations are required");

        violations = List.copyOf(violations);

        if (violations.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException(
                    "Violations must not contain null entries"
            );
        }

        if (status == ComplianceStatus.APPROVED && !violations.isEmpty()) {
            throw new IllegalArgumentException(
                    "An approved decision cannot contain violations"
            );
        }

        if (status == ComplianceStatus.REJECTED && violations.isEmpty()) {
            throw new IllegalArgumentException(
                    "A rejected decision must contain at least one violation"
            );
        }
    }

    public boolean isApproved() {
        return status == ComplianceStatus.APPROVED;
    }
}
