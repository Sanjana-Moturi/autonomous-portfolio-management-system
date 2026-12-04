package com.portfolio.client.infrastructure.persistence;

import com.portfolio.client.application.ClientApplicationService;
import com.portfolio.client.application.command.CreateClientCommand;
import com.portfolio.client.application.exception.DuplicateClientCodeException;
import com.portfolio.client.domain.model.ClientStatus;
import com.portfolio.client.domain.model.InvestmentObjective;
import com.portfolio.client.domain.model.RestrictionType;
import com.portfolio.client.domain.model.RiskTolerance;
import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.entity.ClientInvestmentProfileEntity;
import com.portfolio.client.infrastructure.persistence.entity.ClientRestrictionEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientInvestmentProfileRepository;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.client.infrastructure.persistence.repository.ClientRestrictionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.flyway.enabled=true"
})
@Import(ClientApplicationService.class)
@Testcontainers
class ClientPersistenceIntegrationTest {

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
    private ClientInvestmentProfileRepository profileRepository;

    @Autowired
    private ClientRestrictionRepository restrictionRepository;

    @Autowired
    private ClientApplicationService clientApplicationService;

    @Test
    void shouldPersistAndRetrieveClientWithCorrectDefaults() {
        UUID clientId = UUID.randomUUID();

        ClientEntity client = new ClientEntity(
                clientId,
                "TEST-CLIENT-001",
                "Integration Test Client"
        );

        clientRepository.saveAndFlush(client);

        ClientEntity retrieved = clientRepository.findById(clientId)
                .orElseThrow();

        assertThat(retrieved.getId()).isEqualTo(clientId);
        assertThat(retrieved.getClientCode()).isEqualTo("TEST-CLIENT-001");
        assertThat(retrieved.getDisplayName()).isEqualTo("Integration Test Client");
        assertThat(retrieved.getStatus()).isEqualTo(ClientStatus.ACTIVE);
        assertThat(retrieved.getCreatedAt()).isNotNull();
        assertThat(retrieved.getUpdatedAt()).isNotNull();
        assertThat(retrieved.getVersion()).isNotNull();
    }

    @Test
    void shouldFindClientByClientCode() {
        ClientEntity client = new ClientEntity(
                UUID.randomUUID(),
                "TEST-CLIENT-002",
                "Client Lookup Test"
        );

        clientRepository.saveAndFlush(client);

        assertThat(clientRepository.findByClientCode("TEST-CLIENT-002"))
                .isPresent()
                .get()
                .extracting(ClientEntity::getDisplayName)
                .isEqualTo("Client Lookup Test");
    }

    @Test
    void shouldPersistInvestmentProfileWithClientRelationship() {
        ClientEntity client = createClient("TEST-CLIENT-003");

        ClientInvestmentProfileEntity profile = new ClientInvestmentProfileEntity(
                client,
                RiskTolerance.MODERATE,
                InvestmentObjective.INCOME,
                1825,
                "INR",
                new BigDecimal("100000.0000"),
                new BigDecimal("15.00000"),
                new BigDecimal("10.00000"),
                new BigDecimal("20.00000"),
                new BigDecimal("35.00000"),
                new BigDecimal("6.00000")
        );

        profileRepository.saveAndFlush(profile);

        ClientInvestmentProfileEntity retrieved =
                profileRepository.findById(client.getId()).orElseThrow();

        assertThat(retrieved.getClientId()).isEqualTo(client.getId());
        assertThat(retrieved.getRiskTolerance()).isEqualTo(RiskTolerance.MODERATE);
        assertThat(retrieved.getInvestmentObjective()).isEqualTo(InvestmentObjective.INCOME);
        assertThat(retrieved.getInvestmentHorizonDays()).isEqualTo(1825);
        assertThat(retrieved.getBaseCurrency()).isEqualTo("INR");
        assertThat(retrieved.getLiquidityReserve())
                .isEqualByComparingTo("100000.0000");
        assertThat(retrieved.getMaxDrawdownPct())
                .isEqualByComparingTo("15.00000");
        assertThat(retrieved.getCreatedAt()).isNotNull();
        assertThat(retrieved.getUpdatedAt()).isNotNull();
    }

    @Test
    void shouldPersistAndRetrieveClientRestrictions() {
        ClientEntity client = createClient("TEST-CLIENT-004");

        ClientRestrictionEntity restriction = new ClientRestrictionEntity(
                UUID.randomUUID(),
                client,
                RestrictionType.ISSUER,
                "ISSUER-ALPHA"
        );

        restrictionRepository.saveAndFlush(restriction);

        assertThat(restrictionRepository.findAllByClient_Id(client.getId()))
                .hasSize(1)
                .first()
                .satisfies(saved -> {
                    assertThat(saved.getRestrictionType())
                            .isEqualTo(RestrictionType.ISSUER);
                    assertThat(saved.getRestrictionValue())
                            .isEqualTo("ISSUER-ALPHA");
                    assertThat(saved.getCreatedAt()).isNotNull();
                });
    }

