package com.portfolio.trading.application.dto;

import com.portfolio.trading.domain.model.TradeExecution;
import com.portfolio.trading.domain.model.TradeOrder;
import com.portfolio.trading.domain.model.TradeOrderStatus;

import java.util.Objects;
import java.util.Optional;

public record TradeSubmissionResult(
        TradeOrder order,
        TradeExecution execution
) {

    public TradeSubmissionResult {
        Objects.requireNonNull(order, "Trade order is required");

        if (order.status() == TradeOrderStatus.EXECUTED && execution == null) {
            throw new IllegalArgumentException(
                    "An executed trade must include its execution details"
            );
        }

        if (order.status() == TradeOrderStatus.REJECTED && execution != null) {
            throw new IllegalArgumentException(
                    "A rejected trade cannot include execution details"
            );
        }

        if (execution != null && !execution.orderId().equals(order.id())) {
            throw new IllegalArgumentException(
                    "Execution must belong to the submitted trade order"
            );
        }
    }

    public Optional<TradeExecution> executionDetails() {
        return Optional.ofNullable(execution);
    }

    public boolean isExecuted() {
        return order.status() == TradeOrderStatus.EXECUTED;
    }
}