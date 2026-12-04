package com.portfolio.client.domain.exception;

public class ClientStatusTransitionException extends RuntimeException {

    public ClientStatusTransitionException(String message) {
        super(message);
    }
}