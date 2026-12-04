package com.portfolio.compliance.domain.model;

import com.portfolio.client.domain.model.RestrictionType;

import java.util.Objects;
import java.util.UUID;

public record ClientRestriction(
        UUID clientId,
        RestrictionType restrictionType,
        String restrictionValue
) {

    public ClientRestriction {
        Objects.requireNonNull(clientId, "Client ID is required");
        Objects.requireNonNull(restrictionType, "Restriction type is required");
        Objects.requireNonNull(restrictionValue, "Restriction value is required");

        restrictionValue = restrictionValue.trim();

        if (restrictionValue.isEmpty()) {
            throw new IllegalArgumentException(
                    "Restriction value must not be blank"
            );
        }
    }
}
