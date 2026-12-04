package com.portfolio.client.application;

import com.portfolio.client.application.command.CreateClientCommand;
import com.portfolio.client.application.exception.ClientNotFoundException;
import com.portfolio.client.application.exception.DuplicateClientCodeException;
import com.portfolio.client.domain.model.ClientStatus;
import com.portfolio.client.domain.model.InvestmentObjective;
import com.portfolio.client.domain.model.RestrictionType;
import com.portfolio.client.domain.model.RiskTolerance;
import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.entity.ClientInvestmentProfileEntity;
import com.portfolio.client.infrastructure.persistence.entity.ClientRestrictionEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientInvestmentProfileRepository;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.client.infrastructure.persistence.repository.ClientRestrictionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClientApplicationServiceTest {

        @Mock
        private ClientRepository clientRepository;

        @Mock
        private ClientInvestmentProfileRepository profileRepository;

        @Mock
        private ClientRestrictionRepository restrictionRepository;

        @InjectMocks
        private ClientApplicationService clientApplicationService;

        @Test
        void shouldCreateClientWithInvestmentProfile() {
                CreateClientCommand command = createCommand(List.of());

                when(clientRepository.existsByClientCode("CLIENT-001"))
                                .thenReturn(false);

                when(clientRepository.saveAndFlush(any(ClientEntity.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                when(profileRepository.saveAndFlush(
                                any(ClientInvestmentProfileEntity.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                var result = clientApplicationService.createClient(command);

                assertThat(result.id()).isNotNull();
                assertThat(result.clientCode()).isEqualTo("CLIENT-001");
                assertThat(result.displayName()).isEqualTo("Test Client");
                assertThat(result.investmentProfile().riskTolerance())
                                .isEqualTo(RiskTolerance.MODERATE);
                assertThat(result.investmentProfile().liquidityReserve())
                                .isEqualByComparingTo("100000.0000");
                assertThat(result.restrictions()).isEmpty();

                verify(clientRepository).saveAndFlush(any(ClientEntity.class));
                verify(profileRepository)
                                .saveAndFlush(any(ClientInvestmentProfileEntity.class));
                verify(restrictionRepository, never()).saveAllAndFlush(anyList());
        }

        @Test
        void shouldCreateClientWithRestrictions() {
                CreateClientCommand.RestrictionInput restriction = new CreateClientCommand.RestrictionInput(
                                RestrictionType.ISSUER,
                                "ISSUER-ALPHA");

                CreateClientCommand command = createCommand(List.of(restriction));

                when(clientRepository.existsByClientCode("CLIENT-001"))
                                .thenReturn(false);

                when(clientRepository.saveAndFlush(any(ClientEntity.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                when(profileRepository.saveAndFlush(
                                any(ClientInvestmentProfileEntity.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                when(restrictionRepository.saveAllAndFlush(anyList()))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                var result = clientApplicationService.createClient(command);

                assertThat(result.restrictions()).hasSize(1);
                assertThat(result.restrictions().get(0).type())
                                .isEqualTo(RestrictionType.ISSUER);
                assertThat(result.restrictions().get(0).value())
                                .isEqualTo("ISSUER-ALPHA");

                verify(restrictionRepository).saveAllAndFlush(anyList());
        }

        @Test
        void shouldRejectDuplicateClientCode() {
                CreateClientCommand command = createCommand(List.of());

                when(clientRepository.existsByClientCode("CLIENT-001"))
                                .thenReturn(true);

                assertThatThrownBy(() -> clientApplicationService.createClient(command))
                                .isInstanceOf(DuplicateClientCodeException.class)
                                .hasMessageContaining("CLIENT-001");

                verify(clientRepository, never()).saveAndFlush(any(ClientEntity.class));
                verify(profileRepository, never())
                                .saveAndFlush(any(ClientInvestmentProfileEntity.class));
                verify(restrictionRepository, never()).saveAllAndFlush(anyList());
        }

        @Test
        void shouldRetrieveClientWithProfileAndRestrictions() {
                UUID clientId = UUID.randomUUID();

                ClientEntity client = new ClientEntity(
                                clientId,
                                "CLIENT-002",
                                "Retrieval Test Client");

                ClientInvestmentProfileEntity profile = new ClientInvestmentProfileEntity(
                                client,
                                RiskTolerance.MODERATE,
                                InvestmentObjective.INCOME,
                                1825,
                                "INR",
                                new BigDecimal("100000.0000"),
                                new BigDecimal("15.00000"),
                                new BigDecimal("10.00000"),
                                new BigDecimal("20.00000"),
                                new BigDecimal("35.00000"),
                                new BigDecimal("6.00000"));

                ClientRestrictionEntity restriction = new ClientRestrictionEntity(
                                UUID.randomUUID(),
                                client,
                                RestrictionType.ISSUER,
                                "ISSUER-ALPHA");

                when(clientRepository.findById(clientId))
                                .thenReturn(Optional.of(client));

                when(profileRepository.findById(clientId))
                                .thenReturn(Optional.of(profile));

                when(restrictionRepository.findAllByClient_Id(clientId))
                                .thenReturn(List.of(restriction));

                var result = clientApplicationService.getClientDetails(clientId);

                assertThat(result.id()).isEqualTo(clientId);
                assertThat(result.clientCode()).isEqualTo("CLIENT-002");
                assertThat(result.displayName()).isEqualTo("Retrieval Test Client");
                assertThat(result.status()).isEqualTo(ClientStatus.ACTIVE);
                assertThat(result.investmentProfile().riskTolerance())
                                .isEqualTo(RiskTolerance.MODERATE);
                assertThat(result.investmentProfile().investmentObjective())
                                .isEqualTo(InvestmentObjective.INCOME);
                assertThat(result.restrictions()).hasSize(1);
                assertThat(result.restrictions().get(0).value())
                                .isEqualTo("ISSUER-ALPHA");

                verify(clientRepository).findById(clientId);
                verify(profileRepository).findById(clientId);
                verify(restrictionRepository).findAllByClient_Id(clientId);
        }

        @Test
        void shouldThrowExceptionWhenClientDoesNotExist() {
                UUID clientId = UUID.randomUUID();

                when(clientRepository.findById(clientId))
                                .thenReturn(Optional.empty());

                assertThatThrownBy(() -> clientApplicationService.getClientDetails(clientId))
                                .isInstanceOf(ClientNotFoundException.class)
                                .hasMessageContaining(clientId.toString());

                verify(profileRepository, never()).findById(clientId);
                verify(restrictionRepository, never()).findAllByClient_Id(clientId);
        }

        @Test
        void shouldUpdateClientDisplayName() {
                UUID clientId = UUID.randomUUID();

                ClientEntity client = new ClientEntity(
                                clientId,
                                "CLIENT-003",
                                "Original Name");

                stubClientDetails(client);

                when(clientRepository.saveAndFlush(any(ClientEntity.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                var result = clientApplicationService.updateClientDisplayName(
                                clientId,
                                "Updated Name");

                assertThat(result.displayName()).isEqualTo("Updated Name");

                verify(clientRepository).saveAndFlush(client);
        }

        @Test
        void shouldChangeClientStatus() {
                UUID clientId = UUID.randomUUID();

                ClientEntity client = new ClientEntity(
                                clientId,
                                "CLIENT-004",
                                "Status Test Client");

                stubClientDetails(client);

                when(clientRepository.saveAndFlush(any(ClientEntity.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                var result = clientApplicationService.changeClientStatus(
                                clientId,
                                ClientStatus.SUSPENDED);

                assertThat(result.status()).isEqualTo(ClientStatus.SUSPENDED);

                verify(clientRepository).saveAndFlush(client);
        }

        @Test
        void shouldTranslateDatabaseDuplicateViolationIntoDuplicateClientCodeException() {
                String clientCode = "CLIENT-RACE-001";

                CreateClientCommand command = new CreateClientCommand(
                                clientCode,
                                "Concurrent Client",
                                RiskTolerance.MODERATE,
                                InvestmentObjective.INCOME,
                                1825,
                                "INR",
                                new BigDecimal("100000.0000"),
                                new BigDecimal("15.00000"),
                                new BigDecimal("10.00000"),
                                new BigDecimal("20.00000"),
                                new BigDecimal("35.00000"),
                                new BigDecimal("6.00000"),
                                List.of());

                when(clientRepository.existsByClientCode(clientCode))
                                .thenReturn(false);

                when(clientRepository.saveAndFlush(any(ClientEntity.class)))
                                .thenThrow(new DataIntegrityViolationException(
                                                "Unique constraint violation"));

                assertThatThrownBy(() -> clientApplicationService.createClient(command))
                                .isInstanceOf(DuplicateClientCodeException.class)
                                .hasMessageContaining(clientCode);

                verify(clientRepository).saveAndFlush(any(ClientEntity.class));
                verifyNoInteractions(profileRepository, restrictionRepository);
        }

        @Test
        void shouldRejectDisplayNameUpdateForNonexistentClient() {
                UUID clientId = UUID.randomUUID();

                when(clientRepository.findById(clientId))
                                .thenReturn(Optional.empty());

                assertThatThrownBy(() -> clientApplicationService.updateClientDisplayName(
                                clientId,
                                "Updated Name"))
                                .isInstanceOf(ClientNotFoundException.class);

                verify(clientRepository, never())
                                .saveAndFlush(any(ClientEntity.class));
        }

        @Test
        void shouldRejectStatusChangeForNonexistentClient() {
                UUID clientId = UUID.randomUUID();

                when(clientRepository.findById(clientId))
                                .thenReturn(Optional.empty());

                assertThatThrownBy(() -> clientApplicationService.changeClientStatus(
                                clientId,
                                ClientStatus.SUSPENDED))
                                .isInstanceOf(ClientNotFoundException.class);

                verify(clientRepository, never())
                                .saveAndFlush(any(ClientEntity.class));
        }

        private void stubClientDetails(ClientEntity client) {
                UUID clientId = client.getId();

                ClientInvestmentProfileEntity profile = new ClientInvestmentProfileEntity(
                                client,
                                RiskTolerance.MODERATE,
                                InvestmentObjective.INCOME,
                                1825,
                                "INR",
                                new BigDecimal("100000.0000"),
                                new BigDecimal("15.00000"),
                                new BigDecimal("10.00000"),
                                new BigDecimal("20.00000"),
                                new BigDecimal("35.00000"),
                                new BigDecimal("6.00000"));

                when(clientRepository.findById(clientId))
                                .thenReturn(Optional.of(client));

                when(profileRepository.findById(clientId))
                                .thenReturn(Optional.of(profile));

                when(restrictionRepository.findAllByClient_Id(clientId))
                                .thenReturn(List.of());
        }

        private CreateClientCommand createCommand(
                        List<CreateClientCommand.RestrictionInput> restrictions) {
                return new CreateClientCommand(
                                "CLIENT-001",
                                "Test Client",
                                RiskTolerance.MODERATE,
                                InvestmentObjective.INCOME,
                                1825,
                                "INR",
                                new BigDecimal("100000.0000"),
                                new BigDecimal("15.00000"),
                                new BigDecimal("10.00000"),
                                new BigDecimal("20.00000"),
                                new BigDecimal("35.00000"),
                                new BigDecimal("6.00000"),
                                restrictions);
        }
}