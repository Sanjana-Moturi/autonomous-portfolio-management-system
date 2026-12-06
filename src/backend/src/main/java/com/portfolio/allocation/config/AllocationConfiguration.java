package com.portfolio.allocation.config;

import com.portfolio.allocation.domain.service.BondDurationCalculator;
import com.portfolio.allocation.domain.service.CreditRatingSuitabilityPolicy;
import com.portfolio.allocation.domain.service.InstrumentAllocationEligibilityService;
import com.portfolio.allocation.domain.service.InstrumentEligibilityPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AllocationConfiguration {

    @Bean
    public InstrumentEligibilityPolicy instrumentEligibilityPolicy() {
        return new InstrumentEligibilityPolicy();
    }

    @Bean
    public CreditRatingSuitabilityPolicy creditRatingSuitabilityPolicy() {
        return new CreditRatingSuitabilityPolicy();
    }

    @Bean
    public BondDurationCalculator bondDurationCalculator() {
        return new BondDurationCalculator();
    }

    @Bean
    public InstrumentAllocationEligibilityService instrumentAllocationEligibilityService(
            InstrumentEligibilityPolicy instrumentEligibilityPolicy,
            CreditRatingSuitabilityPolicy creditRatingSuitabilityPolicy
    ) {
        return new InstrumentAllocationEligibilityService(
                instrumentEligibilityPolicy,
                creditRatingSuitabilityPolicy
        );
    }
}
