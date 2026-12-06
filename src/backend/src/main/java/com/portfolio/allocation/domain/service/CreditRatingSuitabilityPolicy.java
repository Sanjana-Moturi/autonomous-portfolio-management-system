package com.portfolio.allocation.domain.service;

import com.portfolio.client.domain.model.RiskTolerance;
import com.portfolio.instrument.domain.model.CreditRating;

import java.util.Map;
import java.util.Objects;

public class CreditRatingSuitabilityPolicy {

    private static final Map<CreditRating, Integer> RATING_ORDER = Map.ofEntries(
            Map.entry(CreditRating.AAA, 1),
            Map.entry(CreditRating.AA_PLUS, 2),
            Map.entry(CreditRating.AA, 3),
            Map.entry(CreditRating.AA_MINUS, 4),
            Map.entry(CreditRating.A_PLUS, 5),
            Map.entry(CreditRating.A, 6),
            Map.entry(CreditRating.A_MINUS, 7),
            Map.entry(CreditRating.BBB_PLUS, 8),
            Map.entry(CreditRating.BBB, 9),
            Map.entry(CreditRating.BBB_MINUS, 10),
            Map.entry(CreditRating.BB_PLUS, 11),
            Map.entry(CreditRating.BB, 12),
            Map.entry(CreditRating.BB_MINUS, 13),
            Map.entry(CreditRating.B_PLUS, 14),
            Map.entry(CreditRating.B, 15),
            Map.entry(CreditRating.B_MINUS, 16)
    );

    public SuitabilityDecision evaluate(
            CreditRating creditRating,
            RiskTolerance riskTolerance
    ) {
        Objects.requireNonNull(creditRating, "Credit rating is required");
        Objects.requireNonNull(riskTolerance, "Risk tolerance is required");

        CreditRating minimumRating = minimumRatingFor(riskTolerance);

        Integer actualRank = RATING_ORDER.get(creditRating);
        Integer minimumRank = RATING_ORDER.get(minimumRating);

        if (actualRank == null) {
            return new SuitabilityDecision(
                    false,
                    "CREDIT_RATING_NOT_ACCEPTABLE"
            );
        }

        if (actualRank > minimumRank) {
            return new SuitabilityDecision(
                    false,
                    "CREDIT_RATING_BELOW_CLIENT_THRESHOLD"
            );
        }

        return new SuitabilityDecision(true, "CREDIT_RATING_ACCEPTABLE");
    }

    private CreditRating minimumRatingFor(RiskTolerance riskTolerance) {
        return switch (riskTolerance) {
            case CONSERVATIVE -> CreditRating.A_MINUS;
            case MODERATE -> CreditRating.BBB_MINUS;
            case AGGRESSIVE -> CreditRating.B_MINUS;
        };
    }

    public record SuitabilityDecision(
            boolean suitable,
            String reason
    ) {
        public SuitabilityDecision {
            Objects.requireNonNull(reason, "Decision reason is required");

            if (suitable && !"CREDIT_RATING_ACCEPTABLE".equals(reason)) {
                throw new IllegalArgumentException(
                        "Suitable decision must have an acceptable reason");
            }

            if (!suitable && "CREDIT_RATING_ACCEPTABLE".equals(reason)) {
                throw new IllegalArgumentException(
                        "Unsuitable decision cannot have an acceptable reason");
            }
        }
    }
}
