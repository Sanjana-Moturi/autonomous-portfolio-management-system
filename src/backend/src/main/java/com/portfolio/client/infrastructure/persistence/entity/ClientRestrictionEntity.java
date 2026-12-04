package com.portfolio.client.infrastructure.persistence.entity;

import com.portfolio.client.domain.model.RestrictionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "client_restrictions")
public class ClientRestrictionEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private ClientEntity client;

    @Enumerated(EnumType.STRING)
    @Column(name = "restriction_type", nullable = false, length = 20)
    private RestrictionType restrictionType;

    @Column(name = "restriction_value", nullable = false, length = 120)
    private String restrictionValue;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ClientRestrictionEntity() {
    }

    public ClientRestrictionEntity(
            UUID id,
            ClientEntity client,
            RestrictionType restrictionType,
            String restrictionValue
    ) {
        this.id = Objects.requireNonNull(id, "Restriction ID is required");
        this.client = Objects.requireNonNull(client, "Client is required");
        this.restrictionType = Objects.requireNonNull(
                restrictionType, "Restriction type is required");

        if (restrictionValue == null || restrictionValue.isBlank()) {
            throw new IllegalArgumentException("Restriction value must not be blank");
        }

        this.restrictionValue = restrictionValue.trim();
    }

    @jakarta.persistence.PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public ClientEntity getClient() {
        return client;
    }

    public RestrictionType getRestrictionType() {
        return restrictionType;
    }

    public String getRestrictionValue() {
        return restrictionValue;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}