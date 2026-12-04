package com.portfolio.client.domain.model;

import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import com.portfolio.client.domain.exception.ClientStatusTransitionException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ClientEntityStatusTransitionTest {

    private ClientEntity createClient() {
        return new ClientEntity(
                UUID.randomUUID(),
                "TEST-CLIENT-001",
                "Test Client");
    }

    @Test
    void shouldAllowActiveToSuspended() {
        ClientEntity client = createClient();

        client.changeStatus(ClientStatus.SUSPENDED);

        assertEquals(ClientStatus.SUSPENDED, client.getStatus());
    }

    @Test
    void shouldAllowActiveToClosed() {
        ClientEntity client = createClient();

        client.changeStatus(ClientStatus.CLOSED);

        assertEquals(ClientStatus.CLOSED, client.getStatus());
    }

    @Test
    void shouldAllowSuspendedToActive() {
        ClientEntity client = createClient();
        client.changeStatus(ClientStatus.SUSPENDED);

        client.changeStatus(ClientStatus.ACTIVE);

        assertEquals(ClientStatus.ACTIVE, client.getStatus());
    }

    @Test
    void shouldAllowSuspendedToClosed() {
        ClientEntity client = createClient();
        client.changeStatus(ClientStatus.SUSPENDED);

        client.changeStatus(ClientStatus.CLOSED);

        assertEquals(ClientStatus.CLOSED, client.getStatus());
    }

    @Test
    void shouldRejectReactivationOfClosedClient() {
        ClientEntity client = createClient();
        client.changeStatus(ClientStatus.CLOSED);

        assertThrows(
                ClientStatusTransitionException.class,
                () -> client.changeStatus(ClientStatus.ACTIVE));

        assertEquals(ClientStatus.CLOSED, client.getStatus());
    }

    @Test
    void shouldRejectSuspensionOfClosedClient() {
        ClientEntity client = createClient();
        client.changeStatus(ClientStatus.CLOSED);

        assertThrows(
                ClientStatusTransitionException.class,
                () -> client.changeStatus(ClientStatus.SUSPENDED));

        assertEquals(ClientStatus.CLOSED, client.getStatus());
    }

    @Test
    void shouldAllowRequestingTheCurrentStatusWithoutChangingIt() {
        ClientEntity client = createClient();

        client.changeStatus(ClientStatus.ACTIVE);

        assertEquals(ClientStatus.ACTIVE, client.getStatus());
    }

    @Test
    void shouldRejectNullStatus() {
        ClientEntity client = createClient();

        assertThrows(
                NullPointerException.class,
                () -> client.changeStatus(null));

        assertEquals(ClientStatus.ACTIVE, client.getStatus());
    }
}