package com.portfolio.instrument.domain.exception;

public class DuplicateInstrumentCodeException extends RuntimeException {

    public DuplicateInstrumentCodeException(String instrumentCode) {
        super("An instrument with code '" + instrumentCode + "' already exists");
    }
}