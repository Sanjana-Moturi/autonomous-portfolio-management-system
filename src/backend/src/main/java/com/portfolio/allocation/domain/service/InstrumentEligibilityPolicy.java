package com.portfolio.allocation.domain.service;

import com.portfolio.client.domain.model.RestrictionType;
import com.portfolio.instrument.domain.model.FinancialInstrument;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class InstrumentEligibilityPolicy {

    public EligibilityDecision evaluate(
            FinancialInstrument instrument,
            String baseCurrency,
            LocalDate asOfDate,
            List<InstrumentRestriction> restrictions
    ) {
        Objects.requireNonNull(instrument, "Instrument is required");
        Objects.requireNonNull(baseCurrency, "Base currency is required");
        Objects.requireNonNull(asOfDate, "Evaluation date is required");
        Objects.requireNonNull(restrictions, "Restrictions are required");

        if (!baseCurrency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException(
                    "Base currency must be a three-letter uppercase code");
        }

        List<String> reasons = new ArrayList<>();

        if (!instrument.isActive()) {
            reasons.add("INSTRUMENT_INACTIVE");
        }

        if (!instrument.getCurrency().equals(baseCurrency)) {
            reasons.add("CURRENCY_MISMATCH");
        }

        if (instrument.getIssueDate().isAfter(asOfDate)) {
            reasons.add("NOT_YET_ISSUED");
        }

        if (!instrument.getMaturityDate().isAfter(asOfDate)) {
            reasons.add("INSTRUMENT_MATURED");
        }

        for (InstrumentRestriction restriction : restrictions) {
            boolean matches = switch (restriction.type()) {
                case ISSUER -> equalsIgnoreCase(
                        instrument.getIssuerCode(), restriction.value());
                case SECTOR -> equalsIgnoreCase(
                        instrument.getSector(), restriction.value());
                case INSTRUMENT -> equalsIgnoreCase(
                        instrument.getInstrumentCode(), restriction.value());
            };

            if (matches) {
                reasons.add("CLIENT_RESTRICTION_" + restriction.type().name());
            }
        }

        return new EligibilityDecision(reasons.isEmpty(), reasons);
    }

    private static boolean equalsIgnoreCase(String first, String second) {
        return first.toUpperCase(Locale.ROOT)
                .equals(second.toUpperCase(Locale.ROOT));
    }

    public record InstrumentRestriction(
            RestrictionType type,
            String value
    ) {
        public InstrumentRestriction {
            Objects.requireNonNull(type, "Restriction type is required");

            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException(
                        "Restriction value must not be blank");
            }

            value = value.trim();
        }
    }

    public record EligibilityDecision(
            boolean eligible,
            List<String> reasons
    ) {
        public EligibilityDecision {
            reasons = List.copyOf(
                    Objects.requireNonNull(reasons, "Reasons are required"));

            if (eligible != reasons.isEmpty()) {
                throw new IllegalArgumentException(
                        "Eligibility must agree with the decision reasons");
            }
        }
    }
}
