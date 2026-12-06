package com.portfolio.client.infrastructure.persistence.repository;

import com.portfolio.client.infrastructure.persistence.entity.ClientRestrictionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ClientRestrictionRepository
        extends JpaRepository<ClientRestrictionEntity, UUID> {

    List<ClientRestrictionEntity> findAllByClient_Id(UUID clientId);

    List<ClientRestrictionEntity> findAllByClient_IdIn(
            Collection<UUID> clientIds);
}
