package com.portfolio.allocation.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Deterministic buy-side allocation policy. Prices are percent of par. */
public class AllocationPolicy {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal CAP_HEADROOM = new BigDecimal("0.90");

    public record Option(UUID instrumentId, String issuerCode, String sector,
                         BigDecimal faceValue, BigDecimal askPrice,
                         BigDecimal accruedInterest, double rank) {}

    public record Proposal(UUID instrumentId, BigDecimal quantity, BigDecimal limitPrice) {}

    public List<Proposal> propose(
            BigDecimal cash, BigDecimal totalValue, BigDecimal liquidityReserve,
            BigDecimal minimumCashPct, BigDecimal maxIssuerPct, BigDecimal maxSectorPct,
            Map<String, BigDecimal> issuerExposure, Map<String, BigDecimal> sectorExposure,
            List<Option> options, BigDecimal minTradeValue) {

        BigDecimal investable = cash.subtract(liquidityReserve)
                .subtract(totalValue.multiply(minimumCashPct).divide(HUNDRED, 4, RoundingMode.DOWN));
        List<Proposal> result = new ArrayList<>();
        if (investable.signum() <= 0) {
            return result;
        }

        Map<String, BigDecimal> issuers = new HashMap<>(issuerExposure);
        Map<String, BigDecimal> sectors = new HashMap<>(sectorExposure);
        BigDecimal issuerCap = totalValue.multiply(maxIssuerPct).divide(HUNDRED, 4, RoundingMode.DOWN).multiply(CAP_HEADROOM);
        BigDecimal sectorCap = totalValue.multiply(maxSectorPct).divide(HUNDRED, 4, RoundingMode.DOWN).multiply(CAP_HEADROOM);

        List<Option> ordered = new ArrayList<>(options);
        ordered.sort(Comparator.comparingDouble(Option::rank).reversed()
                .thenComparing(o -> o.instrumentId().toString()));

        for (Option o : ordered) {
            BigDecimal unitCost = o.faceValue().multiply(o.askPrice().add(o.accruedInterest()))
                    .divide(HUNDRED, 8, RoundingMode.UP);
            if (unitCost.signum() <= 0) continue;

            BigDecimal issuerRoom = issuerCap.subtract(issuers.getOrDefault(o.issuerCode(), BigDecimal.ZERO));
            BigDecimal sectorRoom = sectorCap.subtract(sectors.getOrDefault(o.sector(), BigDecimal.ZERO));
            BigDecimal budget = investable.min(issuerRoom).min(sectorRoom);
            if (budget.signum() <= 0) continue;

            BigDecimal quantity = budget.divide(unitCost, 0, RoundingMode.DOWN);
            BigDecimal cost = quantity.multiply(unitCost);
            if (quantity.signum() <= 0 || cost.compareTo(minTradeValue) < 0) continue;

            result.add(new Proposal(o.instrumentId(), quantity, o.askPrice()));
            investable = investable.subtract(cost);
            issuers.merge(o.issuerCode(), cost, BigDecimal::add);
            sectors.merge(o.sector(), cost, BigDecimal::add);
        }
        return result;
    }
}