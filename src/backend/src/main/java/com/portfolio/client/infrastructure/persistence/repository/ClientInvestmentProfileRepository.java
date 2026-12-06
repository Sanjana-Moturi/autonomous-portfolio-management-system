package com.portfolio.client.infrastructure.persistence.repository;

import com.portfolio.client.infrastructure.persistence.entity.ClientInvestmentProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ClientInvestmentProfileRepository
        extends JpaRepository<ClientInvestmentProfileEntity, UUID> {

    List<ClientInvestmentProfileEntity> findAllByClientIdIn(
            Collection<UUID> clientIds);
}
