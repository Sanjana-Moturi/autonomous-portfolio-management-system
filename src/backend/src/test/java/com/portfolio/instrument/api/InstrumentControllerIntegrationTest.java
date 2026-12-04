package com.portfolio.instrument.api;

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
class InstrumentControllerIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.6-alpine")
                    .withDatabaseName("portfolio_instrument_api_test")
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

    private String validRequest(String instrumentCode) {
        return """
                {
                    "instrumentCode": "%s",
                    "issuerCode": "ISSUER-ALPHA",
                    "issuerName": "Alpha Financial Corporation",
                    "sector": "FINANCIALS",
                    "creditRating": "AAA",
                    "currency": "INR",
                    "faceValue": 1000.0000,
                    "couponRate": 0.07500000,
                    "couponFrequency": "SEMIANNUAL",
                    "issueDate": "2025-01-01",
                    "maturityDate": "2030-01-01",
                    "dayCountConvention": "ACT_365"
                }
                """.formatted(instrumentCode);
    }

    @Test
    void shouldCreateInstrumentAndRetrieveItThroughHttpEndpoints() throws Exception {
        mockMvc.perform(post("/api/v1/instruments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(validRequest("API-BOND-001")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.instrumentCode").value("API-BOND-001"))
                .andExpect(jsonPath("$.issuerCode").value("ISSUER-ALPHA"))
                .andExpect(jsonPath("$.creditRating").value("AAA"))
                .andExpect(jsonPath("$.currency").value("INR"))
                .andExpect(jsonPath("$.couponRate").value(0.075))
                .andExpect(jsonPath("$.couponFrequency").value("SEMIANNUAL"))
                .andExpect(jsonPath("$.dayCountConvention").value("ACT_365"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.updatedAt").exists());

        mockMvc.perform(get("/api/v1/instruments/{instrumentCode}", "API-BOND-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.instrumentCode").value("API-BOND-001"))
                .andExpect(jsonPath("$.issuerName").value("Alpha Financial Corporation"));
    }

    @Test
    void shouldListActiveInstrumentsThroughHttpEndpoint() throws Exception {
        mockMvc.perform(post("/api/v1/instruments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(validRequest("API-BOND-LIST-001")))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/instruments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.instrumentCode == 'API-BOND-LIST-001')]").exists());
    }

    @Test
    void shouldRejectInstrumentCreationWhenRequiredFieldsAreMissing() throws Exception {
        String invalidRequest = """
                {
                    "instrumentCode": "API-BOND-INVALID-001",
                    "issuerCode": "ISSUER-ALPHA",
                    "issuerName": "",
                    "sector": "FINANCIALS",
                    "creditRating": "AAA",
                    "currency": "INR",
                    "faceValue": 1000.0000,
                    "couponRate": 0.07500000,
                    "couponFrequency": "SEMIANNUAL",
                    "issueDate": "2025-01-01",
                    "maturityDate": "2030-01-01",
                    "dayCountConvention": "ACT_365"
                }
                """;

        mockMvc.perform(post("/api/v1/instruments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.issuerName").exists());
    }

    @Test
    void shouldRejectInstrumentCreationWithInvalidInstrumentCode() throws Exception {
        mockMvc.perform(post("/api/v1/instruments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(validRequest("INVALID@BOND")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.instrumentCode").exists());
    }

    @Test
    void shouldRejectInstrumentCreationWhenFaceValueIsNotPositive() throws Exception {
        String invalidRequest = validRequest("API-BOND-FACE-001")
                .replace("1000.0000", "0.0000");

        mockMvc.perform(post("/api/v1/instruments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.faceValue").exists());
    }

    @Test
    void shouldRejectInstrumentCreationWhenMaturityDatePrecedesIssueDate() throws Exception {
        String invalidRequest = validRequest("API-BOND-DATES-001")
                .replace("2030-01-01", "2024-01-01");

        mockMvc.perform(post("/api/v1/instruments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidRequest))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectInstrumentCreationWhenInstrumentCodeAlreadyExists() throws Exception {
        String request = validRequest("API-BOND-DUPLICATE-001");

        mockMvc.perform(post("/api/v1/instruments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/instruments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void shouldReturnNotFoundForUnknownInstrumentCode() throws Exception {
        mockMvc.perform(get("/api/v1/instruments/{instrumentCode}", "UNKNOWN-BOND-001"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").exists());
    }
}