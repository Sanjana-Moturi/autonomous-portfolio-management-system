package com.portfolio.portfolio.domain.model;

import com.portfolio.portfolio.domain.exception.InsufficientPortfolioCashException;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

public class Portfolio {

    private final UUID id;
    private final String portfolioCode;
    private final UUID clientId;
    private String name;
    private final String baseCurrency;
    private BigDecimal cashBalance;
    private PortfolioStatus status;

    public Portfolio(
            UUID id,
            String portfolioCode,
            UUID clientId,
            String name,
            String baseCurrency,
            BigDecimal cashBalance,
            PortfolioStatus status
    ) {
        this.id = Objects.requireNonNull(id, "Portfolio ID is required");
        this.portfolioCode = requireText(portfolioCode, "Portfolio code");
        this.clientId = Objects.requireNonNull(clientId, "Client ID is required");
        this.name = requireText(name, "Portfolio name");
        this.baseCurrency = validateCurrency(baseCurrency);
        this.cashBalance = validateCashBalance(cashBalance);
        this.status = Objects.requireNonNull(status, "Portfolio status is required");
    }

    public void updateName(String name) {
        ensureNotClosed();
        this.name = requireText(name, "Portfolio name");
    }

    public void deposit(BigDecimal amount) {
        ensureActive();
        validatePositiveAmount(amount, "Deposit amount");
        this.cashBalance = this.cashBalance.add(amount);
    }

    public void withdraw(BigDecimal amount) {
        ensureActive();
        validatePositiveAmount(amount, "Withdrawal amount");

        if (this.cashBalance.compareTo(amount) < 0) {
            throw new InsufficientPortfolioCashException("Insufficient portfolio cash balance");
        }

        this.cashBalance = this.cashBalance.subtract(amount);
    }

    public void suspend() {
        if (status == PortfolioStatus.CLOSED) {
            throw new IllegalStateException("Closed portfolio cannot be suspended");
        }
        this.status = PortfolioStatus.SUSPENDED;
    }

    public void activate() {
        if (status == PortfolioStatus.CLOSED) {
            throw new IllegalStateException("Closed portfolio cannot be activated");
        }
        this.status = PortfolioStatus.ACTIVE;
    }

    public void close() {
        this.status = PortfolioStatus.CLOSED;
    }

    private void ensureActive() {
        if (status != PortfolioStatus.ACTIVE) {
            throw new IllegalStateException("Portfolio must be active for cash operations");
        }
    }

    private void ensureNotClosed() {
        if (status == PortfolioStatus.CLOSED) {
            throw new IllegalStateException("Closed portfolio cannot be modified");
        }
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " is required");
        }
        return value.trim();
    }

    private static String validateCurrency(String currency) {
        String value = requireText(currency, "Base currency").toUpperCase();

        if (!value.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("Base currency must be a three-letter code");
        }

        return value;
    }

    private static BigDecimal validateCashBalance(BigDecimal balance) {
        Objects.requireNonNull(balance, "Cash balance is required");

        if (balance.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Cash balance cannot be negative");
        }

        return balance;
    }

    private static void validatePositiveAmount(BigDecimal amount, String fieldName) {
        Objects.requireNonNull(amount, fieldName + " is required");

        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(fieldName + " must be greater than zero");
        }
    }

    public UUID getId() {
        return id;
    }

    public String getPortfolioCode() {
        return portfolioCode;
    }

    public UUID getClientId() {
        return clientId;
    }

    public String getName() {
        return name;
    }

    public String getBaseCurrency() {
        return baseCurrency;
    }

    public BigDecimal getCashBalance() {
        return cashBalance;
    }

    public PortfolioStatus getStatus() {
        return status;
    }
}
