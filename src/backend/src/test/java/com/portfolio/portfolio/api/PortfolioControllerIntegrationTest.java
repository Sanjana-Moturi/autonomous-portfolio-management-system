package com.portfolio.portfolio.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@Testcontainers
class PortfolioControllerIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.6-alpine")
                    .withDatabaseName("portfolio_api_test")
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

    private String createClient() throws Exception {
        String requestBody = """
                {
                    "clientCode": "P-%s",
                    "displayName": "Portfolio API Test Client",
                    "riskTolerance": "MODERATE",
                    "investmentObjective": "INCOME",
                    "investmentHorizonDays": 1825,
                    "baseCurrency": "INR",
                    "liquidityReserve": 100000.0000,
                    "maxDrawdownPct": 15.00000,
                    "minimumCashPct": 10.00000,
                    "maxSingleIssuerExposurePct": 20.00000,
                    "maxSectorExposurePct": 35.00000,
                    "maxDurationYears": 6.00000,
                    "restrictions": []
                }
                """.formatted(java.util.UUID.randomUUID().toString().substring(0, 8));

        String response = mockMvc.perform(post("/api/v1/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response).get("id").asText();
    }

    private String createPortfolio(String clientId, String portfolioCode)
            throws Exception {
        String requestBody = """
                {
                    "portfolioCode": "%s",
                    "clientId": "%s",
                    "name": "API Test Portfolio",
                    "baseCurrency": "INR",
                    "initialCashBalance": 500000.0000
                }
                """.formatted(portfolioCode, clientId);

        String response = mockMvc.perform(post("/api/v1/portfolios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response).get("id").asText();
    }

    @Test
    void shouldCreatePortfolioAndRetrieveItThroughHttpEndpoints()
            throws Exception {
        String clientId = createClient();

        String requestBody = """
                {
                    "portfolioCode": "API-PORT-001",
                    "clientId": "%s",
                    "name": "Primary Investment Portfolio",
                    "baseCurrency": "INR",
                    "initialCashBalance": 500000.0000
                }
                """.formatted(clientId);

        String response = mockMvc.perform(post("/api/v1/portfolios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.portfolioCode").value("API-PORT-001"))
                .andExpect(jsonPath("$.clientId").value(clientId))
                .andExpect(jsonPath("$.name").value("Primary Investment Portfolio"))
                .andExpect(jsonPath("$.baseCurrency").value("INR"))
                .andExpect(jsonPath("$.cashBalance").value(500000.0000))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode createdPortfolio = objectMapper.readTree(response);
        String portfolioId = createdPortfolio.get("id").asText();

        mockMvc.perform(get("/api/v1/portfolios/{portfolioId}", portfolioId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(portfolioId))
                .andExpect(jsonPath("$.portfolioCode").value("API-PORT-001"))
                .andExpect(jsonPath("$.clientId").value(clientId));
    }

    @Test
    void shouldRetrievePortfoliosByClientThroughHttpEndpoint()
            throws Exception {
        String clientId = createClient();

        createPortfolio(clientId, "API-PORT-LIST-001");
        createPortfolio(clientId, "API-PORT-LIST-002");

        mockMvc.perform(get("/api/v1/portfolios/client/{clientId}", clientId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].clientId").exists());
    }

    @Test
    void shouldRejectPortfolioCreationWithInvalidRequest()
            throws Exception {
        String clientId = createClient();

        String invalidRequest = """
                {
                    "portfolioCode": "API-PORT-INVALID",
                    "clientId": "%s",
                    "name": "Invalid Currency Portfolio",
                    "baseCurrency": "IN",
                    "initialCashBalance": 500000.0000
                }
                """.formatted(clientId);

        mockMvc.perform(post("/api/v1/portfolios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.baseCurrency").exists());
    }

    @Test
    void shouldReturnNotFoundWhenPortfolioDoesNotExist()
            throws Exception {
        mockMvc.perform(get(
                        "/api/v1/portfolios/{portfolioId}",
                        "00000000-0000-0000-0000-000000000001"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").exists());
    }
}