package com.portfolio.trading.application.exception;

public class IdempotencyConflictException extends RuntimeException {

    public IdempotencyConflictException(String idempotencyKey) {
        super(
                "Idempotency key '" + idempotencyKey
                        + "' has already been used for a different trade request"
        );
    }
}