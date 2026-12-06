package com.portfolio.allocation.domain.service;

import com.portfolio.allocation.domain.service.InstrumentAllocationEligibilityService.AllocationEligibilityDecision;
import com.portfolio.allocation.domain.service.InstrumentEligibilityPolicy.InstrumentRestriction;
import com.portfolio.client.domain.model.RestrictionType;
import com.portfolio.client.domain.model.RiskTolerance;
import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;
import com.portfolio.instrument.domain.model.FinancialInstrument;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class InstrumentAllocationEligibilityServiceTest {

    private final InstrumentEligibilityPolicy instrumentPolicy =
            new InstrumentEligibilityPolicy();

    private final CreditRatingSuitabilityPolicy ratingPolicy =
            new CreditRatingSuitabilityPolicy();

    private final InstrumentAllocationEligibilityService service =
            new InstrumentAllocationEligibilityService(
                    instrumentPolicy, ratingPolicy);

    private final LocalDate asOfDate = LocalDate.of(2026, 12, 6);

    private FinancialInstrument instrument(CreditRating rating) {
        return new FinancialInstrument(
                UUID.randomUUID(),
                "BOND-001",
                "ISSUER-001",
                "Example Issuer",
                "FINANCIAL_SERVICES",
                rating,
                "INR",
                new BigDecimal("1000"),
                new BigDecimal("7.5"),
                CouponFrequency.SEMIANNUAL,
                LocalDate.of(2025, 1, 1),
                LocalDate.of(2031, 1, 1),
                DayCountConvention.ACT_365
        );
    }

    @Test
    void shouldAcceptInstrumentWhenBothPoliciesApprove() {
        var decision = service.evaluate(
                instrument(CreditRating.AAA),
                "INR",
                asOfDate,
                List.of(),
                RiskTolerance.CONSERVATIVE
        );

        assertTrue(decision.eligible());
        assertTrue(decision.reasons().isEmpty());
    }

    @Test
    void shouldRejectInstrumentWhenCreditRatingIsUnsuitable() {
        var decision = service.evaluate(
                instrument(CreditRating.BB),
                "INR",
                asOfDate,
                List.of(),
                RiskTolerance.MODERATE
        );

        assertFalse(decision.eligible());
        assertEquals(
                List.of("CREDIT_RATING_BELOW_CLIENT_THRESHOLD"),
                decision.reasons()
        );
    }

    @Test
    void shouldRejectInstrumentMatchingClientRestriction() {
        var decision = service.evaluate(
                instrument(CreditRating.AAA),
                "INR",
                asOfDate,
                List.of(new InstrumentRestriction(
                        RestrictionType.ISSUER, "ISSUER-001")),
                RiskTolerance.CONSERVATIVE
        );

        assertFalse(decision.eligible());
        assertEquals(
                List.of("CLIENT_RESTRICTION_ISSUER"),
                decision.reasons()
        );
    }

    @Test
    void shouldAccumulateReasonsWhenBothPoliciesReject() {
        var decision = service.evaluate(
                instrument(CreditRating.BB),
                "INR",
                asOfDate,
                List.of(new InstrumentRestriction(
                        RestrictionType.ISSUER, "ISSUER-001")),
                RiskTolerance.MODERATE
        );

        assertFalse(decision.eligible());
        assertEquals(2, decision.reasons().size());
        assertTrue(decision.reasons().contains(
                "CLIENT_RESTRICTION_ISSUER"));
        assertTrue(decision.reasons().contains(
                "CREDIT_RATING_BELOW_CLIENT_THRESHOLD"));
    }

    @Test
    void shouldRejectCurrencyMismatchEvenWhenRatingIsSuitable() {
        var decision = service.evaluate(
                instrument(CreditRating.AAA),
                "USD",
                asOfDate,
                List.of(),
                RiskTolerance.CONSERVATIVE
        );

        assertFalse(decision.eligible());
        assertTrue(decision.reasons().contains("CURRENCY_MISMATCH"));
    }

    @Test
    void shouldRejectNullInstrument() {
        assertThrows(
                NullPointerException.class,
                () -> service.evaluate(
                        null, "INR", asOfDate, List.of(),
                        RiskTolerance.MODERATE)
        );
    }

    @Test
    void shouldRejectNullRiskTolerance() {
        assertThrows(
                NullPointerException.class,
                () -> service.evaluate(
                        instrument(CreditRating.AAA), "INR",
                        asOfDate, List.of(), null)
        );
    }

    @Test
    void shouldRejectNullPolicyDependencies() {
        assertThrows(
                NullPointerException.class,
                () -> new InstrumentAllocationEligibilityService(
                        null, ratingPolicy)
        );

        assertThrows(
                NullPointerException.class,
                () -> new InstrumentAllocationEligibilityService(
                        instrumentPolicy, null)
        );
    }

    @Test
    void shouldReturnImmutableRejectionReasons() {
        AllocationEligibilityDecision decision = service.evaluate(
                instrument(CreditRating.BB),
                "INR",
                asOfDate,
                List.of(),
                RiskTolerance.MODERATE
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> decision.reasons().add("UNEXPECTED_REASON")
        );
    }
}
