package com.portfolio.client.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateClientDisplayNameRequest(

        @NotBlank
        @Size(max = 120)
        String displayName

) {
}