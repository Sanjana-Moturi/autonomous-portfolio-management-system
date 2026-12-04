package com.portfolio.instrument.infrastructure.persistence.repository;

import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FinancialInstrumentRepository
        extends JpaRepository<FinancialInstrumentEntity, UUID> {

    Optional<FinancialInstrumentEntity> findByInstrumentCode(
            String instrumentCode);

    boolean existsByInstrumentCode(String instrumentCode);

    List<FinancialInstrumentEntity> findAllByActiveTrue();

    List<FinancialInstrumentEntity> findAllByIssuerCodeAndActiveTrue(
            String issuerCode);

    List<FinancialInstrumentEntity> findAllBySectorAndActiveTrue(
            String sector);

    List<FinancialInstrumentEntity> findAllByCreditRatingAndActiveTrue(
            String creditRating);
}