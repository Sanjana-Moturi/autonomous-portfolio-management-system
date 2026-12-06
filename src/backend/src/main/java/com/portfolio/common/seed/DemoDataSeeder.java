package com.portfolio.common.seed;

import com.portfolio.client.application.ClientApplicationService;
import com.portfolio.client.application.command.CreateClientCommand;
import com.portfolio.client.application.command.CreateClientCommand.RestrictionInput;
import com.portfolio.client.domain.model.InvestmentObjective;
import com.portfolio.client.domain.model.RestrictionType;
import com.portfolio.client.domain.model.RiskTolerance;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.instrument.application.InstrumentApplicationService;
import com.portfolio.instrument.application.command.CreateInstrumentCommand;
import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;
import com.portfolio.portfolio.application.command.CreatePortfolioCommand;
import com.portfolio.portfolio.application.service.PortfolioApplicationService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Seeds reference data for evaluation. Idempotent: does nothing if clients exist. */
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DemoDataSeeder implements CommandLineRunner {

    private final ClientRepository clientRepository;
    private final ClientApplicationService clientService;
    private final PortfolioApplicationService portfolioService;
    private final InstrumentApplicationService instrumentService;

    public DemoDataSeeder(ClientRepository clientRepository,
                          ClientApplicationService clientService,
                          PortfolioApplicationService portfolioService,
                          InstrumentApplicationService instrumentService) {
        this.clientRepository = clientRepository;
        this.clientService = clientService;
        this.portfolioService = portfolioService;
        this.instrumentService = instrumentService;
    }

    @Override
    public void run(String... args) {
        if (clientRepository.count() > 0) {
            return;
        }

        // All maturities fall after the longest simulated horizon (730 days from 2026-01-01).
        bond("SIM-BOND-001", "ISSUER-A", "Issuer A", "FINANCIALS", "AAA", "7.50", LocalDate.of(2031, 1, 1));
        bond("SIM-BOND-002", "ISSUER-B", "Issuer B", "GOVERNMENT", "AAA", "7.00", LocalDate.of(2029, 6, 1));
        bond("SIM-BOND-003", "ISSUER-C", "Issuer C", "INFRASTRUCTURE", "AAA", "7.80", LocalDate.of(2030, 3, 1));
        bond("SIM-BOND-004", "ISSUER-D", "Issuer D", "ENERGY", "AA", "8.10", LocalDate.of(2029, 9, 1));
        bond("SIM-BOND-005", "ISSUER-E", "Issuer E", "TECHNOLOGY", "AA-", "8.30", LocalDate.of(2030, 12, 1));
        bond("SIM-BOND-006", "ISSUER-F", "Issuer F", "UTILITIES", "A+", "8.60", LocalDate.of(2028, 6, 1));
        bond("SIM-BOND-007", "ISSUER-G", "Issuer G", "MANUFACTURING", "A", "8.90", LocalDate.of(2032, 3, 1));
        bond("SIM-BOND-008", "ISSUER-H", "Issuer H", "CONSUMER", "A-", "9.20", LocalDate.of(2029, 3, 1));
        bond("SIM-BOND-009", "ISSUER-I", "Issuer I", "FINANCIALS", "BBB+", "9.60", LocalDate.of(2030, 9, 1));
        bond("SIM-BOND-010", "ISSUER-J", "Issuer J", "ENERGY", "BBB", "10.10", LocalDate.of(2033, 6, 1));
        bond("SIM-BOND-011", "ISSUER-K", "Issuer K", "INFRASTRUCTURE", "BBB-", "10.60", LocalDate.of(2034, 1, 1));
        bond("SIM-BOND-012", "ISSUER-L", "Issuer L", "GOVERNMENT", "AAA", "6.90", LocalDate.of(2028, 12, 1));

        RiskTolerance[] tolerances = RiskTolerance.values();
        InvestmentObjective[] objectives = InvestmentObjective.values();

        for (int i = 1; i <= 50; i++) {
            RiskTolerance tolerance = tolerances[i % tolerances.length];
            InvestmentObjective objective = objectives[i % objectives.length];
            String code = String.format("CLIENT-%03d", i);

            var client = clientService.createClient(new CreateClientCommand(
                    code, "Client " + i, tolerance, objective, 3650, "INR",
                    new BigDecimal(50000 + 25000 * (i % 4)),
                    new BigDecimal(10 + 5 * (i % 4)),
                    new BigDecimal(5 + 5 * (i % 3)),
                    new BigDecimal(30 + 5 * (i % 3)),
                    new BigDecimal(50 + 5 * (i % 3)),
                    new BigDecimal("10"),
                    restrictionsFor(i)));

            portfolioService.createPortfolio(new CreatePortfolioCommand(
                    String.format("PF-%03d", i), client.id(), "Portfolio " + i,
                    "INR", new BigDecimal(500000 + 50000 * (i % 11))));
        }
    }

    /** Deterministic restriction mix so suitability rules are exercised in real runs. */
    private static List<RestrictionInput> restrictionsFor(int i) {
        List<RestrictionInput> list = new ArrayList<>();
        if (i % 5 == 0) {
            list.add(new RestrictionInput(RestrictionType.SECTOR, "ENERGY"));
        }
        if (i % 7 == 0) {
            list.add(new RestrictionInput(RestrictionType.ISSUER, "ISSUER-I"));
        }
        if (i % 11 == 0) {
            list.add(new RestrictionInput(RestrictionType.INSTRUMENT, "SIM-BOND-011"));
        }
        return list;
    }

    private void bond(String code, String issuer, String name, String sector,
                      String rating, String coupon, LocalDate maturity) {
        instrumentService.createInstrument(new CreateInstrumentCommand(
                code, issuer, name, sector, CreditRating.fromCode(rating), "INR",
                new BigDecimal("1000"), new BigDecimal(coupon), CouponFrequency.SEMIANNUAL,
                LocalDate.of(2024, 1, 1), maturity, DayCountConvention.ACT_ACT));
    }
}