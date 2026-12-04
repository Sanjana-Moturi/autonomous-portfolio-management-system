package com.portfolio.compliance.domain.service;

import com.portfolio.compliance.domain.model.ClientRestriction;
import com.portfolio.compliance.domain.model.ComplianceInstrument;
import com.portfolio.compliance.domain.model.ComplianceViolation;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Component
public class ClientRestrictionEvaluator {

    public List<ComplianceViolation> evaluate(
            UUID clientId,
            List<ClientRestriction> restrictions,
            ComplianceInstrument instrument
    ) {
        Objects.requireNonNull(clientId, "Client ID is required");
        Objects.requireNonNull(restrictions, "Restrictions are required");
        Objects.requireNonNull(instrument, "Instrument is required");

        List<ComplianceViolation> violations = new ArrayList<>();

        for (ClientRestriction restriction : restrictions) {
            if (restriction == null) {
                violations.add(new ComplianceViolation(
                        "INVALID_CLIENT_RESTRICTION",
                        "Client restriction data contains a null entry"
                ));
                continue;
            }

            if (!restriction.clientId().equals(clientId)) {
                violations.add(new ComplianceViolation(
                        "CLIENT_RESTRICTION_OWNERSHIP_MISMATCH",
                        "A restriction does not belong to the evaluated client"
                ));
                continue;
            }

            String restrictionValue = normalize(restriction.restrictionValue());

            boolean matches = switch (restriction.restrictionType()) {
                case ISSUER -> restrictionValue.equals(
                        normalize(instrument.issuerCode()));
                case SECTOR -> restrictionValue.equals(
                        normalize(instrument.sector()));
                case INSTRUMENT -> restrictionValue.equals(
                        normalize(instrument.instrumentCode()));
            };

            if (matches) {
                violations.add(new ComplianceViolation(
                        "RESTRICTED_" + restriction.restrictionType().name(),
                        "Trade is prohibited by the client's "
                                + restriction.restrictionType().name().toLowerCase(Locale.ROOT)
                                + " restriction"
                ));
            }
        }

        return List.copyOf(violations);
    }

    private static String normalize(String value) {
        return value.trim().toUpperCase(Locale.ROOT);
    }
}
