package com.portfolio.portfolio.infrastructure.persistence;

import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;
import com.portfolio.instrument.domain.model.FinancialInstrument;
import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.portfolio.domain.model.Portfolio;
import com.portfolio.portfolio.domain.model.PortfolioHolding;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioHoldingEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioHoldingRepository;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.flyway.enabled=true"
})
@Testcontainers
class PortfolioPersistenceIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.6-alpine")
                    .withDatabaseName("portfolio_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private FinancialInstrumentRepository instrumentRepository;

    @Autowired
    private PortfolioRepository portfolioRepository;

    @Autowired
    private PortfolioHoldingRepository holdingRepository;

    @Test
    void shouldSynchronizePortfolioChangesFromDomain() {
        ClientEntity client = createClient("CLIENT-PORT-UPDATE");
        PortfolioEntity entity = savePortfolio(
                client.getId(), "PORT-UPDATE", new BigDecimal("10000.0000")
        );

        Portfolio domain = entity.toDomain();
        domain.deposit(new BigDecimal("2500.0000"));

        entity.updateFromDomain(domain);
        portfolioRepository.saveAndFlush(entity);

        assertThat(entity.getCashBalance())
                .isEqualByComparingTo("12500.0000");
        assertThat(entity.getVersion()).isGreaterThan(0L);
    }

    @Test
    void shouldSynchronizeHoldingChangesFromDomain() {
        ClientEntity client = createClient("CLIENT-HOLDING-UPDATE");
        PortfolioEntity portfolio = savePortfolio(
                client.getId(), "PORT-HOLDING-UPDATE", BigDecimal.ZERO
        );
        FinancialInstrumentEntity instrument =
                createInstrument("BOND-HOLDING-UPDATE");

        PortfolioHoldingEntity entity = holdingRepository.saveAndFlush(
                createHoldingEntity(
                        portfolio.getId(),
                        instrument.getId(),
                        "10",
                        "100"
                )
        );

        PortfolioHolding domain = entity.toDomain();
        domain.addQuantity(new BigDecimal("5"), new BigDecimal("120"));

        entity.updateFromDomain(domain);
        holdingRepository.saveAndFlush(entity);

        assertThat(entity.getQuantity()).isEqualByComparingTo("15");
        assertThat(entity.getAverageCostPrice())
                .isEqualByComparingTo("106.66666667");
        assertThat(entity.getVersion()).isGreaterThan(0L);
    }

    @Test
    void shouldRetrievePortfolioUsingPessimisticLockQuery() {
        ClientEntity client = createClient("CLIENT-PORT-LOCK");
        PortfolioEntity saved = savePortfolio(
                client.getId(), "PORT-LOCK", new BigDecimal("5000")
        );

        PortfolioEntity locked = portfolioRepository
                .findByIdForUpdate(saved.getId())
                .orElseThrow();

        assertThat(locked.getId()).isEqualTo(saved.getId());
        assertThat(locked.getCashBalance()).isEqualByComparingTo("5000");
    }
    @Test
    void shouldPersistAndRetrievePortfolioWithExactMappings() {
        ClientEntity client = createClient("CLIENT-PORT-001");

        Portfolio portfolio = createPortfolio(
                client.getId(),
                "PORT-001",
                new BigDecimal("125000.2500")
        );

        PortfolioEntity saved = portfolioRepository.saveAndFlush(
                PortfolioEntity.fromDomain(portfolio)
        );

        assertThat(saved.getId()).isEqualTo(portfolio.getId());
        assertThat(saved.getPortfolioCode()).isEqualTo("PORT-001");
        assertThat(saved.getClientId()).isEqualTo(client.getId());
        assertThat(saved.getName()).isEqualTo("Primary Portfolio");
        assertThat(saved.getBaseCurrency()).isEqualTo("INR");
        assertThat(saved.getCashBalance())
                .isEqualByComparingTo("125000.2500");
        assertThat(saved.getStatus()).isEqualTo(PortfolioStatus.ACTIVE);
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getVersion()).isNotNull();

        PortfolioEntity retrieved = portfolioRepository
                .findByPortfolioCode("PORT-001")
                .orElseThrow();

        assertThat(retrieved.toDomain().getCashBalance())
                .isEqualByComparingTo("125000.2500");
        assertThat(retrieved.toDomain().getClientId())
                .isEqualTo(client.getId());
    }

    @Test
    void shouldPersistAndRetrieveHoldingWithExactMappings() {
        ClientEntity client = createClient("CLIENT-PORT-002");
        PortfolioEntity portfolio = savePortfolio(
                client.getId(), "PORT-002", BigDecimal.ZERO
        );
        FinancialInstrumentEntity instrument =
                createInstrument("BOND-PORT-001");

        PortfolioHolding holding = new PortfolioHolding(
                UUID.randomUUID(),
                portfolio.getId(),
                instrument.getId(),
                new BigDecimal("125.75000000"),
                new BigDecimal("102.12345678")
        );

        PortfolioHoldingEntity saved = holdingRepository.saveAndFlush(
                PortfolioHoldingEntity.fromDomain(holding)
        );

        assertThat(saved.getId()).isEqualTo(holding.getId());
        assertThat(saved.getPortfolioId()).isEqualTo(portfolio.getId());
        assertThat(saved.getInstrumentId()).isEqualTo(instrument.getId());
        assertThat(saved.getQuantity())
                .isEqualByComparingTo("125.75000000");
        assertThat(saved.getAverageCostPrice())
                .isEqualByComparingTo("102.12345678");
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getVersion()).isNotNull();

        PortfolioHoldingEntity retrieved = holdingRepository
                .findByPortfolioIdAndInstrumentId(
                        portfolio.getId(), instrument.getId()
                )
                .orElseThrow();

        assertThat(retrieved.toDomain().getQuantity())
                .isEqualByComparingTo("125.75000000");
        assertThat(retrieved.toDomain().getAverageCostPrice())
                .isEqualByComparingTo("102.12345678");
    }

    @Test
    void shouldRetrievePortfoliosByClientInCreationOrder() {
        ClientEntity client = createClient("CLIENT-PORT-003");

        savePortfolio(client.getId(), "PORT-003-A", new BigDecimal("1000"));
        savePortfolio(client.getId(), "PORT-003-B", new BigDecimal("2000"));

        var portfolios = portfolioRepository
                .findAllByClientIdOrderByCreatedAtDesc(client.getId());

        assertThat(portfolios).hasSize(2);
        assertThat(portfolios)
                .extracting(PortfolioEntity::getPortfolioCode)
                .containsExactlyInAnyOrder("PORT-003-A", "PORT-003-B");
    }

    @Test
    void shouldEnforceUniquePortfolioCodeAtDatabaseLevel() {
        ClientEntity client = createClient("CLIENT-PORT-004");

        portfolioRepository.saveAndFlush(
                PortfolioEntity.fromDomain(
                        createPortfolio(client.getId(), "PORT-DUPLICATE",
                                BigDecimal.ZERO)
                )
        );

        assertThatThrownBy(() ->
                portfolioRepository.saveAndFlush(
                        PortfolioEntity.fromDomain(
                                createPortfolio(client.getId(), "PORT-DUPLICATE",
                                        BigDecimal.ZERO)
                        )
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldEnforceUniqueInstrumentPerPortfolioAtDatabaseLevel() {
        ClientEntity client = createClient("CLIENT-PORT-005");
        PortfolioEntity portfolio = savePortfolio(
                client.getId(), "PORT-005", BigDecimal.ZERO
        );
        FinancialInstrumentEntity instrument =
                createInstrument("BOND-PORT-005");

        holdingRepository.saveAndFlush(
                createHoldingEntity(
                        portfolio.getId(),
                        instrument.getId(),
                        "100",
                        "101.50"
                )
        );

        assertThatThrownBy(() ->
                holdingRepository.saveAndFlush(
                        createHoldingEntity(
                                portfolio.getId(),
                                instrument.getId(),
                                "50",
                                "102.50"
                        )
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldRejectPortfolioForNonexistentClientAtDatabaseLevel() {
        PortfolioEntity portfolio = PortfolioEntity.fromDomain(
                createPortfolio(
                        UUID.randomUUID(),
                        "PORT-INVALID-CLIENT",
                        BigDecimal.ZERO
                )
        );

        assertThatThrownBy(() ->
                portfolioRepository.saveAndFlush(portfolio)
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldRejectHoldingForNonexistentPortfolioAtDatabaseLevel() {
        FinancialInstrumentEntity instrument =
                createInstrument("BOND-PORT-007");

        assertThatThrownBy(() ->
                holdingRepository.saveAndFlush(
                        createHoldingEntity(
                                UUID.randomUUID(),
                                instrument.getId(),
                                "10",
                                "100"
                        )
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldRejectHoldingForNonexistentInstrumentAtDatabaseLevel() {
        ClientEntity client = createClient("CLIENT-PORT-008");
        PortfolioEntity portfolio = savePortfolio(
                client.getId(), "PORT-008", BigDecimal.ZERO
        );

        assertThatThrownBy(() ->
                holdingRepository.saveAndFlush(
                        createHoldingEntity(
                                portfolio.getId(),
                                UUID.randomUUID(),
                                "10",
                                "100"
                        )
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    private ClientEntity createClient(String code) {
        return clientRepository.saveAndFlush(
                new ClientEntity(
                        UUID.randomUUID(),
                        code,
                        "Portfolio Integration Client"
                )
        );
    }

    private Portfolio createPortfolio(
            UUID clientId,
            String code,
            BigDecimal cashBalance
    ) {
        return new Portfolio(
                UUID.randomUUID(),
                code,
                clientId,
                "Primary Portfolio",
                "INR",
                cashBalance,
                PortfolioStatus.ACTIVE
        );
    }

    private PortfolioEntity savePortfolio(
            UUID clientId,
            String code,
            BigDecimal cashBalance
    ) {
        return portfolioRepository.saveAndFlush(
                PortfolioEntity.fromDomain(
                        createPortfolio(clientId, code, cashBalance)
                )
        );
    }

    private FinancialInstrumentEntity createInstrument(String code) {
        FinancialInstrument instrument = new FinancialInstrument(
                UUID.randomUUID(),
                code,
                "ISSUER-PORT",
                "Portfolio Test Issuer",
                "FINANCIALS",
                CreditRating.AAA,
                "INR",
                new BigDecimal("1000.0000"),
                new BigDecimal("0.07500000"),
                CouponFrequency.SEMIANNUAL,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2031, 1, 1),
                DayCountConvention.THIRTY_360
        );

        return instrumentRepository.saveAndFlush(
                FinancialInstrumentEntity.fromDomain(instrument)
        );
    }

    private PortfolioHoldingEntity createHoldingEntity(
            UUID portfolioId,
            UUID instrumentId,
            String quantity,
            String averageCost
    ) {
        PortfolioHolding holding = new PortfolioHolding(
                UUID.randomUUID(),
                portfolioId,
                instrumentId,
                new BigDecimal(quantity),
                new BigDecimal(averageCost)
        );

        return PortfolioHoldingEntity.fromDomain(holding);
    }
}
