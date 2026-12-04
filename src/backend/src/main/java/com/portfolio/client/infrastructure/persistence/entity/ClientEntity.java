package com.portfolio.client.infrastructure.persistence.entity;

import com.portfolio.client.domain.model.ClientStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import com.portfolio.client.domain.exception.ClientStatusTransitionException;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "clients")
public class ClientEntity {

    @Id
    private UUID id;

    @Column(name = "client_code", nullable = false, unique = true, length = 32)
    private String clientCode;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ClientStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected ClientEntity() {
    }

    public ClientEntity(UUID id, String clientCode, String displayName) {
        this.id = Objects.requireNonNull(id, "Client ID is required");
        this.clientCode = requireText(clientCode, "Client code");
        this.displayName = requireText(displayName, "Display name");
        this.status = ClientStatus.ACTIVE;
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        return value.trim();
    }

    public UUID getId() {
        return id;
    }

    public String getClientCode() {
        return clientCode;
    }

    public String getDisplayName() {
        return displayName;
    }

    public ClientStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }

    public void updateDisplayName(String displayName) {
        this.displayName = requireText(displayName, "Display name");
    }

    public void changeStatus(ClientStatus status) {
        Objects.requireNonNull(status, "Client status is required");

        if (this.status == status) {
            return;
        }

        if (this.status == ClientStatus.CLOSED) {
            throw new ClientStatusTransitionException(
                    "A closed client cannot change status");
        }

        this.status = status;
    }
}