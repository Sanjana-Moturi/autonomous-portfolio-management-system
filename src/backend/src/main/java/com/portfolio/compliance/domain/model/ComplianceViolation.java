package com.portfolio.compliance.domain.model;

import java.util.Objects;

public record ComplianceViolation(
        String code,
        String message
) {

    public ComplianceViolation {
        Objects.requireNonNull(code, "Violation code is required");
        Objects.requireNonNull(message, "Violation message is required");

        code = code.trim();
        message = message.trim();

        if (code.isEmpty() || message.isEmpty()) {
            throw new IllegalArgumentException(
                    "Violation code and message must not be blank"
            );
        }
    }
}
