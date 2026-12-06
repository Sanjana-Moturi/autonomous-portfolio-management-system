package com.portfolio.allocation.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;

/**
 * Deterministic concentration-cap rebalance. If issuer or sector exposure exceeds
 * its cap, sells the largest holdings in that group until exposure is back to
 * TARGET_FRACTION of the cap. Never sells more than is held.
 */
public class RebalancePolicy {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal TARGET_FRACTION = new BigDecimal("0.95");

    public record Holding(UUID instrumentId, String issuerCode, String sector,
                          BigDecimal quantity, BigDecimal faceValue, BigDecimal cleanPrice) {
        BigDecimal unitValue() {
            return faceValue.multiply(cleanPrice).divide(HUNDRED, 8, RoundingMode.HALF_UP);
        }
    }

    public record Sale(UUID instrumentId, BigDecimal quantity, String reason) {}

    public List<Sale> propose(BigDecimal totalValue, BigDecimal maxIssuerPct,
                              BigDecimal maxSectorPct, List<Holding> holdings) {
        Map<UUID, BigDecimal> sold = new HashMap<>();
        Map<UUID, String> reasons = new LinkedHashMap<>();

        pass("ISSUER_CAP", cap(totalValue, maxIssuerPct), Holding::issuerCode,
                holdings, sold, reasons);
        pass("SECTOR_CAP", cap(totalValue, maxSectorPct), Holding::sector,
                holdings, sold, reasons);

        List<Sale> result = new ArrayList<>();
        for (Map.Entry<UUID, String> e : reasons.entrySet()) {
            result.add(new Sale(e.getKey(), sold.get(e.getKey()), e.getValue()));
        }
        return result;
    }

    private static BigDecimal cap(BigDecimal totalValue, BigDecimal pct) {
        return totalValue.multiply(pct).divide(HUNDRED, 4, RoundingMode.DOWN);
    }

    private void pass(String label, BigDecimal cap, Function<Holding, String> key,
                      List<Holding> holdings, Map<UUID, BigDecimal> sold,
                      Map<UUID, String> reasons) {
        Map<String, List<Holding>> groups = new TreeMap<>();
        for (Holding h : holdings) {
            groups.computeIfAbsent(key.apply(h), k -> new ArrayList<>()).add(h);
        }
        BigDecimal target = cap.multiply(TARGET_FRACTION);

        for (List<Holding> group : groups.values()) {
            BigDecimal exposure = BigDecimal.ZERO;
            for (Holding h : group) {
                exposure = exposure.add(remaining(h, sold).multiply(h.unitValue()));
            }
            if (exposure.compareTo(cap) <= 0) {
                continue;
            }
            BigDecimal excess = exposure.subtract(target);

            List<Holding> ordered = new ArrayList<>(group);
            ordered.sort(Comparator
                    .comparing((Holding h) -> remaining(h, sold).multiply(h.unitValue()))
                    .reversed()
                    .thenComparing(h -> h.instrumentId().toString()));

            for (Holding h : ordered) {
                BigDecimal left = remaining(h, sold);
                if (left.signum() <= 0 || h.unitValue().signum() <= 0) {
                    continue;
                }
                BigDecimal units = excess.divide(h.unitValue(), 0, RoundingMode.UP).min(left);
                if (units.signum() <= 0) {
                    continue;
                }
                sold.merge(h.instrumentId(), units, BigDecimal::add);
                reasons.merge(h.instrumentId(), label, (a, b) -> a.equals(b) ? a : a + "+" + b);
                excess = excess.subtract(units.multiply(h.unitValue()));
                if (excess.signum() <= 0) {
                    break;
                }
            }
        }
    }

    private static BigDecimal remaining(Holding h, Map<UUID, BigDecimal> sold) {
        return h.quantity().subtract(sold.getOrDefault(h.instrumentId(), BigDecimal.ZERO));
    }
}