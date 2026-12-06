package com.portfolio.allocation.domain.service;

import com.portfolio.client.domain.model.RiskTolerance;
import com.portfolio.instrument.domain.model.CreditRating;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreditRatingSuitabilityPolicyTest {

    private final CreditRatingSuitabilityPolicy policy =
            new CreditRatingSuitabilityPolicy();

    @Test
    void shouldAcceptMinimumRatingForEachRiskTolerance() {
        assertTrue(policy.evaluate(
                CreditRating.A_MINUS, RiskTolerance.CONSERVATIVE).suitable());

        assertTrue(policy.evaluate(
                CreditRating.BBB_MINUS, RiskTolerance.MODERATE).suitable());

        assertTrue(policy.evaluate(
                CreditRating.B_MINUS, RiskTolerance.AGGRESSIVE).suitable());
    }

    @Test
    void shouldAcceptHighestRatingForEveryRiskTolerance() {
        for (RiskTolerance tolerance : RiskTolerance.values()) {
            assertTrue(policy.evaluate(CreditRating.AAA, tolerance).suitable());
        }
    }

    @Test
    void shouldRejectRatingsBelowConservativeThreshold() {
        assertFalse(policy.evaluate(
                CreditRating.BBB_PLUS, RiskTolerance.CONSERVATIVE).suitable());
    }

    @Test
    void shouldRejectRatingsBelowModerateThreshold() {
        assertFalse(policy.evaluate(
                CreditRating.BB_PLUS, RiskTolerance.MODERATE).suitable());
    }

    @Test
    void shouldAcceptRatingsAboveAggressiveThreshold() {
        assertTrue(policy.evaluate(
                CreditRating.B, RiskTolerance.AGGRESSIVE).suitable());

        assertTrue(policy.evaluate(
                CreditRating.B_PLUS, RiskTolerance.AGGRESSIVE).suitable());
    }

    @Test
    void shouldRejectUnratedAndDefaultedInstrumentsForEveryTolerance() {
        for (RiskTolerance tolerance : RiskTolerance.values()) {
            assertFalse(policy.evaluate(CreditRating.C, tolerance).suitable());
            assertFalse(policy.evaluate(CreditRating.D, tolerance).suitable());
            assertFalse(policy.evaluate(
                    CreditRating.NOT_RATED, tolerance).suitable());
        }
    }

    @Test
    void shouldReturnExplicitReasonForUnratedInstrument() {
        var decision = policy.evaluate(
                CreditRating.NOT_RATED,
                RiskTolerance.AGGRESSIVE
        );

        assertFalse(decision.suitable());
        assertEquals("CREDIT_RATING_NOT_ACCEPTABLE", decision.reason());
    }

    @Test
    void shouldReturnExplicitReasonForBelowThresholdRating() {
        var decision = policy.evaluate(
                CreditRating.BB,
                RiskTolerance.MODERATE
        );

        assertFalse(decision.suitable());
        assertEquals(
                "CREDIT_RATING_BELOW_CLIENT_THRESHOLD",
                decision.reason()
        );
    }

    @Test
    void shouldRejectNullCreditRating() {
        assertThrows(
                NullPointerException.class,
                () -> policy.evaluate(null, RiskTolerance.MODERATE)
        );
    }

    @Test
    void shouldRejectNullRiskTolerance() {
        assertThrows(
                NullPointerException.class,
                () -> policy.evaluate(CreditRating.AAA, null)
        );
    }
}
