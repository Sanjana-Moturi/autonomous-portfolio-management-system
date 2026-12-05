package com.portfolio.trading.application.service;

import com.portfolio.trading.domain.model.TradeExecution;
import com.portfolio.trading.infrastructure.persistence.entity.TradeExecutionEntity;
import com.portfolio.trading.infrastructure.persistence.repository.TradeExecutionRepository;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TradeExecutionPersistenceServiceTest {

    @Mock
    private TradeExecutionRepository executionRepository;

    private TradeExecutionPersistenceService service;

    private UUID orderId;
    private UUID quoteId;

    @BeforeEach
    void setUp() {
        service = new TradeExecutionPersistenceService(executionRepository);
        orderId = UUID.randomUUID();
        quoteId = UUID.randomUUID();
    }

    @Test
    void shouldPersistExecutionWithExactMappings() {
        TradeExecution execution = validExecution();

        when(executionRepository.saveAndFlush(
                any(TradeExecutionEntity.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        TradeExecution saved = service.save(execution);

        assertThat(saved).isEqualTo(execution);

        ArgumentCaptor<TradeExecutionEntity> captor =
                ArgumentCaptor.forClass(TradeExecutionEntity.class);

        verify(executionRepository).saveAndFlush(captor.capture());

        TradeExecutionEntity persisted = captor.getValue();

        assertThat(persisted.getId()).isEqualTo(execution.id());
        assertThat(persisted.getOrderId()).isEqualTo(orderId);
        assertThat(persisted.getQuoteId()).isEqualTo(quoteId);
        assertThat(persisted.getExecutionPrice())
                .isEqualByComparingTo("99.50000000");
        assertThat(persisted.getAccruedInterest())
                .isEqualByComparingTo("1.25000000");
        assertThat(persisted.getSettlementAmount())
                .isEqualByComparingTo("1005.7500");
        assertThat(persisted.getCashMovement())
                .isEqualByComparingTo("-1005.7500");
        assertThat(persisted.getExecutedAt())
                .isEqualTo(execution.executedAt());
    }

    @Test
    void shouldRetrieveExecutionByOrderId() {
        TradeExecution execution = validExecution();

        when(executionRepository.findByOrderId(orderId))
                .thenReturn(Optional.of(
                        TradeExecutionEntity.fromDomain(execution)
                ));

        Optional<TradeExecution> result =
                service.findByOrderId(orderId);

        assertThat(result).contains(execution);
        verify(executionRepository).findByOrderId(orderId);
    }

    @Test
    void shouldReturnEmptyWhenOrderHasNoExecution() {
        when(executionRepository.findByOrderId(orderId))
                .thenReturn(Optional.empty());

        assertThat(service.findByOrderId(orderId)).isEmpty();
    }

    @Test
    void shouldRetrieveQuoteExecutionsInRepositoryOrder() {
        TradeExecution older = validExecution(
                Instant.parse("2026-12-04T10:00:00Z")
        );
        TradeExecution newer = validExecution(
                Instant.parse("2026-12-05T10:00:00Z")
        );

        when(executionRepository.findAllByQuoteIdOrderByExecutedAtDesc(
                quoteId
        )).thenReturn(List.of(
                TradeExecutionEntity.fromDomain(newer),
                TradeExecutionEntity.fromDomain(older)
        ));

        List<TradeExecution> results =
                service.findAllByQuoteId(quoteId);

        assertThat(results).containsExactly(newer, older);
        verify(executionRepository)
                .findAllByQuoteIdOrderByExecutedAtDesc(quoteId);
    }

    @Test
    void shouldRejectNullExecutionWhenSaving() {
        assertThatThrownBy(() -> service.save(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Trade execution is required");
    }

    @Test
    void shouldRejectNullOrderIdWhenRetrieving() {
        assertThatThrownBy(() -> service.findByOrderId(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Trade order ID is required");
    }

    @Test
    void shouldRejectNullQuoteIdWhenRetrieving() {
        assertThatThrownBy(() -> service.findAllByQuoteId(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Market quote ID is required");
    }

    @Test
    void shouldRejectNullRepositoryInConstructor() {
        assertThatThrownBy(() ->
                new TradeExecutionPersistenceService(null)
        )
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Trade execution repository is required");
    }

    private TradeExecution validExecution() {
        return validExecution(
                Instant.parse("2026-12-05T00:00:00Z")
        );
    }

    private TradeExecution validExecution(Instant executedAt) {
        return new TradeExecution(
                UUID.randomUUID(),
                orderId,
                quoteId,
                new BigDecimal("99.50000000"),
                new BigDecimal("1.25000000"),
                new BigDecimal("1005.7500"),
                new BigDecimal("-1005.7500"),
                executedAt
        );
    }
}