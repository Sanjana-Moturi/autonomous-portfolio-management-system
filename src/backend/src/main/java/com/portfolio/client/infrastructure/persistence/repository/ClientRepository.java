package com.portfolio.client.infrastructure.persistence.repository;

import com.portfolio.client.domain.model.ClientStatus;
import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClientRepository extends JpaRepository<ClientEntity, UUID> {

    Optional<ClientEntity> findByClientCode(String clientCode);

    boolean existsByClientCode(String clientCode);

    List<ClientEntity> findAllByStatus(ClientStatus status);
}
