package com.portfolio.risk.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PortfolioExposureTest {

    @Test
    void shouldIdentifyLargestIssuerExposure() {
        PortfolioExposure exposure = new PortfolioExposure(
                List.of(
                        ExposureMetric.calculate(
                                "ISSUER-001",
                                new BigDecimal("30000"),
                                new BigDecimal("100000")
                        ),
                        ExposureMetric.calculate(
                                "ISSUER-002",
                                new BigDecimal("15000"),
                                new BigDecimal("100000")
                        )
                ),
                List.of()
        );

        assertEquals(
                new BigDecimal("30.000000"),
                exposure.largestIssuerExposurePercentage()
        );
    }

    @Test
    void shouldIdentifyLargestSectorExposure() {
        PortfolioExposure exposure = new PortfolioExposure(
                List.of(),
                List.of(
                        ExposureMetric.calculate(
                                "BANKING",
                                new BigDecimal("25000"),
                                new BigDecimal("100000")
                        ),
                        ExposureMetric.calculate(
                                "GOVERNMENT",
                                new BigDecimal("50000"),
                                new BigDecimal("100000")
                        )
                )
        );

        assertEquals(
                new BigDecimal("50.000000"),
                exposure.largestSectorExposurePercentage()
        );
    }

    @Test
    void shouldReturnZeroWhenThereAreNoExposures() {
        PortfolioExposure exposure = new PortfolioExposure(
                List.of(),
                List.of()
        );

        assertEquals(
                BigDecimal.ZERO,
                exposure.largestIssuerExposurePercentage()
        );

        assertEquals(
                BigDecimal.ZERO,
                exposure.largestSectorExposurePercentage()
        );
    }

    @Test
    void shouldDefensivelyCopyExposureLists() {
        java.util.ArrayList<ExposureMetric> issuers =
                new java.util.ArrayList<>();

        issuers.add(
                ExposureMetric.calculate(
                        "ISSUER-001",
                        new BigDecimal("10000"),
                        new BigDecimal("100000")
                )
        );

        PortfolioExposure exposure = new PortfolioExposure(
                issuers,
                List.of()
        );

        issuers.clear();

        assertEquals(1, exposure.issuerExposures().size());
    }
}