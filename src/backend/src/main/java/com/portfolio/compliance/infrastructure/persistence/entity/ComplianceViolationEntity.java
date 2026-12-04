package com.portfolio.compliance.infrastructure.persistence.entity;

import com.portfolio.compliance.domain.model.ComplianceViolation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "compliance_violations")
public class ComplianceViolationEntity {

    @Id
    private UUID id;

    @Column(name = "decision_id", nullable = false)
    private UUID decisionId;

    @Column(name = "code", nullable = false, length = 80)
    private String code;

    @Column(name = "message", nullable = false, length = 500)
    private String message;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ComplianceViolationEntity() {
    }

    public ComplianceViolationEntity(
            UUID id,
            UUID decisionId,
            String code,
            String message
    ) {
        this.id = Objects.requireNonNull(id, "Violation ID is required");
        this.decisionId = Objects.requireNonNull(decisionId, "Decision ID is required");
        this.code = Objects.requireNonNull(code, "Violation code is required");
        this.message = Objects.requireNonNull(message, "Violation message is required");

        if (code.isBlank() || code.length() > 80) {
            throw new IllegalArgumentException(
                    "Violation code must contain between 1 and 80 characters"
            );
        }

        if (message.isBlank() || message.length() > 500) {
            throw new IllegalArgumentException(
                    "Violation message must contain between 1 and 500 characters"
            );
        }
    }

    public static ComplianceViolationEntity fromDomain(
            UUID decisionId,
            ComplianceViolation violation
    ) {
        Objects.requireNonNull(violation, "Compliance violation is required");

        return new ComplianceViolationEntity(
                UUID.randomUUID(),
                decisionId,
                violation.code(),
                violation.message()
        );
    }

    public ComplianceViolation toDomain() {
        return new ComplianceViolation(code, message);
    }

    public UUID getId() {
        return id;
    }

    public UUID getDecisionId() {
        return decisionId;
    }

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}