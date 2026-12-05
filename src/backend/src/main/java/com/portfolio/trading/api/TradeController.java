package com.portfolio.trading.api;

import com.portfolio.trading.api.request.SubmitTradeRequest;
import com.portfolio.trading.api.response.TradeSubmissionResponse;
import com.portfolio.trading.application.service.TradeSubmissionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/v1/trades")
public class TradeController {

    private final TradeSubmissionService tradeSubmissionService;

    public TradeController(TradeSubmissionService tradeSubmissionService) {
        this.tradeSubmissionService = tradeSubmissionService;
    }

    @PostMapping
    public ResponseEntity<TradeSubmissionResponse> submitTrade(
            @Valid @RequestBody SubmitTradeRequest request,
            @RequestHeader("Idempotency-Key")
            @NotBlank(message = "Idempotency key is required")
            @Size(
                    max = 128,
                    message = "Idempotency key must not exceed 128 characters"
            )
            String idempotencyKey
    ) {
        TradeSubmissionResponse response = TradeSubmissionResponse.from(
                tradeSubmissionService.submit(request.toCommand(idempotencyKey))
        );

        return ResponseEntity.ok(response);
    }
}