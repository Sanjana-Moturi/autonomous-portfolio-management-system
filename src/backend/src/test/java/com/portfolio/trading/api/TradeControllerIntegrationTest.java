package com.portfolio.trading.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.client.domain.model.InvestmentObjective;
import com.portfolio.client.domain.model.RiskTolerance;
import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.entity.ClientInvestmentProfileEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientInvestmentProfileRepository;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;
import com.portfolio.instrument.domain.model.FinancialInstrument;
import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.market.domain.model.MarketQuote;
import com.portfolio.market.infrastructure.persistence.entity.MarketQuoteEntity;
import com.portfolio.market.infrastructure.persistence.repository.MarketQuoteRepository;
import com.portfolio.portfolio.domain.model.Portfolio;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioHoldingRepository;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.trading.infrastructure.persistence.repository.TradeExecutionRepository;
import com.portfolio.trading.infrastructure.persistence.repository.TradeOrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.flyway.enabled=true"
})
@AutoConfigureMockMvc(addFilters = false)
@Testcontainers
class TradeControllerIntegrationTest {

    private static final String ENDPOINT = "/api/v1/trades";

    private static final String IDEMPOTENCY_HEADER = "Idempotency-Key";

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.6-alpine")
                    .withDatabaseName("trade_api_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private ClientInvestmentProfileRepository profileRepository;

    @Autowired
    private PortfolioRepository portfolioRepository;

    @Autowired
    private PortfolioHoldingRepository holdingRepository;

    @Autowired
    private FinancialInstrumentRepository instrumentRepository;

    @Autowired
    private MarketQuoteRepository quoteRepository;

    @Autowired
    private TradeOrderRepository orderRepository;

    @Autowired
    private TradeExecutionRepository executionRepository;

    @Test
    void shouldSubmitBuyTradeAndReturnExecutionWithoutInternalData()
            throws Exception {

        Fixture fixture = createFixture();
        String idempotencyKey = "api-success-" + UUID.randomUUID();

        mockMvc.perform(submitRequest(
                        fixture,
                        idempotencyKey,
                        "10.00000000",
                        "100.00000000"
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order.id").isNotEmpty())
                .andExpect(jsonPath("$.order.portfolioId")
                        .value(fixture.portfolio().getId().toString()))
                .andExpect(jsonPath("$.order.instrumentId")
                        .value(fixture.instrument().getId().toString()))
                .andExpect(jsonPath("$.order.side").value("BUY"))
                .andExpect(jsonPath("$.order.status").value("EXECUTED"))
                .andExpect(jsonPath("$.execution.id").isNotEmpty())
                .andExpect(jsonPath("$.execution.orderId").isNotEmpty())
                .andExpect(jsonPath("$.execution.executionPrice")
                        .value(100.0))
                .andExpect(jsonPath("$.order.idempotencyKey").doesNotExist())
                .andExpect(jsonPath("$.order.requestFingerprint").doesNotExist());

        PortfolioEntity persistedPortfolio = portfolioRepository
                .findById(fixture.portfolio().getId())
                .orElseThrow();

        assertThat(persistedPortfolio.getCashBalance())
                .isEqualByComparingTo("89950.0000");

        assertThat(holdingRepository.findByPortfolioIdAndInstrumentId(
                fixture.portfolio().getId(),
                fixture.instrument().getId()
        )).isPresent();

        assertThat(orderRepository.findAllByPortfolioIdOrderByCreatedAtDesc(
                fixture.portfolio().getId()
        )).hasSize(1);
    }

    @Test
    void shouldReturnOriginalExecutionForIdenticalIdempotentRetry()
            throws Exception {

        Fixture fixture = createFixture();
        String idempotencyKey = "api-retry-" + UUID.randomUUID();

        String firstResponse = submit(
                fixture,
                idempotencyKey,
                "10.00000000",
                "100.00000000"
        );

        JsonNode firstJson = objectMapper.readTree(firstResponse);

        String originalOrderId = firstJson
                .path("order")
                .path("id")
                .asText();

        String originalExecutionId = firstJson
                .path("execution")
                .path("id")
                .asText();

        String retryResponse = submit(
                fixture,
                idempotencyKey,
                "10.00000000",
                "100.00000000"
        );

        JsonNode retryJson = objectMapper.readTree(retryResponse);

        assertThat(retryJson.path("order").path("id").asText())
                .isEqualTo(originalOrderId);

        assertThat(retryJson.path("execution").path("id").asText())
                .isEqualTo(originalExecutionId);

        assertThat(orderRepository.findAllByPortfolioIdOrderByCreatedAtDesc(
                fixture.portfolio().getId()
        )).hasSize(1);

        assertThat(executionRepository.findByOrderId(
                UUID.fromString(originalOrderId)
        )).isPresent();

        PortfolioEntity persistedPortfolio = portfolioRepository
                .findById(fixture.portfolio().getId())
                .orElseThrow();

        assertThat(persistedPortfolio.getCashBalance())
                .isEqualByComparingTo("89950.0000");

        assertThat(holdingRepository.findByPortfolioIdAndInstrumentId(
                fixture.portfolio().getId(),
                fixture.instrument().getId()
        )).get()
                .extracting(holding -> holding.getQuantity())
                .isEqualTo(new BigDecimal("10.00000000"));
    }

    @Test
    void shouldRejectIdempotencyKeyReusedWithDifferentRequest()
            throws Exception {

        Fixture fixture = createFixture();
        String idempotencyKey = "api-conflict-" + UUID.randomUUID();

        submit(
                fixture,
                idempotencyKey,
                "10.00000000",
                "100.00000000"
        );

        mockMvc.perform(submitRequest(
                        fixture,
                        idempotencyKey,
                        "11.00000000",
                        "100.00000000"
                ))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.path").value(ENDPOINT));

        assertThat(orderRepository.findAllByPortfolioIdOrderByCreatedAtDesc(
                fixture.portfolio().getId()
        )).hasSize(1);

        PortfolioEntity persistedPortfolio = portfolioRepository
                .findById(fixture.portfolio().getId())
                .orElseThrow();

        assertThat(persistedPortfolio.getCashBalance())
                .isEqualByComparingTo("89950.0000");
    }

    @Test
    void shouldPersistRejectedTradeWhenBuyLimitIsBelowAskPrice()
            throws Exception {

        Fixture fixture = createFixture();

        String response = submit(
                fixture,
                "api-rejected-" + UUID.randomUUID(),
                "10.00000000",
                "99.00000000"
        );

        JsonNode json = objectMapper.readTree(response);

        assertThat(json.path("order").path("status").asText())
                .isEqualTo("REJECTED");

        assertThat(json.path("order").path("rejectionCode").asText())
                .isEqualTo("BUY_LIMIT_NOT_MET");

        assertThat(json.path("execution").isNull())
                .isTrue();

        assertThat(orderRepository.findAllByPortfolioIdOrderByCreatedAtDesc(
                fixture.portfolio().getId()
        )).hasSize(1);

        PortfolioEntity persistedPortfolio = portfolioRepository
                .findById(fixture.portfolio().getId())
                .orElseThrow();

        assertThat(persistedPortfolio.getCashBalance())
                .isEqualByComparingTo("100000.0000");

        assertThat(holdingRepository.existsByPortfolioIdAndInstrumentId(
                fixture.portfolio().getId(),
                fixture.instrument().getId()
        )).isFalse();
    }

    @Test
    void shouldRejectInvalidTradeQuantityAtApiBoundary()
            throws Exception {

        Fixture fixture = createFixture();

        mockMvc.perform(submitRequest(
                        fixture,
                        "api-invalid-" + UUID.randomUUID(),
                        "0",
                        "100.00000000"
                ))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.validationErrors.quantity")
                        .isNotEmpty());

        assertThat(orderRepository.findAllByPortfolioIdOrderByCreatedAtDesc(
                fixture.portfolio().getId()
        )).isEmpty();
    }

    @Test
    void shouldReturnBadRequestWhenIdempotencyHeaderIsMissing()
            throws Exception {

        Fixture fixture = createFixture();

        String requestBody = objectMapper.writeValueAsString(Map.of(
                "portfolioId", fixture.portfolio().getId(),
                "instrumentId", fixture.instrument().getId(),
                "side", TradeSide.BUY,
                "quantity", new BigDecimal("10.00000000"),
                "limitPrice", new BigDecimal("100.00000000")
        ));

        mockMvc.perform(post(ENDPOINT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message")
                        .value("Required request header 'Idempotency-Key' is missing"))
                .andExpect(jsonPath("$.path").value(ENDPOINT));

        assertThat(orderRepository.findAllByPortfolioIdOrderByCreatedAtDesc(
                fixture.portfolio().getId()
        )).isEmpty();
    }
    private String submit(
            Fixture fixture,
            String idempotencyKey,
            String quantity,
            String limitPrice
    ) throws Exception {

        return mockMvc.perform(submitRequest(
                        fixture,
                        idempotencyKey,
                        quantity,
                        limitPrice
                ))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
    submitRequest(
            Fixture fixture,
            String idempotencyKey,
            String quantity,
            String limitPrice
    ) throws Exception {

        String requestBody = objectMapper.writeValueAsString(Map.of(
                "portfolioId", fixture.portfolio().getId(),
                "instrumentId", fixture.instrument().getId(),
                "side", TradeSide.BUY,
                "quantity", new BigDecimal(quantity),
                "limitPrice", new BigDecimal(limitPrice)
        ));

        return post(ENDPOINT)
                .header(IDEMPOTENCY_HEADER, idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody);
    }

    private Fixture createFixture() {
        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        return transactionTemplate.execute(transactionStatus -> {

            ClientEntity client = clientRepository.saveAndFlush(
                    new ClientEntity(
                            UUID.randomUUID(),
                            "API-CLIENT-" + UUID.randomUUID()
                                    .toString().substring(0, 8),
                            "Trade API Integration Client"
                    )
            );

            profileRepository.saveAndFlush(
                    new ClientInvestmentProfileEntity(
                            client,
                            RiskTolerance.MODERATE,
                            InvestmentObjective.INCOME,
                            3650,
                            "INR",
                            BigDecimal.ZERO,
                            new BigDecimal("20.00000"),
                            BigDecimal.ZERO,
                            new BigDecimal("25.00000"),
                            new BigDecimal("40.00000"),
                            new BigDecimal("10.00000")
                    )
            );

            Portfolio portfolio = new Portfolio(
                    UUID.randomUUID(),
                    "API-PORT-" + UUID.randomUUID()
                            .toString().substring(0, 8),
                    client.getId(),
                    "Trade API Integration Portfolio",
                    "INR",
                    new BigDecimal("100000.0000"),
                    PortfolioStatus.ACTIVE
            );

            PortfolioEntity savedPortfolio =
                    portfolioRepository.saveAndFlush(
                            PortfolioEntity.fromDomain(portfolio)
                    );

            FinancialInstrument instrument = new FinancialInstrument(
                    UUID.randomUUID(),
                    "API-INST-" + UUID.randomUUID()
                            .toString().substring(0, 8),
                    "GOVT",
                    "Government Issuer",
                    "GOVERNMENT",
                    CreditRating.AAA,
                    "INR",
                    new BigDecimal("1000.0000"),
                    new BigDecimal("0.07500000"),
                    CouponFrequency.ANNUAL,
                    LocalDate.of(2025, 1, 1),
                    LocalDate.of(2035, 1, 1),
                    DayCountConvention.ACT_365
            );

            FinancialInstrumentEntity savedInstrument =
                    instrumentRepository.saveAndFlush(
                            FinancialInstrumentEntity.fromDomain(instrument)
                    );

            MarketQuote quote = new MarketQuote(
                    UUID.randomUUID(),
                    savedInstrument.getId(),
                    Instant.now().minusSeconds(30),
                    new BigDecimal("99.50000000"),
                    new BigDecimal("0.50000000"),
                    new BigDecimal("99.00000000"),
                    new BigDecimal("100.00000000"),
                    new BigDecimal("0.07500000"),
                    "TRADE_API_INTEGRATION_TEST"
            );

            MarketQuoteEntity savedQuote = quoteRepository.saveAndFlush(
                    MarketQuoteEntity.fromDomain(quote)
            );

            return new Fixture(
                    savedPortfolio,
                    savedInstrument,
                    savedQuote
            );
        });
    }

    private record Fixture(
            PortfolioEntity portfolio,
            FinancialInstrumentEntity instrument,
            MarketQuoteEntity quote
    ) {
    }
}