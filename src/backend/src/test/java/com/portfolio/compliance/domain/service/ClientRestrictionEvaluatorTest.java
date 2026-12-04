package com.portfolio.compliance.domain.service;

import com.portfolio.client.domain.model.RestrictionType;
import com.portfolio.compliance.domain.model.ClientRestriction;
import com.portfolio.compliance.domain.model.ComplianceInstrument;
import com.portfolio.compliance.domain.model.ComplianceViolation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ClientRestrictionEvaluatorTest {

    private ClientRestrictionEvaluator evaluator;
    private UUID clientId;
    private ComplianceInstrument instrument;

    @BeforeEach
    void setUp() {
        evaluator = new ClientRestrictionEvaluator();
        clientId = UUID.randomUUID();

        instrument = new ComplianceInstrument(
                "BOND-001",
                "ISSUER-001",
                "BANKING",
                "INR"
        );
    }

    @Test
    void shouldReturnNoViolationsWhenThereAreNoRestrictions() {
        List<ComplianceViolation> violations = evaluator.evaluate(
                clientId,
                List.of(),
                instrument
        );

        assertTrue(violations.isEmpty());
    }

    @Test
    void shouldRejectRestrictedIssuer() {
        ClientRestriction restriction = new ClientRestriction(
                clientId,
                RestrictionType.ISSUER,
                "ISSUER-001"
        );

        List<ComplianceViolation> violations = evaluator.evaluate(
                clientId,
                List.of(restriction),
                instrument
        );

        assertEquals(1, violations.size());
        assertEquals("RESTRICTED_ISSUER", violations.getFirst().code());
    }

    @Test
    void shouldRejectRestrictedSector() {
        ClientRestriction restriction = new ClientRestriction(
                clientId,
                RestrictionType.SECTOR,
                "BANKING"
        );

        List<ComplianceViolation> violations = evaluator.evaluate(
                clientId,
                List.of(restriction),
                instrument
        );

        assertEquals(1, violations.size());
        assertEquals("RESTRICTED_SECTOR", violations.getFirst().code());
    }

    @Test
    void shouldRejectRestrictedInstrument() {
        ClientRestriction restriction = new ClientRestriction(
                clientId,
                RestrictionType.INSTRUMENT,
                "BOND-001"
        );

        List<ComplianceViolation> violations = evaluator.evaluate(
                clientId,
                List.of(restriction),
                instrument
        );

        assertEquals(1, violations.size());
        assertEquals("RESTRICTED_INSTRUMENT", violations.getFirst().code());
    }

    @Test
    void shouldMatchRestrictionsWithoutCaseSensitivity() {
        ClientRestriction restriction = new ClientRestriction(
                clientId,
                RestrictionType.ISSUER,
                "issuer-001"
        );

        List<ComplianceViolation> violations = evaluator.evaluate(
                clientId,
                List.of(restriction),
                instrument
        );

        assertEquals(1, violations.size());
    }

    @Test
    void shouldRejectRestrictionBelongingToAnotherClient() {
        ClientRestriction restriction = new ClientRestriction(
                UUID.randomUUID(),
                RestrictionType.ISSUER,
                "OTHER-ISSUER"
        );

        List<ComplianceViolation> violations = evaluator.evaluate(
                clientId,
                List.of(restriction),
                instrument
        );

        assertEquals(1, violations.size());
        assertEquals(
                "CLIENT_RESTRICTION_OWNERSHIP_MISMATCH",
                violations.getFirst().code()
        );
    }

    @Test
    void shouldRejectWhenMultipleRestrictionsMatch() {
        List<ClientRestriction> restrictions = List.of(
                new ClientRestriction(clientId, RestrictionType.ISSUER, "ISSUER-001"),
                new ClientRestriction(clientId, RestrictionType.SECTOR, "BANKING"),
                new ClientRestriction(clientId, RestrictionType.INSTRUMENT, "BOND-001")
        );

        List<ComplianceViolation> violations = evaluator.evaluate(
                clientId,
                restrictions,
                instrument
        );

        assertEquals(3, violations.size());
    }

    @Test
    void shouldRejectNullClientId() {
        assertThrows(
                NullPointerException.class,
                () -> evaluator.evaluate(null, List.of(), instrument)
        );
    }

    @Test
    void shouldRejectNullRestrictions() {
        assertThrows(
                NullPointerException.class,
                () -> evaluator.evaluate(clientId, null, instrument)
        );
    }

    @Test
    void shouldRejectNullInstrument() {
        assertThrows(
                NullPointerException.class,
                () -> evaluator.evaluate(clientId, List.of(), null)
        );
    }
}
