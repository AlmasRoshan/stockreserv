package com.stockreserv.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ConfirmOrderRequest(
        @NotBlank(message = "customerReference is required")
        @Size(max = 120, message = "customerReference must be at most 120 characters")
        String customerReference
) {}