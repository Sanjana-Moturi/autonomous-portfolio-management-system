
package com.portfolio.common.api;

import com.portfolio.risk.domain.exception.PortfolioValuationException;
import com.portfolio.compliance.application.exception.ComplianceEvaluationException;
import com.portfolio.trading.application.exception.IdempotencyConflictException;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler =
            new GlobalExceptionHandler();

    @Test
    void shouldReturnUnprocessableEntityForPortfolioValuationFailure() {
        PortfolioValuationException exception =
                new PortfolioValuationException(
                        "Market quote not found for instrument: BOND-001"
                );

        HttpServletRequest request = mock(HttpServletRequest.class);

        when(request.getRequestURI())
                .thenReturn("/api/v1/portfolios/valuation");

        ResponseEntity<ApiErrorResponse> response =
                handler.handlePortfolioValuation(exception, request);

        assertEquals(
                HttpStatus.UNPROCESSABLE_ENTITY,
                response.getStatusCode()
        );

        assertEquals(422, response.getBody().status());

        assertEquals(
                "Market quote not found for instrument: BOND-001",
                response.getBody().message()
        );

        assertEquals(
                "/api/v1/portfolios/valuation",
                response.getBody().path()
        );

        assertEquals(Map.of(), response.getBody().validationErrors());
    }

    @Test
    void shouldReturnUnprocessableEntityForComplianceEvaluationFailure() {
        ComplianceEvaluationException exception =
                new ComplianceEvaluationException(
                        "Client suitability profile is missing"
                );

        HttpServletRequest request = mock(HttpServletRequest.class);

        when(request.getRequestURI())
                .thenReturn("/api/v1/compliance/evaluate");

        ResponseEntity<ApiErrorResponse> response =
                handler.handleComplianceEvaluation(exception, request);

        assertEquals(
                HttpStatus.UNPROCESSABLE_ENTITY,
                response.getStatusCode()
        );

        assertEquals(422, response.getBody().status());

        assertEquals(
                "Client suitability profile is missing",
                response.getBody().message()
        );

        assertEquals(
                "/api/v1/compliance/evaluate",
                response.getBody().path()
        );

        assertEquals(Map.of(), response.getBody().validationErrors());
    }
    @Test
    void shouldReturnConflictForIdempotencyKeyReuse() {
        IdempotencyConflictException exception =
                new IdempotencyConflictException("request-001");

        HttpServletRequest request = mock(HttpServletRequest.class);

        when(request.getRequestURI())
                .thenReturn("/api/v1/trades");

        ResponseEntity<ApiErrorResponse> response =
                handler.handleIdempotencyConflict(exception, request);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(409, response.getBody().status());

        assertEquals(
                "Idempotency key 'request-001' has already been used for a different trade request",
                response.getBody().message()
        );

        assertEquals("/api/v1/trades", response.getBody().path());
        assertEquals(Map.of(), response.getBody().validationErrors());
    }

    @Test
    void shouldReturnBadRequestForMissingRequiredHeader() {
        MissingRequestHeaderException exception =
                new MissingRequestHeaderException("Idempotency-Key", null);

        HttpServletRequest request = mock(HttpServletRequest.class);

        when(request.getRequestURI())
                .thenReturn("/api/v1/trades");

        ResponseEntity<ApiErrorResponse> response =
                handler.handleMissingRequestHeader(exception, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(400, response.getBody().status());

        assertEquals(
                "Required request header 'Idempotency-Key' is missing",
                response.getBody().message()
        );

        assertEquals("/api/v1/trades", response.getBody().path());
        assertEquals(Map.of(), response.getBody().validationErrors());
    }
}