package com.portfolio.risk.api;

import com.portfolio.common.api.PageResponse;
import com.portfolio.risk.api.response.RiskAssessmentResponse;
import com.portfolio.risk.application.service.RiskAssessmentPersistenceService;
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
@RequestMapping("/api/v1/risk/assessments")
public class RiskAssessmentController {

    private static final int MAX_PAGE_SIZE = 100;

    private final RiskAssessmentPersistenceService persistenceService;

    public RiskAssessmentController(
            RiskAssessmentPersistenceService persistenceService
    ) {
        this.persistenceService = persistenceService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<RiskAssessmentResponse>> getAllAssessments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            return ResponseEntity.badRequest().build();
        }

        Page<RiskAssessmentResponse> response =
                persistenceService.findAll(PageRequest.of(page, size))
                        .map(RiskAssessmentResponse::from);

        return ResponseEntity.ok(PageResponse.from(response));
    }

    @GetMapping("/{assessmentId}")
    public ResponseEntity<RiskAssessmentResponse> getAssessment(
            @PathVariable UUID assessmentId
    ) {
        return persistenceService.findById(assessmentId)
                .map(RiskAssessmentResponse::from)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/portfolio/{portfolioId}")
    public ResponseEntity<List<RiskAssessmentResponse>>
    getAssessmentsByPortfolio(
            @PathVariable UUID portfolioId
    ) {
        return ResponseEntity.ok(
                persistenceService.findByPortfolioId(portfolioId)
                        .stream()
                        .map(RiskAssessmentResponse::from)
                        .toList()
        );
    }

    @GetMapping("/client/{clientId}")
    public ResponseEntity<List<RiskAssessmentResponse>>
    getAssessmentsByClient(
            @PathVariable UUID clientId
    ) {
        return ResponseEntity.ok(
                persistenceService.findByClientId(clientId)
                        .stream()
                        .map(RiskAssessmentResponse::from)
                        .toList()
        );
    }
}
