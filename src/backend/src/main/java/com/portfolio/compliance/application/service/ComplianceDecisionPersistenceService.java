package com.portfolio.compliance.application.service;

import com.portfolio.compliance.domain.model.ComplianceDecision;
import com.portfolio.compliance.domain.model.ComplianceViolation;
import com.portfolio.compliance.domain.model.TradeProposal;
import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.compliance.infrastructure.persistence.entity.ComplianceDecisionEntity;
import com.portfolio.compliance.infrastructure.persistence.entity.ComplianceViolationEntity;
import com.portfolio.compliance.infrastructure.persistence.repository.ComplianceDecisionRepository;
import com.portfolio.compliance.infrastructure.persistence.repository.ComplianceViolationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
public class ComplianceDecisionPersistenceService {

    private final ComplianceDecisionRepository decisionRepository;
    private final ComplianceViolationRepository violationRepository;

    public ComplianceDecisionPersistenceService(
            ComplianceDecisionRepository decisionRepository,
            ComplianceViolationRepository violationRepository
    ) {
        this.decisionRepository = decisionRepository;
        this.violationRepository = violationRepository;
    }

    @Transactional
    public ComplianceDecision save(
            TradeProposal proposal,
            UUID clientId,
            ComplianceDecision decision
    ) {
        Objects.requireNonNull(proposal, "Trade proposal is required");
        Objects.requireNonNull(clientId, "Client ID is required");
        Objects.requireNonNull(decision, "Compliance decision is required");

        ComplianceDecisionEntity decisionEntity =
                decisionRepository.saveAndFlush(
                        ComplianceDecisionEntity.fromDomain(
                                proposal,
                                clientId,
                                decision
                        )
                );

        List<ComplianceViolationEntity> violationEntities =
                decision.violations()
                        .stream()
                        .map(violation ->
                                ComplianceViolationEntity.fromDomain(
                                        decisionEntity.getId(),
                                        violation
                                )
                        )
                        .toList();

        if (!violationEntities.isEmpty()) {
            violationRepository.saveAllAndFlush(violationEntities);
        }

        return decision;
    }

    @Transactional(readOnly = true)
    public List<ComplianceDecision> findAll() {
        return decisionRepository.findAll(
                        Sort.by(Sort.Direction.DESC, "evaluatedAt")
                )
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<ComplianceDecision> findById(UUID decisionId) {
        Objects.requireNonNull(decisionId, "Decision ID is required");

        return decisionRepository.findById(decisionId)
                .map(this::toDomain);
    }

    @Transactional(readOnly = true)
    public List<ComplianceDecision> findByPortfolioId(UUID portfolioId) {
        Objects.requireNonNull(portfolioId, "Portfolio ID is required");

        return decisionRepository
                .findAllByPortfolioIdOrderByEvaluatedAtDescIdDesc(portfolioId)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ComplianceDecision> findByClientId(UUID clientId) {
        Objects.requireNonNull(clientId, "Client ID is required");

        return decisionRepository
                .findAllByClientIdOrderByEvaluatedAtDescIdDesc(clientId)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ComplianceDecision> findByInstrumentId(UUID instrumentId) {
        Objects.requireNonNull(instrumentId, "Instrument ID is required");

        return decisionRepository
                .findAllByInstrumentIdOrderByEvaluatedAtDescIdDesc(instrumentId)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ComplianceDecisionDetails> findAllDetails() {
        return decisionRepository.findAll(
                        Sort.by(Sort.Direction.DESC, "evaluatedAt")
                )
                .stream()
                .map(this::toDetails)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<ComplianceDecisionDetails> findAllDetails(
            Pageable pageable
    ) {
        return decisionRepository
                .findAllByOrderByEvaluatedAtDescIdDesc(pageable)
                .map(this::toDetails);
    }

    @Transactional(readOnly = true)
    public Optional<ComplianceDecisionDetails> findDetailsById(UUID decisionId) {
        Objects.requireNonNull(decisionId, "Decision ID is required");

        return decisionRepository.findById(decisionId)
                .map(this::toDetails);
    }

    @Transactional(readOnly = true)
    public List<ComplianceDecisionDetails> findDetailsByPortfolioId(
            UUID portfolioId
    ) {
        Objects.requireNonNull(portfolioId, "Portfolio ID is required");

        return decisionRepository
                .findAllByPortfolioIdOrderByEvaluatedAtDescIdDesc(portfolioId)
                .stream()
                .map(this::toDetails)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<ComplianceDecisionDetails> findDetailsByPortfolioId(
            UUID portfolioId,
            Pageable pageable
    ) {
        Objects.requireNonNull(portfolioId, "Portfolio ID is required");

        return decisionRepository
                .findAllByPortfolioIdOrderByEvaluatedAtDescIdDesc(
                        portfolioId,
                        pageable
                )
                .map(this::toDetails);
    }

    @Transactional(readOnly = true)
    public List<ComplianceDecisionDetails> findDetailsByClientId(UUID clientId) {
        Objects.requireNonNull(clientId, "Client ID is required");

        return decisionRepository
                .findAllByClientIdOrderByEvaluatedAtDescIdDesc(clientId)
                .stream()
                .map(this::toDetails)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<ComplianceDecisionDetails> findDetailsByClientId(
            UUID clientId,
            Pageable pageable
    ) {
        Objects.requireNonNull(clientId, "Client ID is required");

        return decisionRepository
                .findAllByClientIdOrderByEvaluatedAtDescIdDesc(
                        clientId,
                        pageable
                )
                .map(this::toDetails);
    }

    @Transactional(readOnly = true)
    public List<ComplianceDecisionDetails> findDetailsByInstrumentId(
            UUID instrumentId
    ) {
        Objects.requireNonNull(instrumentId, "Instrument ID is required");

        return decisionRepository
                .findAllByInstrumentIdOrderByEvaluatedAtDescIdDesc(instrumentId)
                .stream()
                .map(this::toDetails)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<ComplianceDecisionDetails> findDetailsByInstrumentId(
            UUID instrumentId,
            Pageable pageable
    ) {
        Objects.requireNonNull(instrumentId, "Instrument ID is required");

        return decisionRepository
                .findAllByInstrumentIdOrderByEvaluatedAtDescIdDesc(
                        instrumentId,
                        pageable
                )
                .map(this::toDetails);
    }

    private ComplianceDecisionDetails toDetails(
            ComplianceDecisionEntity entity
    ) {
        return new ComplianceDecisionDetails(
                toDomain(entity),
                entity.getClientId(),
                entity.getInstrumentId(),
                entity.getTradeSide(),
                entity.getQuantity(),
                entity.getProposedPrice()
        );
    }

    private ComplianceDecision toDomain(ComplianceDecisionEntity entity) {
        List<ComplianceViolation> violations =
                violationRepository
                        .findAllByDecisionIdOrderByCreatedAtAsc(entity.getId())
                        .stream()
                        .map(ComplianceViolationEntity::toDomain)
                        .toList();

        return new ComplianceDecision(
                entity.getId(),
                entity.getPortfolioId(),
                entity.getStatus(),
                entity.getEvaluatedAt(),
                violations
        );
    }

    public record ComplianceDecisionDetails(
            ComplianceDecision decision,
            UUID clientId,
            UUID instrumentId,
            TradeSide tradeSide,
            BigDecimal quantity,
            BigDecimal proposedPrice
    ) {
    }
}
