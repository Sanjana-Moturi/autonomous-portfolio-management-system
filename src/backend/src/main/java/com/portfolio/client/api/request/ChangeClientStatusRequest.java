package com.portfolio.client.api.request;

import com.portfolio.client.domain.model.ClientStatus;
import jakarta.validation.constraints.NotNull;

public record ChangeClientStatusRequest(
        @NotNull
        ClientStatus status
) {
}