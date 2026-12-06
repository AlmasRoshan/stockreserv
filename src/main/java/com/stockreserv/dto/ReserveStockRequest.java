package com.stockreserv.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ReserveStockRequest(
        @NotNull(message = "productId is required") Long productId,
        @Positive(message = "quantity must be greater than zero") int quantity,
        Long ttlMinutes
) {}