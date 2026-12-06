package com.portfolio.allocation.domain.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RebalancePolicyTest {

    private static final UUID A = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID B = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final BigDecimal TOTAL = new BigDecimal("1000000");
    private final RebalancePolicy policy = new RebalancePolicy();

    private static RebalancePolicy.Holding h(UUID id, String issuer, String sector, String qty) {
        return new RebalancePolicy.Holding(id, issuer, sector, new BigDecimal(qty),
                new BigDecimal("1000"), new BigDecimal("100"));
    }

    @Test
    void noSaleWhenWithinCaps() {
        var sales = policy.propose(TOTAL, new BigDecimal("10"), new BigDecimal("100"),
                List.of(h(A, "I-A", "S1", "50")));
        assertThat(sales).isEmpty();
    }

    @Test
    void issuerBreachSellsDownToNinetyFivePercentOfCap() {
        // 150 units x 1000 = 150,000 vs cap 100,000; target 95,000 -> sell 55 units
        var sales = policy.propose(TOTAL, new BigDecimal("10"), new BigDecimal("100"),
                List.of(h(A, "I-A", "S1", "150")));
        assertThat(sales).hasSize(1);
        assertThat(sales.get(0).quantity()).isEqualByComparingTo("55");
        assertThat(sales.get(0).reason()).isEqualTo("ISSUER_CAP");
    }

    @Test
    void sectorBreachSellsLargestHoldingFirst() {
        // two issuers in one sector: 120k + 120k = 240k vs cap 200k; target 190k -> sell 50 of A
        var sales = policy.propose(TOTAL, new BigDecimal("50"), new BigDecimal("20"),
                List.of(h(A, "I-A", "S1", "120"), h(B, "I-B", "S1", "120")));
        assertThat(sales).hasSize(1);
        assertThat(sales.get(0).instrumentId()).isEqualTo(A);
        assertThat(sales.get(0).quantity()).isEqualByComparingTo("50");
        assertThat(sales.get(0).reason()).isEqualTo("SECTOR_CAP");
    }

    @Test
    void neverSellsMoreThanHeld() {
        var sales = policy.propose(TOTAL, BigDecimal.ZERO, new BigDecimal("100"),
                List.of(h(A, "I-A", "S1", "10")));
        assertThat(sales).hasSize(1);
        assertThat(sales.get(0).quantity()).isEqualByComparingTo("10");
    }

    @Test
    void sameInputGivesSameOutput() {
        var holdings = List.of(h(A, "I-A", "S1", "120"), h(B, "I-B", "S1", "120"));
        var first = policy.propose(TOTAL, new BigDecimal("50"), new BigDecimal("20"), holdings);
        var second = policy.propose(TOTAL, new BigDecimal("50"), new BigDecimal("20"), holdings);
        assertThat(second).isEqualTo(first);
    }
}