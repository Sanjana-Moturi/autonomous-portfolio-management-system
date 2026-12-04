package com.portfolio.portfolio.application.service;

import com.portfolio.client.application.exception.ClientNotFoundException;
import com.portfolio.client.domain.model.ClientStatus;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.portfolio.application.command.CreatePortfolioCommand;
import com.portfolio.portfolio.application.dto.PortfolioDetails;
import com.portfolio.portfolio.domain.exception.DuplicatePortfolioCodeException;
import com.portfolio.portfolio.domain.exception.PortfolioNotFoundException;
import com.portfolio.portfolio.domain.model.Portfolio;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class PortfolioApplicationService {

    private static final String PORTFOLIO_CODE_CONSTRAINT =
            "portfolios_portfolio_code_key";

    private final PortfolioRepository portfolioRepository;
    private final ClientRepository clientRepository;

    public PortfolioApplicationService(
            PortfolioRepository portfolioRepository,
            ClientRepository clientRepository) {
        this.portfolioRepository = portfolioRepository;
        this.clientRepository = clientRepository;
    }

    public PortfolioDetails createPortfolio(CreatePortfolioCommand command) {
        var client = clientRepository.findById(command.clientId())
                .orElseThrow(() ->
                        new ClientNotFoundException(command.clientId()));

        if (client.getStatus() != ClientStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "A portfolio can only be created for an active client");
        }

        if (portfolioRepository.existsByPortfolioCode(command.portfolioCode())) {
            throw new DuplicatePortfolioCodeException(
                    "Portfolio code '" + command.portfolioCode() + "' already exists");
        }

        Portfolio portfolio = new Portfolio(
                UUID.randomUUID(),
                command.portfolioCode(),
                command.clientId(),
                command.name(),
                command.baseCurrency(),
                command.initialCashBalance(),
                PortfolioStatus.ACTIVE
        );

        try {
            PortfolioEntity saved = portfolioRepository.saveAndFlush(
                    PortfolioEntity.fromDomain(portfolio));

            return toDetails(saved);
        } catch (DataIntegrityViolationException exception) {
            if (isPortfolioCodeConstraintViolation(exception)) {
                throw new DuplicatePortfolioCodeException(
                        "Portfolio code '" + command.portfolioCode()
                                + "' already exists");
            }
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public PortfolioDetails getPortfolio(UUID portfolioId) {
        PortfolioEntity portfolio = portfolioRepository.findById(portfolioId)
                .orElseThrow(() ->
                        new PortfolioNotFoundException(
                                "Portfolio with ID '" + portfolioId + "' was not found"));

        return toDetails(portfolio);
    }

    @Transactional(readOnly = true)
    public List<PortfolioDetails> getPortfoliosByClient(UUID clientId) {
        if (!clientRepository.existsById(clientId)) {
            throw new ClientNotFoundException(clientId);
        }

        return portfolioRepository
                .findAllByClientIdOrderByCreatedAtDesc(clientId)
                .stream()
                .map(PortfolioApplicationService::toDetails)
                .toList();
    }

    private static PortfolioDetails toDetails(PortfolioEntity entity) {
        return new PortfolioDetails(
                entity.getId(),
                entity.getPortfolioCode(),
                entity.getClientId(),
                entity.getName(),
                entity.getBaseCurrency(),
                entity.getCashBalance(),
                entity.getStatus()
        );
    }

    private static boolean isPortfolioCodeConstraintViolation(
            DataIntegrityViolationException exception) {
        Throwable cause = exception;

        while (cause != null) {
            if (cause instanceof ConstraintViolationException violation) {
                return PORTFOLIO_CODE_CONSTRAINT.equals(
                        violation.getConstraintName());
            }
            cause = cause.getCause();
        }

        return false;
    }
}
