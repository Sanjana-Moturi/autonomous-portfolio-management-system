package com.portfolio.market.domain.exception;

public class DuplicateMarketQuoteException extends RuntimeException {

    public DuplicateMarketQuoteException(String message) {
        super(message);
    }
}