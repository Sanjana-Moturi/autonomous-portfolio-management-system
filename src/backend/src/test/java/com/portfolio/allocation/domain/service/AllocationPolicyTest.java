package com.portfolio.allocation.domain.service;

import com.portfolio.allocation.domain.service.AllocationPolicy.Option;
import com.portfolio.allocation.domain.service.AllocationPolicy.Proposal;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AllocationPolicyTest {

    private final AllocationPolicy policy = new AllocationPolicy();
    private static final BigDecimal M = new BigDecimal("1000000");

    private Option option(String issuer, String sector, double rank) {
        return new Option(UUID.randomUUID(), issuer, sector, new BigDecimal("1000"),
                new BigDecimal("100.10"), new BigDecimal("1.00"), rank);
    }

    private List<Proposal> run(BigDecimal cash, List<Option> options) {
        return policy.propose(cash, M, new BigDecimal("100000"), new BigDecimal("10"),
                new BigDecimal("30"), new BigDecimal("40"), Map.of(), Map.of(),
                options, new BigDecimal("10000"));
    }

    @Test
    void staysInCashWhenNothingIsInvestable() {
        assertThat(run(new BigDecimal("150000"), List.of(option("A", "X", 1)))).isEmpty();
    }

    @Test
    void staysInCashWithoutOptions() {
        assertThat(run(M, List.of())).isEmpty();
    }

    @Test
    void respectsIssuerCapAndInvestableCash() {
        Option a = option("A", "X", 2);
        Option b = option("B", "Y", 1);
        List<Proposal> proposals = run(M, List.of(a, b));

        BigDecimal unit = new BigDecimal("1000").multiply(new BigDecimal("101.10")).divide(new BigDecimal("100"));
        BigDecimal total = BigDecimal.ZERO;
        for (Proposal p : proposals) {
            BigDecimal cost = p.quantity().multiply(unit);
            assertThat(cost).isLessThanOrEqualTo(new BigDecimal("294000"));
            total = total.add(cost);
        }
        assertThat(proposals).hasSize(2);
        assertThat(total).isLessThanOrEqualTo(new BigDecimal("800000"));
    }

    @Test
    void sectorCapLimitsSameSectorIssuers() {
        List<Proposal> proposals = run(M, List.of(option("A", "X", 3), option("B", "X", 2), option("C", "X", 1)));
        BigDecimal unit = new BigDecimal("1011");
        BigDecimal total = proposals.stream().map(p -> p.quantity().multiply(unit)).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(total).isLessThanOrEqualTo(new BigDecimal("392000"));
    }

    @Test
    void isDeterministic() {
        List<Option> options = List.of(option("A", "X", 2), option("B", "Y", 1));
        assertThat(run(M, options)).isEqualTo(run(M, options));
    }
}