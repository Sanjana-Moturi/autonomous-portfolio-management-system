package com.portfolio.common.seed;

import com.portfolio.client.application.ClientApplicationService;
import com.portfolio.client.application.command.CreateClientCommand;
import com.portfolio.client.domain.model.InvestmentObjective;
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

        bond("SIM-BOND-001", "ISSUER-A", "Issuer A", "FINANCIALS", "7.50", LocalDate.of(2031, 1, 1));
        bond("SIM-BOND-002", "ISSUER-B", "Issuer B", "GOVERNMENT", "7.00", LocalDate.of(2029, 6, 1));
        bond("SIM-BOND-003", "ISSUER-C", "Issuer C", "INFRASTRUCTURE", "7.80", LocalDate.of(2030, 3, 1));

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
                    List.of()));

            portfolioService.createPortfolio(new CreatePortfolioCommand(
                    String.format("PF-%03d", i), client.id(), "Portfolio " + i,
                    "INR", new BigDecimal(500000 + 50000 * (i % 11))));
        }
    }

    private void bond(String code, String issuer, String name, String sector,
                      String coupon, LocalDate maturity) {
        instrumentService.createInstrument(new CreateInstrumentCommand(
                code, issuer, name, sector, CreditRating.fromCode("AAA"), "INR",
                new BigDecimal("1000"), new BigDecimal(coupon), CouponFrequency.SEMIANNUAL,
                LocalDate.of(2024, 1, 1), maturity, DayCountConvention.ACT_ACT));
    }
}