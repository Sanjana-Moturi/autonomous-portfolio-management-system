package com.portfolio.client.application;

import com.portfolio.client.application.command.CreateClientCommand;
import com.portfolio.client.application.exception.ClientNotFoundException;
import com.portfolio.client.application.exception.DuplicateClientCodeException;
import com.portfolio.client.application.result.ClientDetails;
import com.portfolio.client.domain.model.ClientStatus;
import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.entity.ClientInvestmentProfileEntity;
import com.portfolio.client.infrastructure.persistence.entity.ClientRestrictionEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientInvestmentProfileRepository;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.client.infrastructure.persistence.repository.ClientRestrictionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class ClientApplicationService {

        private final ClientRepository clientRepository;
        private final ClientInvestmentProfileRepository profileRepository;
        private final ClientRestrictionRepository restrictionRepository;

        public ClientApplicationService(
                        ClientRepository clientRepository,
                        ClientInvestmentProfileRepository profileRepository,
                        ClientRestrictionRepository restrictionRepository) {
                this.clientRepository = clientRepository;
                this.profileRepository = profileRepository;
                this.restrictionRepository = restrictionRepository;
        }

        @Transactional(readOnly = true)
        public ClientDetails getClientDetails(UUID clientId) {
                ClientEntity client = clientRepository.findById(clientId)
                                .orElseThrow(() -> new ClientNotFoundException(clientId));

                ClientInvestmentProfileEntity profile = profileRepository.findById(clientId)
                                .orElseThrow(() -> new IllegalStateException(
                                                "Investment profile is missing for client: " + clientId));

                List<ClientRestrictionEntity> restrictions = restrictionRepository.findAllByClient_Id(clientId);

                return toClientDetails(client, profile, restrictions);
        }

        public ClientDetails createClient(CreateClientCommand command) {
                String clientCode = requireText(command.clientCode(), "Client code");

                if (clientRepository.existsByClientCode(clientCode)) {
                        throw new DuplicateClientCodeException(clientCode);
                }

                ClientEntity client = new ClientEntity(
                                UUID.randomUUID(),
                                clientCode,
                                command.displayName());

                try {
                        clientRepository.saveAndFlush(client);
                } catch (DataIntegrityViolationException exception) {
                        throw new DuplicateClientCodeException(clientCode);
                }

                ClientInvestmentProfileEntity profile = new ClientInvestmentProfileEntity(
                                client,
                                command.riskTolerance(),
                                command.investmentObjective(),
                                command.investmentHorizonDays(),
                                command.baseCurrency(),
                                command.liquidityReserve(),
                                command.maxDrawdownPct(),
                                command.minimumCashPct(),
                                command.maxSingleIssuerExposurePct(),
                                command.maxSectorExposurePct(),
                                command.maxDurationYears());

                profileRepository.saveAndFlush(profile);

                List<ClientRestrictionEntity> restrictions = command.restrictions() == null
                                ? List.of()
                                : command.restrictions().stream()
                                                .map(input -> new ClientRestrictionEntity(
                                                                UUID.randomUUID(),
                                                                client,
                                                                input.type(),
                                                                input.value()))
                                                .toList();

                if (!restrictions.isEmpty()) {
                        restrictionRepository.saveAllAndFlush(restrictions);
                }

                return toClientDetails(client, profile, restrictions);
        }

        public ClientDetails updateClientDisplayName(
                        UUID clientId,
                        String displayName) {
                ClientEntity client = clientRepository.findById(clientId)
                                .orElseThrow(() -> new ClientNotFoundException(clientId));

                client.updateDisplayName(displayName);
                clientRepository.saveAndFlush(client);

                return getClientDetails(clientId);
        }

        public ClientDetails changeClientStatus(
                        UUID clientId,
                        ClientStatus status) {
                ClientEntity client = clientRepository.findById(clientId)
                                .orElseThrow(() -> new ClientNotFoundException(clientId));

                client.changeStatus(status);
                clientRepository.saveAndFlush(client);

                return getClientDetails(clientId);
        }

        private ClientDetails toClientDetails(
                        ClientEntity client,
                        ClientInvestmentProfileEntity profile,
                        List<ClientRestrictionEntity> restrictions) {
                ClientDetails.InvestmentProfileDetails profileDetails = new ClientDetails.InvestmentProfileDetails(
                                profile.getRiskTolerance(),
                                profile.getInvestmentObjective(),
                                profile.getInvestmentHorizonDays(),
                                profile.getBaseCurrency(),
                                profile.getLiquidityReserve(),
                                profile.getMaxDrawdownPct(),
                                profile.getMinimumCashPct(),
                                profile.getMaxSingleIssuerExposurePct(),
                                profile.getMaxSectorExposurePct(),
                                profile.getMaxDurationYears());

                List<ClientDetails.RestrictionDetails> restrictionDetails = restrictions.stream()
                                .map(restriction -> new ClientDetails.RestrictionDetails(
                                                restriction.getId(),
                                                restriction.getRestrictionType(),
                                                restriction.getRestrictionValue(),
                                                restriction.getCreatedAt()))
                                .toList();

                return new ClientDetails(
                                client.getId(),
                                client.getClientCode(),
                                client.getDisplayName(),
                                client.getStatus(),
                                client.getCreatedAt(),
                                client.getUpdatedAt(),
                                profileDetails,
                                restrictionDetails);
        }

        private String requireText(String value, String fieldName) {
                if (value == null || value.isBlank()) {
                        throw new IllegalArgumentException(fieldName + " must not be blank");
                }

                return value.trim();
        }
}