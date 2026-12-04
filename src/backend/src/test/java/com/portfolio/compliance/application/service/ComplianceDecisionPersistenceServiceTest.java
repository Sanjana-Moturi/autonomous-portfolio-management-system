package com.portfolio.compliance.application.service;

import com.portfolio.compliance.domain.model.ComplianceDecision;
import com.portfolio.compliance.domain.model.ComplianceStatus;
import com.portfolio.compliance.domain.model.ComplianceViolation;
import com.portfolio.compliance.domain.model.TradeProposal;
import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.compliance.infrastructure.persistence.entity.ComplianceDecisionEntity;
import com.portfolio.compliance.infrastructure.persistence.entity.ComplianceViolationEntity;
import com.portfolio.compliance.infrastructure.persistence.repository.ComplianceDecisionRepository;
import com.portfolio.compliance.infrastructure.persistence.repository.ComplianceViolationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ComplianceDecisionPersistenceServiceTest {

    @Mock
    private ComplianceDecisionRepository decisionRepository;

    @Mock
    private ComplianceViolationRepository violationRepository;

    private ComplianceDecisionPersistenceService service;

    private UUID portfolioId;
    private UUID clientId;
    private UUID instrumentId;
    private TradeProposal proposal;

    @BeforeEach
    void setUp() {
        service = new ComplianceDecisionPersistenceService(
                decisionRepository,
                violationRepository
        );

        portfolioId = UUID.randomUUID();
        clientId = UUID.randomUUID();
        instrumentId = UUID.randomUUID();

        proposal = new TradeProposal(
                portfolioId,
                instrumentId,
                TradeSide.BUY,
                new BigDecimal("10"),
                new BigDecimal("99.50")
        );
    }

    @Test
    void shouldPersistApprovedDecisionWithoutViolations() {
        Instant evaluatedAt = Instant.parse("2026-12-04T10:00:00Z");

        ComplianceDecision decision = new ComplianceDecision(
                UUID.randomUUID(),
                portfolioId,
                ComplianceStatus.APPROVED,
                evaluatedAt,
                List.of()
        );

        when(decisionRepository.saveAndFlush(any(ComplianceDecisionEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ComplianceDecision saved = service.save(
                proposal,
                clientId,
                decision
        );

        assertThat(saved).isEqualTo(decision);

        ArgumentCaptor<ComplianceDecisionEntity> captor =
                ArgumentCaptor.forClass(ComplianceDecisionEntity.class);

        verify(decisionRepository).saveAndFlush(captor.capture());

        ComplianceDecisionEntity persisted = captor.getValue();

        assertThat(persisted.getId()).isEqualTo(decision.id());
        assertThat(persisted.getPortfolioId()).isEqualTo(portfolioId);
        assertThat(persisted.getClientId()).isEqualTo(clientId);
        assertThat(persisted.getInstrumentId()).isEqualTo(instrumentId);
        assertThat(persisted.getTradeSide()).isEqualTo(TradeSide.BUY);
        assertThat(persisted.getStatus()).isEqualTo(ComplianceStatus.APPROVED);

        verify(violationRepository, never()).saveAllAndFlush(any());
    }

    @Test
    void shouldPersistRejectedDecisionAndAllViolations() {
        ComplianceDecision decision = new ComplianceDecision(
                UUID.randomUUID(),
                portfolioId,
                ComplianceStatus.REJECTED,
                Instant.parse("2026-12-04T11:00:00Z"),
                List.of(
                        new ComplianceViolation(
                                "RESTRICTED_ISSUER",
                                "The issuer is restricted"
                        ),
                        new ComplianceViolation(
                                "INSUFFICIENT_CASH",
                                "Available cash is insufficient"
                        )
                )
        );

        when(decisionRepository.saveAndFlush(any(ComplianceDecisionEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ComplianceDecision saved = service.save(
                proposal,
                clientId,
                decision
        );

        assertThat(saved).isEqualTo(decision);

        ArgumentCaptor<List<ComplianceViolationEntity>> captor =
                ArgumentCaptor.forClass(List.class);

        verify(violationRepository).saveAllAndFlush(captor.capture());

        List<ComplianceViolationEntity> persistedViolations =
                captor.getValue();

        assertThat(persistedViolations).hasSize(2);
        assertThat(persistedViolations)
                .extracting(ComplianceViolationEntity::getDecisionId)
                .containsOnly(decision.id());
        assertThat(persistedViolations)
                .extracting(ComplianceViolationEntity::getCode)
                .containsExactly(
                        "RESTRICTED_ISSUER",
                        "INSUFFICIENT_CASH"
                );
    }

    @Test
    void shouldRestoreDecisionWithItsViolations() {
        UUID decisionId = UUID.randomUUID();

        ComplianceDecisionEntity entity = new ComplianceDecisionEntity(
                decisionId,
                portfolioId,
                clientId,
                instrumentId,
                TradeSide.SELL,
                new BigDecimal("5"),
                new BigDecimal("101.25"),
                ComplianceStatus.REJECTED,
                Instant.parse("2026-12-04T12:00:00Z")
        );

        ComplianceViolationEntity violation =
                new ComplianceViolationEntity(
                        UUID.randomUUID(),
                        decisionId,
                        "INSUFFICIENT_HOLDING",
                        "The holding quantity is insufficient"
                );

        when(decisionRepository.findById(decisionId))
                .thenReturn(Optional.of(entity));

        when(violationRepository.findAllByDecisionIdOrderByCreatedAtAsc(
                decisionId
        )).thenReturn(List.of(violation));

        Optional<ComplianceDecision> result =
                service.findById(decisionId);

        assertThat(result).isPresent();

        ComplianceDecision restored = result.orElseThrow();

        assertThat(restored.id()).isEqualTo(decisionId);
        assertThat(restored.portfolioId()).isEqualTo(portfolioId);
        assertThat(restored.status()).isEqualTo(ComplianceStatus.REJECTED);
        assertThat(restored.violations()).hasSize(1);
        assertThat(restored.violations().get(0).code())
                .isEqualTo("INSUFFICIENT_HOLDING");
        assertThat(restored.violations().get(0).message())
                .isEqualTo("The holding quantity is insufficient");
    }

    @Test
    void shouldReturnEmptyWhenDecisionDoesNotExist() {
        UUID decisionId = UUID.randomUUID();

        when(decisionRepository.findById(decisionId))
                .thenReturn(Optional.empty());

        assertThat(service.findById(decisionId)).isEmpty();

        verify(violationRepository, never())
                .findAllByDecisionIdOrderByCreatedAtAsc(any());
    }

    @Test
    void shouldRejectNullProposalWhenSaving() {
        ComplianceDecision decision = approvedDecision();

        assertThatThrownBy(() ->
                service.save(null, clientId, decision)
        )
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Trade proposal is required");
    }

    @Test
    void shouldRejectNullClientIdWhenSaving() {
        ComplianceDecision decision = approvedDecision();

        assertThatThrownBy(() ->
                service.save(proposal, null, decision)
        )
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Client ID is required");
    }

    @Test
    void shouldRejectNullDecisionWhenSaving() {
        assertThatThrownBy(() ->
                service.save(proposal, clientId, null)
        )
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Compliance decision is required");
    }

    @Test
    void shouldRejectNullDecisionIdWhenRetrieving() {
        assertThatThrownBy(() -> service.findById(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Decision ID is required");
    }

    private ComplianceDecision approvedDecision() {
        return new ComplianceDecision(
                UUID.randomUUID(),
                portfolioId,
                ComplianceStatus.APPROVED,
                Instant.parse("2026-12-04T10:00:00Z"),
                List.of()
        );
    }
}