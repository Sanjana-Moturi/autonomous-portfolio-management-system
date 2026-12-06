package com.portfolio.simulation.application.service;

import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.common.seed.DemoDataSeeder;
import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.simulation.domain.model.SimulationRun;
import com.portfolio.simulation.domain.model.SimulationStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.flyway.enabled=true",
        "app.seed.enabled=true"
})
@Testcontainers
class SimulationDeterminismIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.6-alpine")
                    .withDatabaseName("sim_determinism_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    private static final LocalDate START = LocalDate.of(2026, 1, 1);
    private static final int DAYS = 10;

    @Autowired SimulationCoordinator coordinator;
    @Autowired DemoDataSeeder seeder;
    @Autowired JdbcTemplate jdbc;
    @Autowired ClientRepository clientRepository;
    @Autowired PortfolioRepository portfolioRepository;
    @Autowired FinancialInstrumentRepository instrumentRepository;

    private void resetDatabase() {
        List<String> tables = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables "
                        + "WHERE table_schema = 'public' AND table_type = 'BASE TABLE' "
                        + "AND table_name <> 'flyway_schema_history'", String.class);
        jdbc.execute("TRUNCATE TABLE " + String.join(", ", tables) + " RESTART IDENTITY CASCADE");
    }

    private List<String> runFresh(long seed) {
        resetDatabase();
        seeder.run();
        SimulationRun run = coordinator.execute(START, DAYS, seed);
        assertThat(run.getStatus()).isEqualTo(SimulationStatus.COMPLETED);
        return fingerprint();
    }

    /** Outcome keyed by client and instrument codes, never by random UUIDs. */
    private List<String> fingerprint() {
        Map<UUID, String> clientCodes = clientRepository.findAll().stream()
                .collect(Collectors.toMap(ClientEntity::getId, ClientEntity::getClientCode));
        Map<UUID, String> instrumentCodes = instrumentRepository.findAll().stream()
                .collect(Collectors.toMap(FinancialInstrumentEntity::getId,
                        e -> e.toDomain().getInstrumentCode()));

        List<String> lines = new ArrayList<>();
        jdbc.query("SELECT o.client_id, o.instrument_id, o.trade_side, o.quantity, "
                + "e.execution_price, e.settlement_amount, e.executed_at "
                + "FROM trade_executions e JOIN trade_orders o ON o.id = e.order_id", rs -> {
            lines.add("EXEC|"
                    + clientCodes.get(rs.getObject("client_id", UUID.class)) + "|"
                    + instrumentCodes.get(rs.getObject("instrument_id", UUID.class)) + "|"
                    + rs.getString("trade_side") + "|"
                    + rs.getBigDecimal("quantity").toPlainString() + "|"
                    + rs.getBigDecimal("execution_price").toPlainString() + "|"
                    + rs.getBigDecimal("settlement_amount").toPlainString() + "|"
                    + rs.getTimestamp("executed_at").toInstant());
        });
        portfolioRepository.findAll().forEach(p -> lines.add("CASH|"
                + clientCodes.get(p.getClientId()) + "|" + p.getCashBalance().toPlainString()));
        Collections.sort(lines);
        return lines;
    }

    private static long executionCount(List<String> fp) {
        return fp.stream().filter(l -> l.startsWith("EXEC|")).count();
    }

    @Test
    void sameSeedProducesIdenticalOrdersAndCash() {
        List<String> a = runFresh(42L);
        List<String> b = runFresh(42L);

        assertThat(executionCount(a)).as("executions in run A").isGreaterThan(0);
        assertThat(b.size()).as("fingerprint size").isEqualTo(a.size());
        for (int i = 0; i < a.size(); i++) {
            if (!a.get(i).equals(b.get(i))) {
                fail("First difference at index " + i + ": [" + a.get(i) + "] vs [" + b.get(i) + "]");
            }
        }
    }

    @Test
    void differentSeedProducesDifferentOutcome() {
        List<String> a = runFresh(42L);
        List<String> b = runFresh(43L);
        assertThat(b).isNotEqualTo(a);
    }
}