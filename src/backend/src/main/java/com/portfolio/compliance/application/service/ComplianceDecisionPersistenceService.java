package com.portfolio.compliance.application.service;

import com.portfolio.compliance.domain.model.ComplianceDecision;
import com.portfolio.compliance.domain.model.ComplianceViolation;
import com.portfolio.compliance.domain.model.TradeProposal;
import com.portfolio.compliance.infrastructure.persistence.entity.ComplianceDecisionEntity;
import com.portfolio.compliance.infrastructure.persistence.entity.ComplianceViolationEntity;
import com.portfolio.compliance.infrastructure.persistence.repository.ComplianceDecisionRepository;
import com.portfolio.compliance.infrastructure.persistence.repository.ComplianceViolationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    public Optional<ComplianceDecision> findById(UUID decisionId) {
        Objects.requireNonNull(decisionId, "Decision ID is required");

        return decisionRepository.findById(decisionId)
                .map(entity -> {
                    List<ComplianceViolation> violations =
                            violationRepository
                                    .findAllByDecisionIdOrderByCreatedAtAsc(
                                            entity.getId()
                                    )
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
                });
    }
}