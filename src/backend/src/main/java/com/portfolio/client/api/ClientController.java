package com.portfolio.client.api;

import com.portfolio.client.api.request.ChangeClientStatusRequest;
import com.portfolio.client.api.request.CreateClientRequest;
import com.portfolio.client.api.request.UpdateClientDisplayNameRequest;
import com.portfolio.client.api.response.ClientResponse;
import com.portfolio.client.application.ClientApplicationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/clients")
public class ClientController {

    private final ClientApplicationService clientApplicationService;

    public ClientController(
            ClientApplicationService clientApplicationService
    ) {
        this.clientApplicationService = clientApplicationService;
    }

    @PostMapping
    public ResponseEntity<ClientResponse> createClient(
            @Valid @RequestBody CreateClientRequest request
    ) {
        ClientResponse response = ClientResponse.from(
                clientApplicationService.createClient(request.toCommand())
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{clientId}")
    public ResponseEntity<ClientResponse> getClient(
            @PathVariable UUID clientId
    ) {
        ClientResponse response = ClientResponse.from(
                clientApplicationService.getClientDetails(clientId)
        );

        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{clientId}/display-name")
    public ResponseEntity<ClientResponse> updateDisplayName(
            @PathVariable UUID clientId,
            @Valid @RequestBody UpdateClientDisplayNameRequest request
    ) {
        ClientResponse response = ClientResponse.from(
                clientApplicationService.updateClientDisplayName(
                        clientId,
                        request.displayName()
                )
        );

        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{clientId}/status")
    public ResponseEntity<ClientResponse> changeStatus(
            @PathVariable UUID clientId,
            @Valid @RequestBody ChangeClientStatusRequest request
    ) {
        ClientResponse response = ClientResponse.from(
                clientApplicationService.changeClientStatus(
                        clientId,
                        request.status()
                )
        );

        return ResponseEntity.ok(response);
    }
}