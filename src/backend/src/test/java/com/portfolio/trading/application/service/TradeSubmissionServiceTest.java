package com.portfolio.trading.application.service;

import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.trading.application.command.SubmitTradeCommand;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TradeSubmissionServiceTest {

    private static final UUID PORTFOLIO_ID = UUID.randomUUID();
    private static final UUID INSTRUMENT_ID = UUID.randomUUID();

    @Test
    void shouldAcceptValidCommandAtSupportedPrecisionBoundaries() {
        SubmitTradeCommand command = command(
                "9999999999999999.12345678",
                "999999999999.12345678",
                "x".repeat(128)
        );

        assertThatCode(() -> TradeSubmissionService.validateCommand(command))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldRejectNullCommand() {
        assertThatThrownBy(() -> TradeSubmissionService.validateCommand(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Trade submission command is required");
    }

    @Test
    void shouldRejectMissingPortfolioId() {
        SubmitTradeCommand command = new SubmitTradeCommand(
                null, INSTRUMENT_ID, TradeSide.BUY,
                new BigDecimal("10"), new BigDecimal("99"), "key"
        );

        assertThatThrownBy(() -> TradeSubmissionService.validateCommand(command))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Portfolio ID is required");
    }

    @Test
    void shouldRejectMissingInstrumentId() {
        SubmitTradeCommand command = new SubmitTradeCommand(
                PORTFOLIO_ID, null, TradeSide.BUY,
                new BigDecimal("10"), new BigDecimal("99"), "key"
        );

        assertThatThrownBy(() -> TradeSubmissionService.validateCommand(command))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Instrument ID is required");
    }

    @Test
    void shouldRejectMissingTradeSide() {
        SubmitTradeCommand command = new SubmitTradeCommand(
                PORTFOLIO_ID, INSTRUMENT_ID, null,
                new BigDecimal("10"), new BigDecimal("99"), "key"
        );

        assertThatThrownBy(() -> TradeSubmissionService.validateCommand(command))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Trade side is required");
    }

    @Test
    void shouldRejectMissingQuantity() {
        SubmitTradeCommand command = new SubmitTradeCommand(
                PORTFOLIO_ID, INSTRUMENT_ID, TradeSide.BUY,
                null, new BigDecimal("99"), "key"
        );

        assertThatThrownBy(() -> TradeSubmissionService.validateCommand(command))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Trade quantity is required");
    }

    @Test
    void shouldRejectMissingLimitPrice() {
        SubmitTradeCommand command = new SubmitTradeCommand(
                PORTFOLIO_ID, INSTRUMENT_ID, TradeSide.BUY,
                new BigDecimal("10"), null, "key"
        );

        assertThatThrownBy(() -> TradeSubmissionService.validateCommand(command))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Trade limit price is required");
    }

    @Test
    void shouldRejectNonPositiveQuantity() {
        for (String quantity : new String[]{"0", "-1"}) {
            assertThatThrownBy(() ->
                    TradeSubmissionService.validateCommand(
                            command(quantity, "99", "key")))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Trade quantity must be greater than zero");
        }
    }

    @Test
    void shouldRejectQuantityWithUnsupportedPrecision() {
        assertThatThrownBy(() ->
                TradeSubmissionService.validateCommand(
                        command("1.000000001", "99", "key")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Trade quantity exceeds the supported precision");

        assertThatThrownBy(() ->
                TradeSubmissionService.validateCommand(
                        command("10000000000000000", "99", "key")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Trade quantity exceeds the supported precision");
    }

    @Test
    void shouldRejectNonPositiveLimitPrice() {
        for (String price : new String[]{"0", "-1"}) {
            assertThatThrownBy(() ->
                    TradeSubmissionService.validateCommand(
                            command("10", price, "key")))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Trade limit price must be greater than zero");
        }
    }

    @Test
    void shouldRejectLimitPriceWithUnsupportedPrecision() {
        assertThatThrownBy(() ->
                TradeSubmissionService.validateCommand(
                        command("10", "1.000000001", "key")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Trade limit price exceeds the supported precision");

        assertThatThrownBy(() ->
                TradeSubmissionService.validateCommand(
                        command("10", "1000000000000", "key")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Trade limit price exceeds the supported precision");
    }

    @Test
    void shouldRejectBlankIdempotencyKey() {
        for (String key : new String[]{"", " ", "   "}) {
            assertThatThrownBy(() ->
                    TradeSubmissionService.validateCommand(
                            command("10", "99", key)))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage(
                            "Idempotency key must contain between 1 and 128 characters"
                    );
        }
    }

    @Test
    void shouldRejectIdempotencyKeyLongerThan128Characters() {
        assertThatThrownBy(() ->
                TradeSubmissionService.validateCommand(
                        command("10", "99", "x".repeat(129))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(
                        "Idempotency key must contain between 1 and 128 characters"
                );
    }

    private static SubmitTradeCommand command(
            String quantity,
            String limitPrice,
            String idempotencyKey
    ) {
        return new SubmitTradeCommand(
                PORTFOLIO_ID,
                INSTRUMENT_ID,
                TradeSide.BUY,
                new BigDecimal(quantity),
                new BigDecimal(limitPrice),
                idempotencyKey
        );
    }
}