package com.portfolio.instrument.api;

import com.portfolio.instrument.api.request.CreateInstrumentRequest;
import com.portfolio.instrument.api.response.InstrumentResponse;
import com.portfolio.instrument.application.InstrumentApplicationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/instruments")
public class InstrumentController {

    private final InstrumentApplicationService service;

    public InstrumentController(InstrumentApplicationService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<InstrumentResponse> createInstrument(
            @Valid @RequestBody CreateInstrumentRequest request) {

        InstrumentResponse response = InstrumentResponse.from(
                service.createInstrument(request.toCommand()));

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{instrumentCode}")
    public ResponseEntity<InstrumentResponse> getInstrument(
            @PathVariable String instrumentCode) {

        return ResponseEntity.ok(
                InstrumentResponse.from(
                        service.getInstrumentByCode(instrumentCode)));
    }

    @GetMapping
    public ResponseEntity<List<InstrumentResponse>> getActiveInstruments() {

        List<InstrumentResponse> responses = service.getActiveInstruments()
                .stream()
                .map(InstrumentResponse::from)
                .toList();

        return ResponseEntity.ok(responses);
    }
}