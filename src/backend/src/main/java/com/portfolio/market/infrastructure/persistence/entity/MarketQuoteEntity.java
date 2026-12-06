package com.portfolio.market.infrastructure.persistence.entity;

import com.portfolio.market.domain.model.MarketQuote;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "market_quotes",
        indexes = @Index(
                name = "idx_market_quotes_instrument_time",
                columnList = "instrument_id, observed_at DESC"
        )
)
public class MarketQuoteEntity {

    @Id
    private UUID id;

    @Column(name = "instrument_id", nullable = false)
    private UUID instrumentId;

    @Column(name = "simulation_run_id")
    private UUID simulationRunId;

    @Column(name = "observed_at", nullable = false)
    private Instant observedAt;

    @Column(name = "clean_price", nullable = false, precision = 20, scale = 8)
    private BigDecimal cleanPrice;

    @Column(name = "accrued_interest", nullable = false, precision = 20, scale = 8)
    private BigDecimal accruedInterest;

    @Column(name = "bid_price", precision = 20, scale = 8)
    private BigDecimal bidPrice;

    @Column(name = "ask_price", precision = 20, scale = 8)
    private BigDecimal askPrice;

    @Column(name = "yield_to_maturity", precision = 12, scale = 8)
    private BigDecimal yieldToMaturity;

    @Column(name = "source", nullable = false, length = 60)
    private String source;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected MarketQuoteEntity() {
    }

    public static MarketQuoteEntity fromDomain(MarketQuote quote) {
        return fromDomain(quote, null);
    }

    public static MarketQuoteEntity fromDomain(
            MarketQuote quote,
            UUID simulationRunId
    ) {
        MarketQuoteEntity entity = new MarketQuoteEntity();

        entity.id = quote.getId();
        entity.instrumentId = quote.getInstrumentId();
        entity.simulationRunId = simulationRunId;
        entity.observedAt = quote.getObservedAt();
        entity.cleanPrice = quote.getCleanPrice();
        entity.accruedInterest = quote.getAccruedInterest();
        entity.bidPrice = quote.getBidPrice();
        entity.askPrice = quote.getAskPrice();
        entity.yieldToMaturity = quote.getYieldToMaturity();
        entity.source = quote.getSource();

        return entity;
    }

    public MarketQuote toDomain() {
        return new MarketQuote(
                id,
                instrumentId,
                observedAt,
                cleanPrice,
                accruedInterest,
                bidPrice,
                askPrice,
                yieldToMaturity,
                source
        );
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getInstrumentId() {
        return instrumentId;
    }

    public UUID getSimulationRunId() {
        return simulationRunId;
    }

    public Instant getObservedAt() {
        return observedAt;
    }

    public BigDecimal getCleanPrice() {
        return cleanPrice;
    }

    public BigDecimal getAccruedInterest() {
        return accruedInterest;
    }

    public BigDecimal getBidPrice() {
        return bidPrice;
    }

    public BigDecimal getAskPrice() {
        return askPrice;
    }

    public BigDecimal getYieldToMaturity() {
        return yieldToMaturity;
    }

    public String getSource() {
        return source;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}