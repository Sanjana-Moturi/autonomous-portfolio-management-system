package com.portfolio.portfolio.domain.model;

import com.portfolio.portfolio.domain.exception.InsufficientPortfolioCashException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PortfolioTest {

    private UUID portfolioId;
    private UUID clientId;

    @BeforeEach
    void setUp() {
        portfolioId = UUID.randomUUID();
        clientId = UUID.randomUUID();
    }

    private Portfolio createPortfolio() {
        return new Portfolio(
                portfolioId,
                "PORT-001",
                clientId,
                "Primary Portfolio",
                "INR",
                new BigDecimal("100000.00"),
                PortfolioStatus.ACTIVE
        );
    }

    @Test
    void shouldCreatePortfolioSuccessfully() {
        Portfolio portfolio = createPortfolio();

        assertEquals(portfolioId, portfolio.getId());
        assertEquals("PORT-001", portfolio.getPortfolioCode());
        assertEquals(clientId, portfolio.getClientId());
        assertEquals("Primary Portfolio", portfolio.getName());
        assertEquals("INR", portfolio.getBaseCurrency());
        assertEquals(new BigDecimal("100000.00"), portfolio.getCashBalance());
        assertEquals(PortfolioStatus.ACTIVE, portfolio.getStatus());
    }

    @Test
    void shouldTrimPortfolioCodeAndName() {
        Portfolio portfolio = new Portfolio(
                portfolioId,
                " PORT-001 ",
                clientId,
                " Primary Portfolio ",
                "INR",
                BigDecimal.ZERO,
                PortfolioStatus.ACTIVE
        );

        assertEquals("PORT-001", portfolio.getPortfolioCode());
        assertEquals("Primary Portfolio", portfolio.getName());
    }

    @Test
    void shouldNormalizeCurrencyToUppercase() {
        Portfolio portfolio = new Portfolio(
                portfolioId,
                "PORT-001",
                clientId,
                "Primary Portfolio",
                "inr",
                BigDecimal.ZERO,
                PortfolioStatus.ACTIVE
        );

        assertEquals("INR", portfolio.getBaseCurrency());
    }

    @Test
    void shouldRejectNullId() {
        assertThrows(NullPointerException.class, () ->
                new Portfolio(
                        null, "PORT-001", clientId, "Primary Portfolio",
                        "INR", BigDecimal.ZERO, PortfolioStatus.ACTIVE
                )
        );
    }

    @Test
    void shouldRejectNullClientId() {
        assertThrows(NullPointerException.class, () ->
                new Portfolio(
                        portfolioId, "PORT-001", null, "Primary Portfolio",
                        "INR", BigDecimal.ZERO, PortfolioStatus.ACTIVE
                )
        );
    }

    @Test
    void shouldRejectBlankPortfolioCode() {
        assertThrows(IllegalArgumentException.class, () ->
                new Portfolio(
                        portfolioId, " ", clientId, "Primary Portfolio",
                        "INR", BigDecimal.ZERO, PortfolioStatus.ACTIVE
                )
        );
    }

    @Test
    void shouldRejectBlankPortfolioName() {
        assertThrows(IllegalArgumentException.class, () ->
                new Portfolio(
                        portfolioId, "PORT-001", clientId, " ",
                        "INR", BigDecimal.ZERO, PortfolioStatus.ACTIVE
                )
        );
    }

    @Test
    void shouldRejectInvalidCurrency() {
        assertThrows(IllegalArgumentException.class, () ->
                new Portfolio(
                        portfolioId, "PORT-001", clientId, "Primary Portfolio",
                        "IN", BigDecimal.ZERO, PortfolioStatus.ACTIVE
                )
        );
    }

    @Test
    void shouldRejectNegativeCashBalance() {
        assertThrows(IllegalArgumentException.class, () ->
                new Portfolio(
                        portfolioId, "PORT-001", clientId, "Primary Portfolio",
                        "INR", new BigDecimal("-1"), PortfolioStatus.ACTIVE
                )
        );
    }

    @Test
    void shouldRejectNullCashBalance() {
        assertThrows(NullPointerException.class, () ->
                new Portfolio(
                        portfolioId, "PORT-001", clientId, "Primary Portfolio",
                        "INR", null, PortfolioStatus.ACTIVE
                )
        );
    }

    @Test
    void shouldRejectNullStatus() {
        assertThrows(NullPointerException.class, () ->
                new Portfolio(
                        portfolioId, "PORT-001", clientId, "Primary Portfolio",
                        "INR", BigDecimal.ZERO, null
                )
        );
    }

    @Test
    void shouldUpdateName() {
        Portfolio portfolio = createPortfolio();

        portfolio.updateName("Retirement Portfolio");

        assertEquals("Retirement Portfolio", portfolio.getName());
    }

    @Test
    void shouldRejectBlankUpdatedName() {
        Portfolio portfolio = createPortfolio();

        assertThrows(IllegalArgumentException.class, () ->
                portfolio.updateName(" ")
        );
    }

    @Test
    void shouldDepositCash() {
        Portfolio portfolio = createPortfolio();

        portfolio.deposit(new BigDecimal("25000.00"));

        assertEquals(
                new BigDecimal("125000.00"),
                portfolio.getCashBalance()
        );
    }

    @Test
    void shouldWithdrawCash() {
        Portfolio portfolio = createPortfolio();

        portfolio.withdraw(new BigDecimal("25000.00"));

        assertEquals(
                new BigDecimal("75000.00"),
                portfolio.getCashBalance()
        );
    }

    @Test
    void shouldAllowWithdrawalOfExactBalance() {
        Portfolio portfolio = createPortfolio();

        portfolio.withdraw(new BigDecimal("100000.00"));

        assertEquals(0, BigDecimal.ZERO.compareTo(portfolio.getCashBalance()));
    }

    @Test
    void shouldRejectWithdrawalExceedingBalance() {
        Portfolio portfolio = createPortfolio();

        assertThrows(InsufficientPortfolioCashException.class, () ->
                portfolio.withdraw(new BigDecimal("100001.00"))
        );

        assertEquals(
                new BigDecimal("100000.00"),
                portfolio.getCashBalance()
        );
    }

    @Test
    void shouldRejectZeroDeposit() {
        Portfolio portfolio = createPortfolio();

        assertThrows(IllegalArgumentException.class, () ->
                portfolio.deposit(BigDecimal.ZERO)
        );
    }

    @Test
    void shouldRejectNegativeDeposit() {
        Portfolio portfolio = createPortfolio();

        assertThrows(IllegalArgumentException.class, () ->
                portfolio.deposit(new BigDecimal("-100"))
        );
    }

    @Test
    void shouldRejectNullDeposit() {
        Portfolio portfolio = createPortfolio();

        assertThrows(NullPointerException.class, () ->
                portfolio.deposit(null)
        );
    }

    @Test
    void shouldRejectZeroWithdrawal() {
        Portfolio portfolio = createPortfolio();

        assertThrows(IllegalArgumentException.class, () ->
                portfolio.withdraw(BigDecimal.ZERO)
        );
    }

    @Test
    void shouldRejectNullWithdrawal() {
        Portfolio portfolio = createPortfolio();

        assertThrows(NullPointerException.class, () ->
                portfolio.withdraw(null)
        );
    }

    @Test
    void shouldSuspendPortfolio() {
        Portfolio portfolio = createPortfolio();

        portfolio.suspend();

        assertEquals(PortfolioStatus.SUSPENDED, portfolio.getStatus());
    }

    @Test
    void shouldReactivateSuspendedPortfolio() {
        Portfolio portfolio = createPortfolio();

        portfolio.suspend();
        portfolio.activate();

        assertEquals(PortfolioStatus.ACTIVE, portfolio.getStatus());
    }

    @Test
    void shouldClosePortfolio() {
        Portfolio portfolio = createPortfolio();

        portfolio.close();

        assertEquals(PortfolioStatus.CLOSED, portfolio.getStatus());
    }

    @Test
    void shouldRejectActivationOfClosedPortfolio() {
        Portfolio portfolio = createPortfolio();
        portfolio.close();

        assertThrows(IllegalStateException.class, portfolio::activate);
    }

    @Test
    void shouldRejectSuspensionOfClosedPortfolio() {
        Portfolio portfolio = createPortfolio();
        portfolio.close();

        assertThrows(IllegalStateException.class, portfolio::suspend);
    }

    @Test
    void shouldRejectNameUpdateAfterClosure() {
        Portfolio portfolio = createPortfolio();
        portfolio.close();

        assertThrows(IllegalStateException.class, () ->
                portfolio.updateName("New Name")
        );
    }

    @Test
    void shouldRejectDepositWhenSuspended() {
        Portfolio portfolio = createPortfolio();
        portfolio.suspend();

        assertThrows(IllegalStateException.class, () ->
                portfolio.deposit(new BigDecimal("100"))
        );
    }

    @Test
    void shouldRejectWithdrawalWhenSuspended() {
        Portfolio portfolio = createPortfolio();
        portfolio.suspend();

        assertThrows(IllegalStateException.class, () ->
                portfolio.withdraw(new BigDecimal("100"))
        );
    }

    @Test
    void shouldRejectCashOperationsWhenClosed() {
        Portfolio portfolio = createPortfolio();
        portfolio.close();

        assertThrows(IllegalStateException.class, () ->
                portfolio.deposit(new BigDecimal("100"))
        );

        assertThrows(IllegalStateException.class, () ->
                portfolio.withdraw(new BigDecimal("100"))
        );
    }
}
