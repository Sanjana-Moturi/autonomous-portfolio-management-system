package com.portfolio.compliance.api;

import com.portfolio.common.api.PageResponse;
import com.portfolio.compliance.api.response.ComplianceDecisionResponse;
import com.portfolio.compliance.application.service.ComplianceDecisionPersistenceService;
import com.portfolio.compliance.application.service.ComplianceDecisionPersistenceService.ComplianceDecisionDetails;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/compliance/decisions")
public class ComplianceDecisionController {

    private static final int MAX_PAGE_SIZE = 100;

    private final ComplianceDecisionPersistenceService persistenceService;

    public ComplianceDecisionController(
            ComplianceDecisionPersistenceService persistenceService
    ) {
        this.persistenceService = persistenceService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<ComplianceDecisionResponse>> getAllDecisions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            return ResponseEntity.badRequest().build();
        }

        Page<ComplianceDecisionResponse> response =
                persistenceService.findAllDetails(PageRequest.of(page, size))
                        .map(this::toResponse);

        return ResponseEntity.ok(PageResponse.from(response));
    }

    @GetMapping("/{decisionId}")
    public ResponseEntity<ComplianceDecisionResponse> getDecision(
            @PathVariable UUID decisionId
    ) {
        return persistenceService.findDetailsById(decisionId)
                .map(this::toResponse)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/portfolio/{portfolioId}")
    public ResponseEntity<List<ComplianceDecisionResponse>>
    getDecisionsByPortfolio(
            @PathVariable UUID portfolioId
    ) {
        return ResponseEntity.ok(
                persistenceService.findDetailsByPortfolioId(portfolioId)
                        .stream()
                        .map(this::toResponse)
                        .toList()
        );
    }

    @GetMapping("/client/{clientId}")
    public ResponseEntity<List<ComplianceDecisionResponse>>
    getDecisionsByClient(
            @PathVariable UUID clientId
    ) {
        return ResponseEntity.ok(
                persistenceService.findDetailsByClientId(clientId)
                        .stream()
                        .map(this::toResponse)
                        .toList()
        );
    }

    @GetMapping("/instrument/{instrumentId}")
    public ResponseEntity<List<ComplianceDecisionResponse>>
    getDecisionsByInstrument(
            @PathVariable UUID instrumentId
    ) {
        return ResponseEntity.ok(
                persistenceService.findDetailsByInstrumentId(instrumentId)
                        .stream()
                        .map(this::toResponse)
                        .toList()
        );
    }

    private ComplianceDecisionResponse toResponse(
            ComplianceDecisionDetails details
    ) {
        return ComplianceDecisionResponse.from(
                details.decision(),
                details.clientId(),
                details.instrumentId(),
                details.tradeSide(),
                details.quantity(),
                details.proposedPrice()
        );
    }
}
