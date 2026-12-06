package com.portfolio.allocation.domain.service;

import com.portfolio.allocation.domain.service.InstrumentEligibilityPolicy.EligibilityDecision;
import com.portfolio.allocation.domain.service.InstrumentEligibilityPolicy.InstrumentRestriction;
import com.portfolio.client.domain.model.RestrictionType;
import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;
import com.portfolio.instrument.domain.model.FinancialInstrument;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InstrumentEligibilityPolicyTest {

    private InstrumentEligibilityPolicy policy;
    private LocalDate asOfDate;

    @BeforeEach
    void setUp() {
        policy = new InstrumentEligibilityPolicy();
        asOfDate = LocalDate.of(2026, 12, 6);
    }

    @Test
    void shouldApproveActiveInstrumentMatchingClientCurrency() {
        EligibilityDecision decision = policy.evaluate(
                createInstrument("BOND-001", "ISSUER-001", "BANKING", "INR"),
                "INR",
                asOfDate,
                List.of()
        );

        assertTrue(decision.eligible());
        assertTrue(decision.reasons().isEmpty());
    }

    @Test
    void shouldRejectInactiveInstrument() {
        FinancialInstrument instrument =
                createInstrument("BOND-001", "ISSUER-001", "BANKING", "INR");
        instrument.deactivate();

        EligibilityDecision decision = evaluate(instrument, List.of());

        assertFalse(decision.eligible());
        assertEquals(List.of("INSTRUMENT_INACTIVE"), decision.reasons());
    }

    @Test
    void shouldRejectCurrencyMismatch() {
        EligibilityDecision decision = policy.evaluate(
                createInstrument("BOND-001", "ISSUER-001", "BANKING", "USD"),
                "INR",
                asOfDate,
                List.of()
        );

        assertFalse(decision.eligible());
        assertEquals(List.of("CURRENCY_MISMATCH"), decision.reasons());
    }

    @Test
    void shouldRejectInstrumentNotYetIssued() {
        EligibilityDecision decision = policy.evaluate(
                createInstrument(
                        "BOND-001",
                        "ISSUER-001",
                        "BANKING",
                        "INR",
                        asOfDate.plusDays(1),
                        asOfDate.plusYears(5)
                ),
                "INR",
                asOfDate,
                List.of()
        );

        assertFalse(decision.eligible());
        assertEquals(List.of("NOT_YET_ISSUED"), decision.reasons());
    }

    @Test
    void shouldRejectInstrumentMaturedOnEvaluationDate() {
        EligibilityDecision decision = policy.evaluate(
                createInstrument(
                        "BOND-001",
                        "ISSUER-001",
                        "BANKING",
                        "INR",
                        asOfDate.minusYears(5),
                        asOfDate
                ),
                "INR",
                asOfDate,
                List.of()
        );

        assertFalse(decision.eligible());
        assertEquals(List.of("INSTRUMENT_MATURED"), decision.reasons());
    }

    @Test
    void shouldRejectRestrictedIssuerCaseInsensitively() {
        EligibilityDecision decision = evaluate(
                createInstrument("BOND-001", "ISSUER-001", "BANKING", "INR"),
                List.of(new InstrumentRestriction(
                        RestrictionType.ISSUER, "issuer-001"))
        );

        assertFalse(decision.eligible());
        assertEquals(
                List.of("CLIENT_RESTRICTION_ISSUER"),
                decision.reasons()
        );
    }

    @Test
    void shouldRejectRestrictedSectorCaseInsensitively() {
        EligibilityDecision decision = evaluate(
                createInstrument("BOND-001", "ISSUER-001", "BANKING", "INR"),
                List.of(new InstrumentRestriction(
                        RestrictionType.SECTOR, "banking"))
        );

        assertFalse(decision.eligible());
        assertEquals(
                List.of("CLIENT_RESTRICTION_SECTOR"),
                decision.reasons()
        );
    }

    @Test
    void shouldRejectRestrictedInstrumentCodeCaseInsensitively() {
        EligibilityDecision decision = evaluate(
                createInstrument("BOND-001", "ISSUER-001", "BANKING", "INR"),
                List.of(new InstrumentRestriction(
                        RestrictionType.INSTRUMENT, "bond-001"))
        );

        assertFalse(decision.eligible());
        assertEquals(
                List.of("CLIENT_RESTRICTION_INSTRUMENT"),
                decision.reasons()
        );
    }

    @Test
    void shouldReturnEveryApplicableRejectionReason() {
        FinancialInstrument instrument =
                createInstrument("BOND-001", "ISSUER-001", "BANKING", "USD");
        instrument.deactivate();

        EligibilityDecision decision = policy.evaluate(
                instrument,
                "INR",
                asOfDate,
                List.of(
                        new InstrumentRestriction(
                                RestrictionType.ISSUER, "ISSUER-001"),
                        new InstrumentRestriction(
                                RestrictionType.SECTOR, "BANKING")
                )
        );

        assertFalse(decision.eligible());
        assertEquals(
                List.of(
                        "INSTRUMENT_INACTIVE",
                        "CURRENCY_MISMATCH",
                        "CLIENT_RESTRICTION_ISSUER",
                        "CLIENT_RESTRICTION_SECTOR"
                ),
                decision.reasons()
        );
    }

    @Test
    void shouldRejectInvalidBaseCurrency() {
        assertThrows(
                IllegalArgumentException.class,
                () -> policy.evaluate(
                        createInstrument(
                                "BOND-001", "ISSUER-001", "BANKING", "INR"),
                        "inr",
                        asOfDate,
                        List.of()
                )
        );
    }

    private EligibilityDecision evaluate(
            FinancialInstrument instrument,
            List<InstrumentRestriction> restrictions
    ) {
        return policy.evaluate(instrument, "INR", asOfDate, restrictions);
    }

    private static FinancialInstrument createInstrument(
            String code,
            String issuer,
            String sector,
            String currency
    ) {
        return createInstrument(
                code,
                issuer,
                sector,
                currency,
                LocalDate.of(2025, 1, 1),
                LocalDate.of(2030, 1, 1)
        );
    }

    private static FinancialInstrument createInstrument(
            String code,
            String issuer,
            String sector,
            String currency,
            LocalDate issueDate,
            LocalDate maturityDate
    ) {
        return new FinancialInstrument(
                UUID.randomUUID(),
                code,
                issuer,
                "Test Issuer",
                sector,
                CreditRating.AAA,
                currency,
                new BigDecimal("1000.00"),
                new BigDecimal("7.500000"),
                CouponFrequency.ANNUAL,
                issueDate,
                maturityDate,
                DayCountConvention.ACT_ACT
        );
    }
}
