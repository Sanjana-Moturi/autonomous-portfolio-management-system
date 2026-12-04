package com.portfolio.portfolio.api;

import com.portfolio.portfolio.api.request.CreatePortfolioRequest;
import com.portfolio.portfolio.api.response.PortfolioResponse;
import com.portfolio.portfolio.application.service.PortfolioApplicationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/portfolios")
public class PortfolioController {

    private final PortfolioApplicationService portfolioApplicationService;

    public PortfolioController(
            PortfolioApplicationService portfolioApplicationService
    ) {
        this.portfolioApplicationService = portfolioApplicationService;
    }

    @PostMapping
    public ResponseEntity<PortfolioResponse> createPortfolio(
            @Valid @RequestBody CreatePortfolioRequest request
    ) {
        PortfolioResponse response = PortfolioResponse.from(
                portfolioApplicationService.createPortfolio(request.toCommand())
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{portfolioId}")
    public ResponseEntity<PortfolioResponse> getPortfolio(
            @PathVariable UUID portfolioId
    ) {
        PortfolioResponse response = PortfolioResponse.from(
                portfolioApplicationService.getPortfolio(portfolioId)
        );

        return ResponseEntity.ok(response);
    }

    @GetMapping("/client/{clientId}")
    public ResponseEntity<List<PortfolioResponse>> getPortfoliosByClient(
            @PathVariable UUID clientId
    ) {
        List<PortfolioResponse> response =
                portfolioApplicationService.getPortfoliosByClient(clientId)
                        .stream()
                        .map(PortfolioResponse::from)
                        .toList();

        return ResponseEntity.ok(response);
    }
}
