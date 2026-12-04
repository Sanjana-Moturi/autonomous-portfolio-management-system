package com.portfolio.client.infrastructure.persistence.repository;

import com.portfolio.client.infrastructure.persistence.entity.ClientInvestmentProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ClientInvestmentProfileRepository
        extends JpaRepository<ClientInvestmentProfileEntity, UUID> {
}