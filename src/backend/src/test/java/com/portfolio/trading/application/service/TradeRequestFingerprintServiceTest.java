package com.portfolio.trading.application.service;

import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.trading.application.command.SubmitTradeCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TradeRequestFingerprintServiceTest {

    private TradeRequestFingerprintService service;

    private final UUID portfolioId =
            UUID.fromString("10000000-0000-0000-0000-000000000001");

    private final UUID instrumentId =
            UUID.fromString("20000000-0000-0000-0000-000000000002");

    @BeforeEach
    void setUp() {
        service = new TradeRequestFingerprintService();
    }

    @Test
    void shouldProduceDeterministicFingerprint() {
        SubmitTradeCommand command = command(
                portfolioId,
                instrumentId,
                TradeSide.BUY,
                "10.00",
                "99.500"
        );

        assertThat(service.calculate(command))
                .isEqualTo(service.calculate(command));
    }

    @Test
    void shouldNormalizeEquivalentDecimalScales() {
        SubmitTradeCommand first = command(
                portfolioId,
                instrumentId,
                TradeSide.BUY,
                "10.0",
                "99.50"
        );

        SubmitTradeCommand second = command(
                portfolioId,
                instrumentId,
                TradeSide.BUY,
                "10.000",
                "99.5000"
        );

        assertThat(service.calculate(first))
                .isEqualTo(service.calculate(second));
    }

    @Test
    void shouldProduceSixtyFourCharacterHexadecimalFingerprint() {
        String fingerprint = service.calculate(command(
                portfolioId,
                instrumentId,
                TradeSide.BUY,
                "10",
                "99.50"
        ));

        assertThat(fingerprint)
                .hasSize(64)
                .matches("[0-9a-f]{64}");
    }

    @Test
    void shouldChangeFingerprintWhenPortfolioChanges() {
        assertDifferent(
                command(portfolioId, instrumentId, TradeSide.BUY, "10", "99.50"),
                command(UUID.randomUUID(), instrumentId, TradeSide.BUY, "10", "99.50")
        );
    }

    @Test
    void shouldChangeFingerprintWhenInstrumentChanges() {
        assertDifferent(
                command(portfolioId, instrumentId, TradeSide.BUY, "10", "99.50"),
                command(portfolioId, UUID.randomUUID(), TradeSide.BUY, "10", "99.50")
        );
    }

    @Test
    void shouldChangeFingerprintWhenSideChanges() {
        assertDifferent(
                command(portfolioId, instrumentId, TradeSide.BUY, "10", "99.50"),
                command(portfolioId, instrumentId, TradeSide.SELL, "10", "99.50")
        );
    }

    @Test
    void shouldChangeFingerprintWhenQuantityChanges() {
        assertDifferent(
                command(portfolioId, instrumentId, TradeSide.BUY, "10", "99.50"),
                command(portfolioId, instrumentId, TradeSide.BUY, "11", "99.50")
        );
    }

    @Test
    void shouldChangeFingerprintWhenLimitPriceChanges() {
        assertDifferent(
                command(portfolioId, instrumentId, TradeSide.BUY, "10", "99.50"),
                command(portfolioId, instrumentId, TradeSide.BUY, "10", "100.00")
        );
    }

    @Test
    void shouldRejectNullCommand() {
        assertThatThrownBy(() -> service.calculate(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Trade command is required");
    }

    private void assertDifferent(
            SubmitTradeCommand first,
            SubmitTradeCommand second
    ) {
        assertThat(service.calculate(first))
                .isNotEqualTo(service.calculate(second));
    }

    private SubmitTradeCommand command(
            UUID portfolio,
            UUID instrument,
            TradeSide side,
            String quantity,
            String limitPrice
    ) {
        return new SubmitTradeCommand(
                portfolio,
                instrument,
                side,
                new BigDecimal(quantity),
                new BigDecimal(limitPrice),
                "test-key"
        );
    }
}