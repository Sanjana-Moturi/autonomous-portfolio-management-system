package com.portfolio.compliance.application.service;

import com.portfolio.client.infrastructure.persistence.entity.ClientRestrictionEntity;
import com.portfolio.compliance.domain.model.ClientRestriction;

import java.util.Objects;

public final class ClientRestrictionMapper {

    private ClientRestrictionMapper() {
    }

    public static ClientRestriction fromEntity(
            ClientRestrictionEntity entity
    ) {
        Objects.requireNonNull(entity, "Client restriction entity is required");

        return new ClientRestriction(
                entity.getClient().getId(),
                entity.getRestrictionType(),
                entity.getRestrictionValue()
        );
    }
}
