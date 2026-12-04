package com.portfolio.compliance.application.exception;

public class ComplianceEvaluationException extends RuntimeException {

    public ComplianceEvaluationException(String message) {
        super(message);
    }

    public ComplianceEvaluationException(String message, Throwable cause) {
        super(message, cause);
    }
}
