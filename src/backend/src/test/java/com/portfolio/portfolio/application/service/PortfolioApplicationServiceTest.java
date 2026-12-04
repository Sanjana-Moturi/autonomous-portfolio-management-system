package com.portfolio.portfolio.application.service;

import com.portfolio.client.application.exception.ClientNotFoundException;
import com.portfolio.client.domain.model.ClientStatus;
import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.portfolio.application.command.CreatePortfolioCommand;
import com.portfolio.portfolio.application.dto.PortfolioDetails;
import com.portfolio.portfolio.domain.exception.DuplicatePortfolioCodeException;
import com.portfolio.portfolio.domain.exception.PortfolioNotFoundException;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PortfolioApplicationServiceTest {

    @Mock
    private PortfolioRepository portfolioRepository;

    @Mock
    private ClientRepository clientRepository;

    @InjectMocks
    private PortfolioApplicationService portfolioApplicationService;

    private UUID clientId;

    @BeforeEach
    void setUp() {
        clientId = UUID.randomUUID();
    }

    private ClientEntity createActiveClient() {
        return new ClientEntity(
                clientId,
                "CLIENT-001",
                "Test Client"
        );
    }

    private CreatePortfolioCommand createCommand() {
        return new CreatePortfolioCommand(
                "PORT-001",
                clientId,
                "Primary Portfolio",
                "INR",
                new BigDecimal("100000.00")
        );
    }

    private PortfolioEntity createPortfolioEntity(
            UUID id,
            String portfolioCode) {
        return PortfolioEntity.fromDomain(
                new com.portfolio.portfolio.domain.model.Portfolio(
                        id,
                        portfolioCode,
                        clientId,
                        "Primary Portfolio",
                        "INR",
                        new BigDecimal("100000.00"),
                        PortfolioStatus.ACTIVE
                )
        );
    }

    @Test
    void shouldCreatePortfolioForActiveClient() {
        ClientEntity client = createActiveClient();

        when(clientRepository.findById(clientId))
                .thenReturn(Optional.of(client));
        when(portfolioRepository.existsByPortfolioCode("PORT-001"))
                .thenReturn(false);
        when(portfolioRepository.saveAndFlush(any(PortfolioEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PortfolioDetails result =
                portfolioApplicationService.createPortfolio(createCommand());

        assertNotNull(result.id());
        assertEquals("PORT-001", result.portfolioCode());
        assertEquals(clientId, result.clientId());
        assertEquals("Primary Portfolio", result.name());
        assertEquals("INR", result.baseCurrency());
        assertEquals(new BigDecimal("100000.00"), result.cashBalance());
        assertEquals(PortfolioStatus.ACTIVE, result.status());

        verify(portfolioRepository).saveAndFlush(any(PortfolioEntity.class));
    }

    @Test
    void shouldRejectPortfolioCreationForMissingClient() {
        when(clientRepository.findById(clientId))
                .thenReturn(Optional.empty());

        assertThrows(
                ClientNotFoundException.class,
                () -> portfolioApplicationService.createPortfolio(createCommand())
        );

        verify(portfolioRepository, never()).saveAndFlush(any());
    }

    @Test
    void shouldRejectPortfolioCreationForSuspendedClient() {
        ClientEntity client = createActiveClient();
        client.changeStatus(ClientStatus.SUSPENDED);

        when(clientRepository.findById(clientId))
                .thenReturn(Optional.of(client));

        assertThrows(
                IllegalArgumentException.class,
                () -> portfolioApplicationService.createPortfolio(createCommand())
        );

        verify(portfolioRepository, never()).saveAndFlush(any());
    }

    @Test
    void shouldRejectDuplicatePortfolioCode() {
        when(clientRepository.findById(clientId))
                .thenReturn(Optional.of(createActiveClient()));
        when(portfolioRepository.existsByPortfolioCode("PORT-001"))
                .thenReturn(true);

        assertThrows(
                DuplicatePortfolioCodeException.class,
                () -> portfolioApplicationService.createPortfolio(createCommand())
        );

        verify(portfolioRepository, never()).saveAndFlush(any());
    }
    @Test
    void shouldRetrievePortfolioById() {
        UUID portfolioId = UUID.randomUUID();
        PortfolioEntity entity =
                createPortfolioEntity(portfolioId, "PORT-001");

        when(portfolioRepository.findById(portfolioId))
                .thenReturn(Optional.of(entity));

        PortfolioDetails result =
                portfolioApplicationService.getPortfolio(portfolioId);

        assertEquals(portfolioId, result.id());
        assertEquals("PORT-001", result.portfolioCode());
        assertEquals(clientId, result.clientId());
        assertEquals("Primary Portfolio", result.name());
        assertEquals(new BigDecimal("100000.00"), result.cashBalance());
        assertEquals(PortfolioStatus.ACTIVE, result.status());
    }

    @Test
    void shouldRejectRetrievalOfMissingPortfolio() {
        UUID portfolioId = UUID.randomUUID();

        when(portfolioRepository.findById(portfolioId))
                .thenReturn(Optional.empty());

        assertThrows(
                PortfolioNotFoundException.class,
                () -> portfolioApplicationService.getPortfolio(portfolioId)
        );
    }

    @Test
    void shouldRetrievePortfoliosByClient() {
        UUID firstId = UUID.randomUUID();
        UUID secondId = UUID.randomUUID();

        when(clientRepository.existsById(clientId))
                .thenReturn(true);
        when(portfolioRepository.findAllByClientIdOrderByCreatedAtDesc(clientId))
                .thenReturn(List.of(
                        createPortfolioEntity(firstId, "PORT-001"),
                        createPortfolioEntity(secondId, "PORT-002")
                ));

        List<PortfolioDetails> result =
                portfolioApplicationService.getPortfoliosByClient(clientId);

        assertEquals(2, result.size());
        assertEquals("PORT-001", result.get(0).portfolioCode());
        assertEquals("PORT-002", result.get(1).portfolioCode());
        assertTrue(result.stream().allMatch(
                portfolio -> portfolio.clientId().equals(clientId)
        ));
    }
    @Test
    void shouldRejectListingPortfoliosForMissingClient() {
        when(clientRepository.existsById(clientId))
                .thenReturn(false);

        assertThrows(
                ClientNotFoundException.class,
                () -> portfolioApplicationService.getPortfoliosByClient(clientId)
        );

        verify(portfolioRepository, never())
                .findAllByClientIdOrderByCreatedAtDesc(any());
    }
    @Test
    void shouldTranslateDatabaseDuplicatePortfolioCodeViolation() {
        when(clientRepository.findById(clientId))
                .thenReturn(Optional.of(createActiveClient()));
        when(portfolioRepository.existsByPortfolioCode("PORT-001"))
                .thenReturn(false);

        org.hibernate.exception.ConstraintViolationException databaseException =
                new org.hibernate.exception.ConstraintViolationException(
                        "Duplicate portfolio code",
                        null,
                        "portfolios_portfolio_code_key"
                );

        when(portfolioRepository.saveAndFlush(any(PortfolioEntity.class)))
                .thenThrow(new org.springframework.dao.DataIntegrityViolationException(
                        "Database constraint violation",
                        databaseException
                ));

        assertThrows(
                DuplicatePortfolioCodeException.class,
                () -> portfolioApplicationService.createPortfolio(createCommand())
        );
    }}
