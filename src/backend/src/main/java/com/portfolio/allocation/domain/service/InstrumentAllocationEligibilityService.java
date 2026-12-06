package com.portfolio.allocation.domain.service;

import com.portfolio.allocation.domain.service.InstrumentEligibilityPolicy.EligibilityDecision;
import com.portfolio.allocation.domain.service.InstrumentEligibilityPolicy.InstrumentRestriction;
import com.portfolio.client.domain.model.RiskTolerance;
import com.portfolio.instrument.domain.model.FinancialInstrument;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class InstrumentAllocationEligibilityService {

    private final InstrumentEligibilityPolicy instrumentEligibilityPolicy;
    private final CreditRatingSuitabilityPolicy creditRatingSuitabilityPolicy;

    public InstrumentAllocationEligibilityService(
            InstrumentEligibilityPolicy instrumentEligibilityPolicy,
            CreditRatingSuitabilityPolicy creditRatingSuitabilityPolicy
    ) {
        this.instrumentEligibilityPolicy = Objects.requireNonNull(
                instrumentEligibilityPolicy,
                "Instrument eligibility policy is required");

        this.creditRatingSuitabilityPolicy = Objects.requireNonNull(
                creditRatingSuitabilityPolicy,
                "Credit rating suitability policy is required");
    }

    public AllocationEligibilityDecision evaluate(
            FinancialInstrument instrument,
            String baseCurrency,
            LocalDate asOfDate,
            List<InstrumentRestriction> restrictions,
            RiskTolerance riskTolerance
    ) {
        Objects.requireNonNull(instrument, "Instrument is required");
        Objects.requireNonNull(riskTolerance, "Risk tolerance is required");

        EligibilityDecision instrumentDecision =
                instrumentEligibilityPolicy.evaluate(
                        instrument,
                        baseCurrency,
                        asOfDate,
                        restrictions
                );

        var ratingDecision = creditRatingSuitabilityPolicy.evaluate(
                instrument.getCreditRating(),
                riskTolerance
        );

        List<String> reasons = new ArrayList<>(
                instrumentDecision.reasons());

        if (!ratingDecision.suitable()) {
            reasons.add(ratingDecision.reason());
        }

        return new AllocationEligibilityDecision(
                reasons.isEmpty(),
                reasons
        );
    }

    public record AllocationEligibilityDecision(
            boolean eligible,
            List<String> reasons
    ) {
        public AllocationEligibilityDecision {
            reasons = List.copyOf(
                    Objects.requireNonNull(reasons, "Reasons are required"));

            if (eligible != reasons.isEmpty()) {
                throw new IllegalArgumentException(
                        "Eligibility must agree with the decision reasons");
            }
        }
    }
}
