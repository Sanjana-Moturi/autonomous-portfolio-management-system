package com.portfolio.instrument.domain.exception;

public class InstrumentNotFoundException extends RuntimeException {

    public InstrumentNotFoundException(String instrumentCode) {
        super("Instrument with code '" + instrumentCode + "' was not found");
    }
}