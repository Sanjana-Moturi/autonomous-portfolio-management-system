package com.portfolio.allocation.application.service;

import com.portfolio.allocation.domain.service.BondDurationCalculator;
import com.portfolio.allocation.domain.service.InstrumentAllocationEligibilityService;
import com.portfolio.allocation.domain.service.InstrumentAllocationEligibilityService.AllocationEligibilityDecision;
import com.portfolio.allocation.domain.service.InstrumentEligibilityPolicy.InstrumentRestriction;
import com.portfolio.client.domain.model.ClientStatus;
import com.portfolio.client.infrastructure.persistence.repository.ClientInvestmentProfileRepository;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.client.infrastructure.persistence.repository.ClientRestrictionRepository;
import com.portfolio.instrument.domain.model.FinancialInstrument;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.market.domain.model.MarketQuote;
import com.portfolio.market.infrastructure.persistence.repository.MarketQuoteRepository;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AllocationCandidateLoader {

    private final ClientRepository clientRepository;
    private final ClientInvestmentProfileRepository profileRepository;
    private final ClientRestrictionRepository restrictionRepository;
    private final PortfolioRepository portfolioRepository;
    private final FinancialInstrumentRepository instrumentRepository;
    private final MarketQuoteRepository marketQuoteRepository;
    private final InstrumentAllocationEligibilityService eligibilityService;
    private final BondDurationCalculator bondDurationCalculator;

    public AllocationCandidateLoader(
            ClientRepository clientRepository,
            ClientInvestmentProfileRepository profileRepository,
            ClientRestrictionRepository restrictionRepository,
            PortfolioRepository portfolioRepository,
            FinancialInstrumentRepository instrumentRepository,
            MarketQuoteRepository marketQuoteRepository,
            InstrumentAllocationEligibilityService eligibilityService,
            BondDurationCalculator bondDurationCalculator
    ) {
        this.clientRepository = Objects.requireNonNull(clientRepository);
        this.profileRepository = Objects.requireNonNull(profileRepository);
        this.restrictionRepository = Objects.requireNonNull(restrictionRepository);
        this.portfolioRepository = Objects.requireNonNull(portfolioRepository);
        this.instrumentRepository = Objects.requireNonNull(instrumentRepository);
        this.marketQuoteRepository = Objects.requireNonNull(marketQuoteRepository);
        this.eligibilityService = Objects.requireNonNull(eligibilityService);
        this.bondDurationCalculator = Objects.requireNonNull(bondDurationCalculator);
    }

    @Transactional(readOnly = true)
    public List<PortfolioAllocationCandidates> load(LocalDate asOfDate) {
        return loadInternal(asOfDate, null);
    }

    @Transactional(readOnly = true)
    public List<PortfolioAllocationCandidates> load(
            LocalDate asOfDate,
            UUID simulationRunId
    ) {
        Objects.requireNonNull(simulationRunId, "Simulation run ID is required");
        return loadInternal(asOfDate, simulationRunId);
    }

    private List<PortfolioAllocationCandidates> loadInternal(
            LocalDate asOfDate,
            UUID simulationRunId
    ) {
        Objects.requireNonNull(asOfDate, "Allocation date is required");

        var clients = clientRepository.findAllByStatus(ClientStatus.ACTIVE);

        if (clients.isEmpty()) {
            return List.of();
        }

        List<UUID> clientIds = clients.stream()
                .map(client -> client.getId())
                .toList();

        var profiles = profileRepository.findAllByClientIdIn(clientIds)
                .stream()
                .collect(Collectors.toMap(
                        profile -> profile.getClient().getId(),
                        Function.identity()
                ));

        for (UUID clientId : clientIds) {
            if (!profiles.containsKey(clientId)) {
                throw new IllegalStateException(
                        "Investment profile is missing for active client: "
                                + clientId);
            }
        }

        var portfolios = portfolioRepository.findAllByStatusAndClientIdIn(
                PortfolioStatus.ACTIVE,
                clientIds
        );

        if (portfolios.isEmpty()) {
            return List.of();
        }

        for (var portfolio : portfolios) {
            var profile = profiles.get(portfolio.getClientId());

            if (profile == null) {
                throw new IllegalStateException(
                        "Investment profile is missing for portfolio: "
                                + portfolio.getId());
            }

            if (!portfolio.getBaseCurrency().equals(profile.getBaseCurrency())) {
                throw new IllegalStateException(
                        "Portfolio and investment profile currency mismatch: "
                                + portfolio.getId());
            }
        }

        var restrictionsByClient = restrictionRepository
                .findAllByClient_IdIn(clientIds)
                .stream()
                .collect(Collectors.groupingBy(
                        restriction -> restriction.getClient().getId(),
                        Collectors.mapping(
                                restriction -> new InstrumentRestriction(
                                        restriction.getRestrictionType(),
                                        restriction.getRestrictionValue()
                                ),
                                Collectors.toList()
                        )
                ));

        List<FinancialInstrument> instruments =
                instrumentRepository.findAllByActiveTrue()
                        .stream()
                        .map(entity -> entity.toDomain())
                        .toList();

        Map<UUID, DurationEvaluation> durationsByInstrument =
                evaluateDurations(instruments, asOfDate, simulationRunId);

        List<PortfolioAllocationCandidates> results = new ArrayList<>();

        for (var portfolio : portfolios) {
            var profile = profiles.get(portfolio.getClientId());

            List<InstrumentRestriction> clientRestrictions =
                    restrictionsByClient.getOrDefault(
                            portfolio.getClientId(),
                            List.of()
                    );

            List<InstrumentCandidate> candidates = instruments.stream()
                    .map(instrument -> {
                        AllocationEligibilityDecision decision =
                                eligibilityService.evaluate(
                                        instrument,
                                        profile.getBaseCurrency(),
                                        asOfDate,
                                        clientRestrictions,
                                        profile.getRiskTolerance()
                                );

                        List<String> reasons =
                                new ArrayList<>(decision.reasons());

                        DurationEvaluation durationEvaluation =
                                durationsByInstrument.get(instrument.getId());

                        if (durationEvaluation == null) {
                            throw new IllegalStateException(
                                    "Duration evaluation is missing for instrument: "
                                            + instrument.getId());
                        }

                        if (durationEvaluation.rejectionReason() != null) {
                            reasons.add(durationEvaluation.rejectionReason());
                        } else {
                            BigDecimal maximumDuration =
                                    Objects.requireNonNull(
                                            profile.getMaxDurationYears(),
                                            "Client maximum duration is required"
                                    );

                            if (durationEvaluation.durationYears()
                                    .compareTo(maximumDuration) > 0) {
                                reasons.add("MAXIMUM_DURATION_EXCEEDED");
                            }
                        }

                        return new InstrumentCandidate(
                                instrument.getId(),
                                instrument.getInstrumentCode(),
                                reasons.isEmpty(),
                                reasons
                        );
                    })
                    .toList();

            results.add(new PortfolioAllocationCandidates(
                    portfolio.getId(),
                    portfolio.getClientId(),
                    portfolio.getBaseCurrency(),
                    candidates
            ));
        }

        return List.copyOf(results);
    }

    private Map<UUID, DurationEvaluation> evaluateDurations(
            List<FinancialInstrument> instruments,
            LocalDate asOfDate,
            UUID simulationRunId
    ) {
        Instant cutoff = asOfDate.plusDays(1)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .minusNanos(1);

        return instruments.stream()
                .collect(Collectors.toMap(
                        FinancialInstrument::getId,
                        instrument -> evaluateDuration(
                                instrument,
                                asOfDate,
                                cutoff,
                                simulationRunId
                        )
                ));
    }

    private DurationEvaluation evaluateDuration(
            FinancialInstrument instrument,
            LocalDate asOfDate,
            Instant cutoff,
            UUID simulationRunId
    ) {
        Optional<MarketQuote> quote = findQuote(
                instrument.getId(),
                cutoff,
                simulationRunId
        ).map(entity -> entity.toDomain());

        if (quote.isEmpty()) {
            return DurationEvaluation.rejected("MARKET_QUOTE_UNAVAILABLE");
        }

        if (quote.get().getYieldToMaturity() == null) {
            return DurationEvaluation.rejected(
                    "YIELD_TO_MATURITY_UNAVAILABLE");
        }

        try {
            BigDecimal durationYears = bondDurationCalculator.calculate(
                    instrument,
                    quote.get(),
                    asOfDate
            );

            return DurationEvaluation.accepted(durationYears);
        } catch (IllegalArgumentException exception) {
            return DurationEvaluation.rejected("BOND_DURATION_UNAVAILABLE");
        }
    }

    private Optional<com.portfolio.market.infrastructure.persistence.entity.MarketQuoteEntity>
    findQuote(
            UUID instrumentId,
            Instant cutoff,
            UUID simulationRunId
    ) {
        if (simulationRunId != null) {
            return marketQuoteRepository
                    .findFirstBySimulationRunIdAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                            simulationRunId,
                            instrumentId,
                            cutoff
                    );
        }

        return marketQuoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        instrumentId,
                        cutoff
                );
    }

    private record DurationEvaluation(
            BigDecimal durationYears,
            String rejectionReason
    ) {
        private static DurationEvaluation accepted(BigDecimal durationYears) {
            return new DurationEvaluation(
                    Objects.requireNonNull(durationYears),
                    null
            );
        }

        private static DurationEvaluation rejected(String reason) {
            return new DurationEvaluation(
                    null,
                    Objects.requireNonNull(reason)
            );
        }
    }

    public record PortfolioAllocationCandidates(
            UUID portfolioId,
            UUID clientId,
            String baseCurrency,
            List<InstrumentCandidate> instruments
    ) {
        public PortfolioAllocationCandidates {
            Objects.requireNonNull(portfolioId);
            Objects.requireNonNull(clientId);
            Objects.requireNonNull(baseCurrency);
            instruments = List.copyOf(
                    Objects.requireNonNull(instruments));
        }
    }

    public record InstrumentCandidate(
            UUID instrumentId,
            String instrumentCode,
            boolean eligible,
            List<String> reasons
    ) {
        public InstrumentCandidate {
            Objects.requireNonNull(instrumentId);
            Objects.requireNonNull(instrumentCode);
            reasons = List.copyOf(Objects.requireNonNull(reasons));

            if (eligible != reasons.isEmpty()) {
                throw new IllegalArgumentException(
                        "Candidate eligibility must agree with its reasons");
            }
        }
    }
}