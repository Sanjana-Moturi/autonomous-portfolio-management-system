package com.portfolio.market.api;

import com.portfolio.market.api.request.CreateMarketQuoteRequest;
import com.portfolio.market.api.response.MarketQuoteResponse;
import com.portfolio.market.application.MarketQuoteApplicationService;
import com.portfolio.market.application.dto.MarketQuoteDetails;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/market/quotes")
public class MarketQuoteController {

    private final MarketQuoteApplicationService quoteService;

    public MarketQuoteController(
            MarketQuoteApplicationService quoteService) {
        this.quoteService = quoteService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MarketQuoteResponse createQuote(
            @Valid @RequestBody CreateMarketQuoteRequest request) {
        MarketQuoteDetails details = quoteService.createQuote(
                request.toCommand());

        return MarketQuoteResponse.from(details);
    }

    @GetMapping("/{instrumentCode}/latest")
    public MarketQuoteResponse getLatestQuote(
            @PathVariable String instrumentCode) {
        return MarketQuoteResponse.from(
                quoteService.getLatestQuote(instrumentCode));
    }

    @GetMapping("/{instrumentCode}/history")
    public List<MarketQuoteResponse> getQuoteHistory(
            @PathVariable String instrumentCode) {
        return quoteService.getQuoteHistory(instrumentCode)
                .stream()
                .map(MarketQuoteResponse::from)
                .toList();
    }
}