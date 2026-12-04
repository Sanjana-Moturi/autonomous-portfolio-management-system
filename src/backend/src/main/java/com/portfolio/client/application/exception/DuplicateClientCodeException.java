package com.portfolio.client.application.exception;

public class DuplicateClientCodeException extends RuntimeException {

    public DuplicateClientCodeException(String clientCode) {
        super("A client with code '" + clientCode + "' already exists");
    }
}