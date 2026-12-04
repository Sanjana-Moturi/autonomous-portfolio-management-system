package com.portfolio.client.application.exception;

import java.util.UUID;

public class ClientNotFoundException extends RuntimeException {

    public ClientNotFoundException(UUID clientId) {
        super("Client with ID '" + clientId + "' was not found");
    }
}