    @Test
    void shouldCreateAndRetrieveCompleteClientThroughApplicationService() {
        CreateClientCommand command = new CreateClientCommand(
                "SERVICE-CLIENT-001",
                "Service Integration Client",
                RiskTolerance.MODERATE,
                InvestmentObjective.INCOME,
                1825,
                "INR",
                new BigDecimal("100000.0000"),
                new BigDecimal("15.00000"),
                new BigDecimal("10.00000"),
                new BigDecimal("20.00000"),
                new BigDecimal("35.00000"),
                new BigDecimal("6.00000"),
                List.of(
                        new CreateClientCommand.RestrictionInput(
                                RestrictionType.ISSUER,
                                "ISSUER-ALPHA"
                        )
                )
        );

        var created = clientApplicationService.createClient(command);

        assertThat(created.id()).isNotNull();
        assertThat(created.clientCode()).isEqualTo("SERVICE-CLIENT-001");
        assertThat(created.status()).isEqualTo(ClientStatus.ACTIVE);
        assertThat(created.investmentProfile().riskTolerance())
                .isEqualTo(RiskTolerance.MODERATE);
        assertThat(created.investmentProfile().liquidityReserve())
                .isEqualByComparingTo("100000.0000");
        assertThat(created.restrictions()).hasSize(1);
        assertThat(created.restrictions().get(0).value())
                .isEqualTo("ISSUER-ALPHA");

        var retrieved = clientApplicationService.getClientDetails(created.id());

        assertThat(retrieved.id()).isEqualTo(created.id());
        assertThat(retrieved.clientCode()).isEqualTo("SERVICE-CLIENT-001");
        assertThat(retrieved.investmentProfile().investmentObjective())
                .isEqualTo(InvestmentObjective.INCOME);
        assertThat(retrieved.restrictions()).hasSize(1);

        assertThat(clientRepository.findById(created.id())).isPresent();
        assertThat(profileRepository.findById(created.id())).isPresent();
        assertThat(restrictionRepository.findAllByClient_Id(created.id()))
                .hasSize(1);
    }

    @Test
    void shouldRejectDuplicateClientCodeThroughApplicationService() {
        CreateClientCommand command = new CreateClientCommand(
                "SERVICE-CLIENT-002",
                "Duplicate Test Client",
                RiskTolerance.MODERATE,
                InvestmentObjective.INCOME,
                1825,
                "INR",
                new BigDecimal("100000.0000"),
                new BigDecimal("15.00000"),
                new BigDecimal("10.00000"),
                new BigDecimal("20.00000"),
                new BigDecimal("35.00000"),
                new BigDecimal("6.00000"),
                List.of()
        );

        clientApplicationService.createClient(command);

        assertThatThrownBy(() ->
                clientApplicationService.createClient(command))
                .isInstanceOf(DuplicateClientCodeException.class)
                .hasMessageContaining("SERVICE-CLIENT-002");
    }
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
void shouldRollbackEntireClientCreationWhenRestrictionPersistenceFails() {
    String clientCode = "SERVICE-ROLLBACK-001";

    CreateClientCommand command = new CreateClientCommand(
            clientCode,
            "Rollback Test Client",
            RiskTolerance.MODERATE,
            InvestmentObjective.INCOME,
            1825,
            "INR",
            new BigDecimal("100000.0000"),
            new BigDecimal("15.00000"),
            new BigDecimal("10.00000"),
            new BigDecimal("20.00000"),
            new BigDecimal("35.00000"),
            new BigDecimal("6.00000"),
            List.of(
                    new CreateClientCommand.RestrictionInput(
                            RestrictionType.ISSUER,
                            "ISSUER-ALPHA"
                    ),
                    new CreateClientCommand.RestrictionInput(
                            RestrictionType.ISSUER,
                            "ISSUER-ALPHA"
                    )
            )
    );

    assertThatThrownBy(() ->
            clientApplicationService.createClient(command))
            .isInstanceOf(RuntimeException.class);

    assertThat(clientRepository.existsByClientCode(clientCode)).isFalse();
}

    private ClientEntity createClient(String clientCode) {
        ClientEntity client = new ClientEntity(
                UUID.randomUUID(),
                clientCode,
                "Integration Test Client"
        );

        return clientRepository.saveAndFlush(client);
    }
}