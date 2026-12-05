package com.portfolio.trading.api.response;

import com.portfolio.trading.application.dto.TradeSubmissionResult;

public record TradeSubmissionResponse(
        TradeOrderResponse order,
        TradeExecutionResponse execution
) {

    public static TradeSubmissionResponse from(TradeSubmissionResult result) {
        return new TradeSubmissionResponse(
                TradeOrderResponse.from(result.order()),
                result.execution() == null
                        ? null
                        : TradeExecutionResponse.from(result.execution())
        );
    }
}