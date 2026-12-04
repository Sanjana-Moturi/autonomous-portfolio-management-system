package com.portfolio.client.api;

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
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.containers.PostgreSQLContainer;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@Testcontainers
class ClientControllerIntegrationTest {

        @Container
        static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16.6-alpine")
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

        @Test
        void shouldCreateClientAndRetrieveItThroughHttpEndpoints() throws Exception {
                String requestBody = """
                                {
                                    "clientCode": "API-CLIENT-001",
                                    "displayName": "API Integration Client",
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
                                    "restrictions": [
                                        {
                                            "type": "ISSUER",
                                            "value": "ISSUER-ALPHA"
                                        }
                                    ]
                                }
                                """;

                String responseBody = mockMvc.perform(post("/api/v1/clients")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.clientCode").value("API-CLIENT-001"))
                                .andExpect(jsonPath("$.displayName")
                                                .value("API Integration Client"))
                                .andExpect(jsonPath("$.status").value("ACTIVE"))
                                .andExpect(jsonPath("$.investmentProfile.riskTolerance")
                                                .value("MODERATE"))
                                .andExpect(jsonPath("$.restrictions.length()").value(1))
                                .andExpect(jsonPath("$.restrictions[0].value")
                                                .value("ISSUER-ALPHA"))
                                .andReturn()
                                .getResponse()
                                .getContentAsString();

                JsonNode createdClient = objectMapper.readTree(responseBody);
                String clientId = createdClient.get("id").asText();

                mockMvc.perform(get("/api/v1/clients/{clientId}", clientId))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").value(clientId))
                                .andExpect(jsonPath("$.clientCode").value("API-CLIENT-001"))
                                .andExpect(jsonPath("$.displayName")
                                                .value("API Integration Client"))
                                .andExpect(jsonPath("$.restrictions.length()").value(1));
        }

        @Test
        void shouldUpdateClientDisplayNameThroughHttpEndpoint() throws Exception {
                String createRequest = """
                                {
                                    "clientCode": "API-CLIENT-UPDATE-001",
                                    "displayName": "Original Client Name",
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
                                """;

                String response = mockMvc.perform(post("/api/v1/clients")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(createRequest))
                                .andExpect(status().isCreated())
                                .andReturn()
                                .getResponse()
                                .getContentAsString();

                String clientId = objectMapper.readTree(response).get("id").asText();

                String updateRequest = """
                                {
                                    "displayName": "Updated Client Name"
                                }
                                """;

                mockMvc.perform(patch("/api/v1/clients/{clientId}/display-name", clientId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(updateRequest))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.displayName").value("Updated Client Name"));

                mockMvc.perform(get("/api/v1/clients/{clientId}", clientId))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.displayName").value("Updated Client Name"));
        }

        @Test
        void shouldUpdateClientStatusThroughHttpEndpoint() throws Exception {
                String createRequest = """
                                {
                                    "clientCode": "API-CLIENT-STATUS-001",
                                    "displayName": "Status Test Client",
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
                                """;

                String response = mockMvc.perform(post("/api/v1/clients")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(createRequest))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.status").value("ACTIVE"))
                                .andReturn()
                                .getResponse()
                                .getContentAsString();

                String clientId = objectMapper.readTree(response).get("id").asText();

                String updateRequest = """
                                {
                                    "status": "SUSPENDED"
                                }
                                """;

                mockMvc.perform(patch("/api/v1/clients/{clientId}/status", clientId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(updateRequest))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.status").value("SUSPENDED"));

                mockMvc.perform(get("/api/v1/clients/{clientId}", clientId))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.status").value("SUSPENDED"));
        }

        @Test
        void shouldRejectClientCreationWhenRequiredFieldsAreMissing() throws Exception {
                String invalidRequest = """
                                {
                                    "clientCode": "API-CLIENT-INVALID-001",
                                    "displayName": "",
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
                                """;

                mockMvc.perform(post("/api/v1/clients")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(invalidRequest))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.validationErrors.displayName").exists());
        }

        @Test
        void shouldRejectClientCreationWithInvalidClientCode() throws Exception {
                String invalidRequest = """
                                {
                                    "clientCode": "API@CLIENT",
                                    "displayName": "Invalid Code Client",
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
                                """;

                mockMvc.perform(post("/api/v1/clients")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(invalidRequest))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.validationErrors.clientCode").exists());
        }

        @Test
        void shouldRejectClientCreationWhenPercentageExceedsMaximum() throws Exception {
                String invalidRequest = """
                                {
                                    "clientCode": "API-CLIENT-PERCENTAGE-001",
                                    "displayName": "Invalid Percentage Client",
                                    "riskTolerance": "MODERATE",
                                    "investmentObjective": "INCOME",
                                    "investmentHorizonDays": 1825,
                                    "baseCurrency": "INR",
                                    "liquidityReserve": 100000.0000,
                                    "maxDrawdownPct": 105.00000,
                                    "minimumCashPct": 10.00000,
                                    "maxSingleIssuerExposurePct": 20.00000,
                                    "maxSectorExposurePct": 35.00000,
                                    "maxDurationYears": 6.00000,
                                    "restrictions": []
                                }
                                """;

                mockMvc.perform(post("/api/v1/clients")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(invalidRequest))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.validationErrors.maxDrawdownPct").exists());
        }

        @Test
        void shouldRejectClientCreationWhenInvestmentHorizonIsZero() throws Exception {
                String invalidRequest = """
                                {
                                    "clientCode": "API-CLIENT-HORIZON-001",
                                    "displayName": "Invalid Horizon Client",
                                    "riskTolerance": "MODERATE",
                                    "investmentObjective": "INCOME",
                                    "investmentHorizonDays": 0,
                                    "baseCurrency": "INR",
                                    "liquidityReserve": 100000.0000,
                                    "maxDrawdownPct": 15.00000,
                                    "minimumCashPct": 10.00000,
                                    "maxSingleIssuerExposurePct": 20.00000,
                                    "maxSectorExposurePct": 35.00000,
                                    "maxDurationYears": 6.00000,
                                    "restrictions": []
                                }
                                """;

                mockMvc.perform(post("/api/v1/clients")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(invalidRequest))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.validationErrors.investmentHorizonDays").exists());
        }

        @Test
        void shouldRejectClientCreationWhenRestrictionValueIsBlank() throws Exception {
                String invalidRequest = """
                                {
                                    "clientCode": "API-CLIENT-RESTRICTION-001",
                                    "displayName": "Invalid Restriction Client",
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
                                    "restrictions": [
                                        {
                                            "type": "ISSUER",
                                            "value": "   "
                                        }
                                    ]
                                }
                                """;

                mockMvc.perform(post("/api/v1/clients")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(invalidRequest))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.validationErrors['restrictions[0].value']").exists());
        }

        @Test
        void shouldRejectClientCreationWhenClientCodeAlreadyExists() throws Exception {
                String requestBody = """
                                {
                                    "clientCode": "API-CLIENT-DUPLICATE-001",
                                    "displayName": "Duplicate Test Client",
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
                                """;

                mockMvc.perform(post("/api/v1/clients")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody))
                                .andExpect(status().isCreated());

                mockMvc.perform(post("/api/v1/clients")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.message").exists());
        }

        @Test
        void shouldRejectReactivationOfClosedClientThroughHttpEndpoint() throws Exception {
                String createRequest = """
                                {
                                    "clientCode": "API-CLIENT-CLOSED-001",
                                    "displayName": "Closed Client Test",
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
                                """;

                String response = mockMvc.perform(post("/api/v1/clients")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(createRequest))
                                .andExpect(status().isCreated())
                                .andReturn()
                                .getResponse()
                                .getContentAsString();

                String clientId = objectMapper.readTree(response).get("id").asText();

                mockMvc.perform(patch("/api/v1/clients/{clientId}/status", clientId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                    "status": "CLOSED"
                                                }
                                                """))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.status").value("CLOSED"));

                mockMvc.perform(patch("/api/v1/clients/{clientId}/status", clientId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                    "status": "ACTIVE"
                                                }
                                                """))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.message")
                                                .value("A closed client cannot change status"));

                mockMvc.perform(get("/api/v1/clients/{clientId}", clientId))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.status").value("CLOSED"));
        }
}